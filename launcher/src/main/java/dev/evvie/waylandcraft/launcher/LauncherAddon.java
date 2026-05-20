package dev.evvie.waylandcraft.launcher;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.gui.AppLauncherScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

public class LauncherAddon implements ClientModInitializer, WaylandCraftAddon {

	public static LauncherAddon INSTANCE;
	private static WaylandCraft wlc;
	private static KeyMapping keyOpenAppLauncher;

	@Override
	public void onInitializeClient() {
		INSTANCE = this;
		keyOpenAppLauncher = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.appLauncher", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, WaylandCraft.KEYBIND_CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
	}

	@Override
	public void onBridgeReady(WaylandCraft wlcInstance, WaylandCraftBridge bridge) {
		wlc = wlcInstance;
	}

	private void onClientTick(Minecraft mc) {
		if (wlc == null || mc.player == null) return;
		if (keyOpenAppLauncher.consumeClick()) {
			mc.setScreen(new AppLauncherScreen(wlc));
		}
	}
}
