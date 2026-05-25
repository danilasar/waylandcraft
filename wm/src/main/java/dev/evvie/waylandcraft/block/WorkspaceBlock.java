package dev.evvie.waylandcraft.block;

import com.mojang.serialization.MapCodec;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.gui.WindowManagerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class WorkspaceBlock extends BaseEntityBlock {

	public static final MapCodec<WorkspaceBlock> CODEC = simpleCodec(WorkspaceBlock::new);

	public WorkspaceBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WorkspaceBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if(level.isClientSide()) {
			BlockEntity be = level.getBlockEntity(pos);
			if (be instanceof WorkspaceBlockEntity workspaceBE) {
				Minecraft.getInstance().setScreen(new WindowManagerScreen(WaylandCraft.instance, workspaceBE.getLinkedWorkspaceIndex(), workspaceBE));
			} else {
				Minecraft.getInstance().setScreen(new WindowManagerScreen(WaylandCraft.instance));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
