package dev.evvie.waylandcraft.xdg;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.desktop.DesktopEntry;
import dev.evvie.waylandcraft.desktop.XDGDesktopManager;
import net.fabricmc.api.ClientModInitializer;

public class XDGAddon implements ClientModInitializer, WaylandCraftAddon {

	public static XDGDesktopManager xdgManager;

	@Override
	public void onInitializeClient() {}

	@Override
	public void onBridgeReady(WaylandCraft wlc, WaylandCraftBridge bridge) {
		xdgManager = new XDGDesktopManager(wlc);
		wlc.iconResolver = appId -> {
			XDGDesktopManager mgr = xdgManager;
			if(mgr == null) return null;
			DesktopEntry entry = mgr.forAppId(appId);
			return entry != null ? entry.getIcon() : null;
		};
	}
}
