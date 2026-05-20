use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use cosmic_freedesktop_icons::lookup;
use zbus::{
    block_on,
    blocking::{Connection, Proxy, connection::Builder as ConnectionBuilder},
    fdo, interface,
    message::Header,
    object_server::SignalEmitter,
    zvariant::{Array, OwnedObjectPath, OwnedValue, Structure, Value},
};

const WATCHER_BUS_NAME: &str = "org.kde.StatusNotifierWatcher";
const WATCHER_PATH: &str = "/StatusNotifierWatcher";
const ITEM_INTERFACE: &str = "org.kde.StatusNotifierItem";
const DBUS_MENU_INTERFACE: &str = "com.canonical.dbusmenu";

#[derive(Clone)]
pub struct RawTrayItem {
    pub service: String,
    pub path: String,
    pub title: Option<String>,
    pub status: Option<String>,
    pub icon_name: Option<String>,
    pub icon_path: Option<String>,
    pub menu_path: Option<String>,
}

pub struct RawTrayMenuItem {
    pub id: i32,
    pub label: Option<String>,
    pub enabled: bool,
    pub visible: bool,
    pub separator: bool,
    pub toggle_state: i32,
    pub depth: i32,
    pub has_children: bool,
}

struct DBusMenuNode {
    id: i32,
    props: HashMap<String, OwnedValue>,
    children: Vec<DBusMenuNode>,
}

struct DBusMenu {
    service: String,
    path: String,
}

#[derive(Clone)]
struct RegisteredTrayItem {
    service: String,
    path: String,
}

#[derive(Clone)]
struct TrayState {
    items: Arc<Mutex<Vec<RegisteredTrayItem>>>,
}

pub struct WLCTray {
    connection: Connection,
    state: TrayState,
}

impl WLCTray {
    pub fn new(
        address: &str,
        activation_env: Vec<(String, String)>,
    ) -> Option<Self> {
        let state = TrayState {
            items: Arc::new(Mutex::new(Vec::new())),
        };

        let connection = ConnectionBuilder::address(address)
            .ok()?
            .serve_at(WATCHER_PATH, StatusNotifierWatcher::new(state.clone()))
            .ok()?
            .name(WATCHER_BUS_NAME)
            .ok()?
            .build()
            .ok()?;
        update_activation_environment(&connection, activation_env);

        Some(Self { connection, state })
    }

    pub fn items(&self) -> Vec<RawTrayItem> {
        let registered = self.state.items.lock().unwrap().clone();
        registered
            .into_iter()
            .map(|item| self.load_item(item))
            .collect()
    }

    pub fn activate(&self, service: &str, path: &str) -> bool {
        self.call_pointer_method(service, path, "Activate")
    }

    pub fn context_menu(&self, service: &str, path: &str) -> bool {
        self.call_pointer_method(service, path, "ContextMenu")
    }

    fn call_pointer_method(
        &self,
        service: &str,
        path: &str,
        method: &str,
    ) -> bool {
        let proxy =
            match Proxy::new(&self.connection, service, path, ITEM_INTERFACE) {
                Ok(proxy) => proxy,
                Err(_) => return false,
            };
        proxy.call_method(method, &(0i32, 0i32)).is_ok()
    }

    fn load_item(&self, item: RegisteredTrayItem) -> RawTrayItem {
        let (title, status, icon_name, menu_path) = {
            let proxy = Proxy::new(
                &self.connection,
                item.service.as_str(),
                item.path.as_str(),
                ITEM_INTERFACE,
            );

            match proxy {
                Ok(proxy) => (
                    proxy.get_property::<String>("Title").ok(),
                    proxy.get_property::<String>("Status").ok(),
                    proxy.get_property::<String>("IconName").ok(),
                    proxy
                        .get_property::<OwnedObjectPath>("Menu")
                        .ok()
                        .map(|path| path.to_string()),
                ),
                Err(_) => (None, None, None, None),
            }
        };

        let icon_path = icon_name.as_ref().and_then(|icon| {
            lookup(icon)
                .with_size(32)
                .with_scale(1)
                .find()
                .or_else(|| lookup(icon).with_size(16).with_scale(1).find())
                .or_else(|| lookup(icon).find())
                .and_then(|path| path.into_os_string().into_string().ok())
        });

        RawTrayItem {
            service: item.service,
            path: item.path,
            title,
            status,
            icon_name,
            icon_path,
            menu_path,
        }
    }

