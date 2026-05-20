use crate::process::spawn;
use cosmic_freedesktop_icons::lookup;
use freedesktop_desktop_entry::{
    DesktopEntry, current_desktop, desktop_entries, find_app_by_id,
    get_languages_from_env, unicase::Ascii,
};
use std::ffi::OsString;
use std::path::{Path, PathBuf};

pub struct XDGSpecHelper {
    locales: Vec<String>,
    entries: Vec<DesktopEntry>,
    current_desktops: Vec<String>,
}

pub struct RawDesktopEntry {
    pub app_id: String,
    pub name: Option<String>,
    pub generic_name: Option<String>,
    pub exec: Option<String>,
    pub exec_terminal: bool,
    pub comment: Option<String>,
    pub keywords: Vec<String>,
    pub categories: Vec<String>,
    pub visible: bool,
    pub icon_path: Option<String>,
}

impl XDGSpecHelper {
    pub fn init() -> Self {
        let locales = get_languages_from_env();
        let current_desktops = current_desktop().unwrap_or_default();
        let entries = desktop_entries(&locales);

        XDGSpecHelper {
            locales,
            entries,
            current_desktops,
        }
    }

    fn to_raw(&self, entry: &DesktopEntry) -> RawDesktopEntry {
        let icon = self.resolve_icon_path(entry);
        let mut visible = true;
        if entry.hidden() || entry.no_display() {
            visible = false;
        }

        let keywords = entry
            .keywords(&self.locales)
            .unwrap_or_default()
            .iter_mut()
            .map(|k| k.to_mut().clone())
            .collect();

        let categories = entry
            .categories()
            .unwrap_or_default()
            .iter()
            .map(|c| (*c).into())
            .collect();

        RawDesktopEntry {
            app_id: entry.id().into(),
            name: entry.name(&self.locales).map(|c| c.into_owned()),
            generic_name: entry
                .generic_name(&self.locales)
                .map(|c| c.into_owned()),
            exec: entry.exec().map(|s| s.into()),
            exec_terminal: entry.terminal(),
            comment: entry.comment(&self.locales).map(|c| c.into_owned()),
            keywords,
            categories,
            visible,
            icon_path: icon.map(|p| p.into_os_string().into_string().unwrap()),
        }
    }

    pub fn load_entry(&self, path: PathBuf) -> Option<RawDesktopEntry> {
        let entry = DesktopEntry::from_path(path, Some(&self.locales)).ok()?;
        if !self.should_include(&entry) {
            return None;
        }
        Some(self.to_raw(&entry))
    }

    pub fn get_raw_entries(&self) -> Vec<RawDesktopEntry> {
        self.entries
            .iter()
            .filter(|e| self.should_include(e))
            .map(|e| self.to_raw(e))
            .collect()
    }

    fn resolve_icon_path(&self, entry: &DesktopEntry) -> Option<PathBuf> {
        let icon = entry.icon()?;

        // Absolute icon path
        let abspath = PathBuf::from(icon);
        if abspath.is_absolute() && abspath.is_file() {
            return Some(abspath);
        }

        // Lookup 128x128 icons
        let path = lookup(icon).with_size(128).with_scale(1).find();
        if path.is_some() {
            return path;
        }

        // Lookup 64x64 icons
        let path = lookup(icon).with_size(64).with_scale(1).find();
        if path.is_some() {
            return path;
        }

        // Fallback to any icon paths
        lookup(icon).find()
    }

    fn should_include(&self, entry: &DesktopEntry) -> bool {
        if entry.hidden() {
            return false;
        }

        if entry.type_().is_some_and(|t| t != "Application") {
            return false;
        }

        if entry.name(&self.locales).is_none() {
            return false;
        }

        if entry.exec().is_none() {
            return false;
        }

        if let Some(only_show_in) = entry.only_show_in()
            && !desktop_list_matches(&only_show_in, &self.current_desktops)
        {
            return false;
        }

        if let Some(not_show_in) = entry.not_show_in()
            && desktop_list_matches(&not_show_in, &self.current_desktops)
        {
            return false;
        }

        if let Some(try_exec) = entry.try_exec()
            && !executable_exists(try_exec)
        {
            return false;
        }

        true
    }

    pub fn exec_app(
        &self,
        app_id: String,
        env: Vec<(OsString, OsString)>,
    ) -> bool {
        self._exec_app(app_id, env).is_some()
    }

