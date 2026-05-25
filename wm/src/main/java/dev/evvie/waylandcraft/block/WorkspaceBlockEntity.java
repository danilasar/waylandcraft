package dev.evvie.waylandcraft.block;

import dev.evvie.waylandcraft.wm.WMAddon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class WorkspaceBlockEntity extends BlockEntity {

	private int linkedWorkspaceIndex = -1;

	public WorkspaceBlockEntity(BlockPos pos, BlockState state) {
		super(WMAddon.WORKSPACE_BLOCK_ENTITY_TYPE, pos, state);
	}

	public int getLinkedWorkspaceIndex() {
		return linkedWorkspaceIndex;
	}

	public void setLinkedWorkspaceIndex(int linkedWorkspaceIndex) {
		this.linkedWorkspaceIndex = linkedWorkspaceIndex;
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		linkedWorkspaceIndex = input.getIntOr("LinkedWorkspaceIndex", -1);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("LinkedWorkspaceIndex", linkedWorkspaceIndex);
	}
}
