package dev.evvie.waylandcraft.tray;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.desktop.TrayManager;
import net.fabricmc.api.ClientModInitializer;

public class TrayAddon implements ClientModInitializer, WaylandCraftAddon {

	public static TrayManager trayManager;

	@Override
	public void onInitializeClient() {}

	@Override
	public void onBridgeReady(WaylandCraft wlc, WaylandCraftBridge bridge) {
		trayManager = new TrayManager(wlc);
	}
}
