package dev.evvie.waylandcraft.tray;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftAddon;
import dev.evvie.waylandcraft.block.TrayBlock;
import dev.evvie.waylandcraft.block.TrayBlockEntity;
import dev.evvie.waylandcraft.block.TrayBlockEntityRenderer;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.desktop.TrayManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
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

public class TrayAddon implements ClientModInitializer, WaylandCraftAddon {

	public static final String MOD_ID = "waylandcraft-tray";

	public static TrayManager trayManager;
	public static BlockEntityType<TrayBlockEntity> TRAY_BLOCK_ENTITY_TYPE;

	@Override
	public void onInitializeClient() {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "tray"));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "tray"));

		Block trayBlock = Registry.register(BuiltInRegistries.BLOCK, blockKey,
				new TrayBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.STONE).setId(blockKey)));

		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(trayBlock, new Item.Properties().setId(itemKey)));

		TRAY_BLOCK_ENTITY_TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
				Identifier.fromNamespaceAndPath(MOD_ID, "tray"),
				FabricBlockEntityTypeBuilder.create(TrayBlockEntity::new, trayBlock).build());

		BlockEntityRendererRegistry.register(TRAY_BLOCK_ENTITY_TYPE, TrayBlockEntityRenderer::new);
	}

	@Override
	public void onBridgeReady(WaylandCraft wlc, WaylandCraftBridge bridge) {
		trayManager = new TrayManager(wlc);
	}
}
