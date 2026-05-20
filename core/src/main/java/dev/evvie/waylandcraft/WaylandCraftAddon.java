package dev.evvie.waylandcraft;

import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;

public interface WaylandCraftAddon {
    void onBridgeReady(WaylandCraft wlc, WaylandCraftBridge bridge);
}
