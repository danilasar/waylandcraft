package dev.evvie.waylandcraft.block;

import dev.evvie.waylandcraft.tray.TrayAddon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TrayBlockEntity extends BlockEntity {

	public TrayBlockEntity(BlockPos pos, BlockState state) {
		super(TrayAddon.TRAY_BLOCK_ENTITY_TYPE, pos, state);
	}
}