    pub fn menu_items(
        &self,
        service: &str,
        item_path: &str,
    ) -> Vec<RawTrayMenuItem> {
        let menu = match self.menu_for_item(service, item_path) {
            Some(menu) => menu,
            None => return Vec::new(),
        };
        let proxy = match Proxy::new(
            &self.connection,
            menu.service.as_str(),
            menu.path.as_str(),
            DBUS_MENU_INTERFACE,
        ) {
            Ok(proxy) => proxy,
            Err(_) => return Vec::new(),
        };
        let _ = proxy.call_method("AboutToShow", &0i32);
        let reply = match proxy
            .call_method("GetLayout", &(0i32, -1i32, Vec::<&str>::new()))
        {
            Ok(reply) => reply,
            Err(_) => return Vec::new(),
        };
        let (_revision, root): (u32, OwnedValue) =
            match reply.body().deserialize_unchecked() {
                Ok(layout) => layout,
                Err(_) => return Vec::new(),
            };
        let root = match parse_menu_node(root) {
            Some(root) => root,
            None => return Vec::new(),
        };

        let mut output = Vec::new();
        for child in &root.children {
            collect_menu_items(child, 0, &mut output);
        }
        output
    }

    pub fn menu_event(
        &self,
        service: &str,
        item_path: &str,
        id: i32,
        event_id: &str,
    ) -> bool {
        let menu = match self.menu_for_item(service, item_path) {
            Some(menu) => menu,
            None => return false,
        };
        let proxy = match Proxy::new(
            &self.connection,
            menu.service.as_str(),
            menu.path.as_str(),
            DBUS_MENU_INTERFACE,
        ) {
            Ok(proxy) => proxy,
            Err(_) => return false,
        };

        proxy
            .call_method("Event", &(id, event_id, Value::from(""), 0u32))
            .is_ok()
    }

    pub fn menu_about_to_show(
        &self,
        service: &str,
        item_path: &str,
        id: i32,
    ) -> bool {
        let menu = match self.menu_for_item(service, item_path) {
            Some(menu) => menu,
            None => return false,
        };
        let proxy = match Proxy::new(
            &self.connection,
            menu.service.as_str(),
            menu.path.as_str(),
            DBUS_MENU_INTERFACE,
        ) {
            Ok(proxy) => proxy,
            Err(_) => return false,
        };

        proxy.call_method("AboutToShow", &id).is_ok()
    }

    fn menu_for_item(
        &self,
        service: &str,
        item_path: &str,
    ) -> Option<DBusMenu> {
        let proxy =
            Proxy::new(&self.connection, service, item_path, ITEM_INTERFACE)
                .ok()?;
        let menu_path = proxy.get_property::<OwnedObjectPath>("Menu").ok()?;
        Some(DBusMenu {
            service: service.into(),
            path: menu_path.to_string(),
        })
    }
}

fn update_activation_environment(
    connection: &Connection,
    env: Vec<(String, String)>,
) {
    let proxy = match Proxy::new(
        connection,
        "org.freedesktop.DBus",
        "/org/freedesktop/DBus",
        "org.freedesktop.DBus",
    ) {
        Ok(proxy) => proxy,
        Err(_) => return,
    };

    let env: HashMap<String, String> = env.into_iter().collect();
    let _ = proxy.call_method("UpdateActivationEnvironment", &env);
}

fn parse_menu_node(value: OwnedValue) -> Option<DBusMenuNode> {
    let structure = Structure::try_from(value).ok()?;
    parse_menu_node_structure(structure)
}

fn parse_menu_node_structure(
    structure: Structure<'static>,
) -> Option<DBusMenuNode> {
    let mut fields = structure.into_fields().into_iter();
    let id = i32::try_from(fields.next()?).ok()?;
    let props = HashMap::<String, OwnedValue>::try_from(fields.next()?).ok()?;
    let children_array = Array::try_from(fields.next()?).ok()?;
    let children = children_array
        .inner()
        .iter()
        .filter_map(|value| {
            let structure =
                Structure::try_from(value.try_clone().ok()?).ok()?;
            parse_menu_node_structure(structure)
        })
        .collect();

    Some(DBusMenuNode {
        id,
        props,
        children,
    })
}

