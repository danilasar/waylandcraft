package dev.evvie.waylandcraft.wm;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.gui.WindowManagerScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

public class WMAddon implements ClientModInitializer, WaylandCraftAddon {

	public static WMAddon INSTANCE;
	private static WaylandCraft wlc;
	private static KeyMapping keyOpenScreen;

	@Override
	public void onInitializeClient() {
		INSTANCE = this;
		keyOpenScreen = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.windowManager", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, WaylandCraft.KEYBIND_CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
	}

	@Override
	public void onBridgeReady(WaylandCraft wlcInstance, WaylandCraftBridge bridge) {
		wlc = wlcInstance;
	}

	private void onClientTick(Minecraft mc) {
		if (wlc == null || mc.player == null) return;
		if (keyOpenScreen.consumeClick()) {
			wlc.keyboardCaptureMode = WaylandCraft.KeyboardCaptureMode.NONE;
			wlc.pointerGrabs.releaseAll();
			mc.setScreen(new WindowManagerScreen(wlc));
		}
	}
}
