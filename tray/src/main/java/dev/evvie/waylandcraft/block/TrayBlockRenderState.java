package dev.evvie.waylandcraft.block;

import java.util.List;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;

public class TrayBlockRenderState extends BlockEntityRenderState {
	public List<Identifier> icons = List.of();
	public long iconsVersion = -1;
}
