package dev.evvie.waylandcraft.desktop;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import dev.evvie.waylandcraft.WaylandCraft;

public class TrayManager {
	private final WaylandCraft wlc;
	private long lastRefresh = 0;
	private List<TrayItem> items = List.of();
	public long version = 0;
	private HashMap<String, TrayItem> cache = new HashMap<String, TrayItem>();
	
	public TrayManager(WaylandCraft wlc) {
		this.wlc = wlc;
	}
	
	public List<TrayItem> items() {
		long now = System.currentTimeMillis();
		if(now - lastRefresh > 3000) {
			refresh();
			lastRefresh = now;
		}
		return items;
	}
	
	private void refresh() {
		RawTrayItem[] rawItems = wlc.bridge.loadTrayItems();
		ArrayList<TrayItem> updated = new ArrayList<TrayItem>();
		HashMap<String, TrayItem> updatedCache = new HashMap<String, TrayItem>();
		for(RawTrayItem raw : rawItems) {
			if("Passive".equals(raw.status)) continue;
			
			String id = raw.service + raw.path;
			TrayItem item = cache.get(id);
			if(item == null || !same(item.iconPath, raw.iconPath)) {
				item = new TrayItem(raw);
			}
			updated.add(item);
			updatedCache.put(id, item);
		}
		cache = updatedCache;
		items = List.copyOf(updated);
		version++;
	}
	
	private boolean same(String a, String b) {
		if(a == null) return b == null;
		return a.equals(b);
	}
	
	public List<TrayMenuItem> menuItems(TrayItem item) {
		RawTrayMenuItem[] rawItems = wlc.bridge.loadTrayMenuItems(item.service, item.path);
		return Arrays.stream(rawItems).map(TrayMenuItem::new).toList();
	}
}