    fn _exec_app(
        &self,
        app_id: String,
        env: Vec<(OsString, OsString)>,
    ) -> Option<()> {
        let entry = find_app_by_id(&self.entries, Ascii::new(&app_id))?;
        if !self.should_include(entry) {
            return None;
        }
        let exec = entry.exec()?;
        let mut args = split_exec(entry, exec, &self.locales).ok()?;

        if args.is_empty() {
            return None;
        }

        let mut cmd = args.remove(0);
        if entry.terminal() {
            let terminal = terminal_command()?;
            let mut terminal_args = terminal.1;
            terminal_args.push(cmd);
            terminal_args.append(&mut args);
            cmd = terminal.0;
            args = terminal_args;
        }

        spawn(cmd, args, env).ok()?;

        Some(())
    }
}

fn desktop_list_matches(
    entry_desktops: &[&str],
    current_desktops: &[String],
) -> bool {
    entry_desktops
        .iter()
        .filter(|d| !d.is_empty())
        .any(|entry_desktop| {
            current_desktops
                .iter()
                .any(|current| entry_desktop.eq_ignore_ascii_case(current))
                || entry_desktop.eq_ignore_ascii_case("WaylandCraft")
        })
}

fn executable_exists(command: &str) -> bool {
    let path = Path::new(command);
    if path.components().count() > 1 {
        return is_executable(path);
    }

    std::env::var_os("PATH")
        .map(|paths| {
            std::env::split_paths(&paths)
                .any(|dir| is_executable(&dir.join(command)))
        })
        .unwrap_or(false)
}

#[cfg(unix)]
fn is_executable(path: &Path) -> bool {
    use std::os::unix::fs::PermissionsExt;

    path.is_file()
        && path
            .metadata()
            .map(|m| m.permissions().mode() & 0o111 != 0)
            .unwrap_or(false)
}

#[cfg(not(unix))]
fn is_executable(path: &Path) -> bool {
    path.is_file()
}

fn terminal_command() -> Option<(String, Vec<String>)> {
    if let Some(terminal) = std::env::var("TERMINAL")
        .ok()
        .filter(|terminal| executable_exists(terminal))
    {
        return Some((terminal, vec!["-e".into()]));
    }

    [
        ("x-terminal-emulator", "-e"),
        ("foot", "-e"),
        ("alacritty", "-e"),
        ("kitty", "-e"),
        ("wezterm", "start"),
        ("konsole", "-e"),
        ("gnome-terminal", "--"),
        ("xterm", "-e"),
    ]
    .iter()
    .find(|(cmd, _)| executable_exists(cmd))
    .map(|(cmd, exec_arg)| ((*cmd).into(), vec![(*exec_arg).into()]))
}

fn split_exec<L>(
    entry: &DesktopEntry,
    exec: &str,
    locales: &[L],
) -> Result<Vec<String>, ()>
where
    L: AsRef<str>,
{
    let parts = shlex::split(exec).ok_or(())?;
    let mut uparts = vec![];
    for part in parts {
        match expand_field_code(entry, &part, locales)? {
            FieldExpansion::None => {}
            FieldExpansion::One(arg) => uparts.push(arg),
            FieldExpansion::Many(args) => uparts.extend(args),
        }
    }
    Ok(uparts)
}

enum FieldExpansion {
    None,
    One(String),
    Many(Vec<String>),
}

fn expand_field_code<L>(
    entry: &DesktopEntry,
    arg: &str,
    locales: &[L],
) -> Result<FieldExpansion, ()>
where
    L: AsRef<str>,
{
    match arg {
        "%f" | "%F" | "%u" | "%U" => return Ok(FieldExpansion::None),
        "%i" => {
            if let Some(icon) = entry.icon() {
                return Ok(FieldExpansion::Many(vec![
                    "--icon".into(),
                    icon.into(),
                ]));
            }
            return Ok(FieldExpansion::None);
        }
        "%c" => {
            return Ok(entry
                .name(locales)
                .map(|name| FieldExpansion::One(name.into_owned()))
                .unwrap_or(FieldExpansion::None));
        }
        "%k" => {
            return Ok(FieldExpansion::One(
                entry.path.to_string_lossy().into_owned(),
            ));
        }
        "%d" | "%D" | "%n" | "%N" | "%v" | "%m" => {
            return Ok(FieldExpansion::None);
        }
        _ => {}
    }

    let mut output = String::new();
    let mut iter = arg.chars();
    while let Some(c) = iter.next() {
        if c == '%' {
            // Next character has to follow, otherwise error
            let c2 = match iter.next() {
                Some(a) => a,
                None => return Err(()),
            };
            if c2 == '%' {
                output.push('%');
            } else {
                return Err(());
            }
        } else {
            // Normal character
            output.push(c);
        }
    }

    Ok(FieldExpansion::One(output))
}