fn collect_menu_items(
    node: &DBusMenuNode,
    depth: i32,
    output: &mut Vec<RawTrayMenuItem>,
) {
    if let Some(item) = raw_menu_item_from_node(node, depth) {
        output.push(item);
    }
    for child in &node.children {
        collect_menu_items(child, depth + 1, output);
    }
}

fn raw_menu_item_from_node(
    node: &DBusMenuNode,
    depth: i32,
) -> Option<RawTrayMenuItem> {
    let id = node.id;
    let props = &node.props;
    let item_type = prop_string(props, "type");
    let separator = item_type.as_deref() == Some("separator");
    let visible = prop_bool(props, "visible").unwrap_or(true);
    if !visible {
        return None;
    }

    let has_children = !node.children.is_empty()
        || prop_string(props, "children-display").is_some();

    Some(RawTrayMenuItem {
        id,
        label: prop_string(props, "label"),
        enabled: prop_bool(props, "enabled").unwrap_or(true),
        visible,
        separator,
        toggle_state: prop_i32(props, "toggle-state").unwrap_or(-1),
        depth,
        has_children,
    })
}

fn prop_string(
    props: &HashMap<String, OwnedValue>,
    key: &str,
) -> Option<String> {
    props
        .get(key)
        .and_then(|value| String::try_from(value.clone()).ok())
}

fn prop_bool(props: &HashMap<String, OwnedValue>, key: &str) -> Option<bool> {
    props
        .get(key)
        .and_then(|value| bool::try_from(value.clone()).ok())
}

fn prop_i32(props: &HashMap<String, OwnedValue>, key: &str) -> Option<i32> {
    props
        .get(key)
        .and_then(|value| i32::try_from(value.clone()).ok())
}

struct StatusNotifierWatcher {
    state: TrayState,
}

impl StatusNotifierWatcher {
    fn new(state: TrayState) -> Self {
        Self { state }
    }

    fn item_id(service: &str, path: &str) -> String {
        format!("{service}{path}")
    }

    fn normalize_item(
        service: String,
        header: Header<'_>,
    ) -> fdo::Result<RegisteredTrayItem> {
        if service.starts_with('/') {
            let sender = header.sender().ok_or_else(|| {
                fdo::Error::Failed(
                    "StatusNotifierItem sender is missing".into(),
                )
            })?;
            return Ok(RegisteredTrayItem {
                service: sender.to_string(),
                path: service,
            });
        }

        if let Some((bus, path)) = service.split_once('/') {
            if !bus.is_empty() && !path.is_empty() {
                return Ok(RegisteredTrayItem {
                    service: bus.into(),
                    path: format!("/{path}"),
                });
            }
        }

        Ok(RegisteredTrayItem {
            service,
            path: "/StatusNotifierItem".into(),
        })
    }
}

#[interface(name = "org.kde.StatusNotifierWatcher")]
impl StatusNotifierWatcher {
    fn register_status_notifier_item(
        &mut self,
        service: String,
        #[zbus(header)] header: Header<'_>,
        #[zbus(signal_emitter)] emitter: SignalEmitter<'_>,
    ) -> fdo::Result<()> {
        let item = Self::normalize_item(service, header)?;
        let item_id = Self::item_id(&item.service, &item.path);
        let mut items = self.state.items.lock().unwrap();
        if !items
            .iter()
            .any(|i| i.service == item.service && i.path == item.path)
        {
            items.push(item);
            let _ = block_on(Self::status_notifier_item_registered(
                &emitter, &item_id,
            ));
        }
        Ok(())
    }

    fn register_status_notifier_host(&self, _service: String) {}

    #[zbus(property)]
    fn registered_status_notifier_items(&self) -> Vec<String> {
        self.state
            .items
            .lock()
            .unwrap()
            .iter()
            .map(|item| Self::item_id(&item.service, &item.path))
            .collect()
    }

    #[zbus(property)]
    fn is_status_notifier_host_registered(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn protocol_version(&self) -> i32 {
        0
    }

    #[zbus(signal)]
    async fn status_notifier_item_registered(
        emitter: &SignalEmitter<'_>,
        service: &str,
    ) -> zbus::Result<()>;

    #[zbus(signal)]
    async fn status_notifier_item_unregistered(
        emitter: &SignalEmitter<'_>,
        service: &str,
    ) -> zbus::Result<()>;
}
