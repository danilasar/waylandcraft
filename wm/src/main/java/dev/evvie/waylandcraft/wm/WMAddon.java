package dev.evvie.waylandcraft.wm;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.block.WorkspaceBlock;
import dev.evvie.waylandcraft.block.WorkspaceBlockEntity;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.gui.WindowManagerScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

public class WMAddon implements ClientModInitializer, WaylandCraftAddon {

	public static final String MOD_ID = "waylandcraft-wm";

	public static WMAddon INSTANCE;
	private static WaylandCraft wlc;
	private static KeyMapping keyOpenScreen;
	public static WorkspaceManager workspaceManager;

	public static BlockEntityType<WorkspaceBlockEntity> WORKSPACE_BLOCK_ENTITY_TYPE;

	@Override
	public void onInitializeClient() {
		INSTANCE = this;
		keyOpenScreen = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.windowManager", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, WaylandCraft.KEYBIND_CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "workspace"));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "workspace"));

		Block workspaceBlock = Registry.register(BuiltInRegistries.BLOCK, blockKey,
				new WorkspaceBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.STONE).setId(blockKey)));

		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(workspaceBlock, new Item.Properties().setId(itemKey)));

		WORKSPACE_BLOCK_ENTITY_TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
				Identifier.fromNamespaceAndPath(MOD_ID, "workspace"),
				FabricBlockEntityTypeBuilder.create(WorkspaceBlockEntity::new, workspaceBlock).build());
	}

	@Override
	public void onBridgeReady(WaylandCraft wlcInstance, WaylandCraftBridge bridge) {
		wlc = wlcInstance;
		workspaceManager = new WorkspaceManager(4);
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
