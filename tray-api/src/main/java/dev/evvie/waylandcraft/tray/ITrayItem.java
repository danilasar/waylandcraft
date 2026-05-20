package dev.evvie.waylandcraft.tray;

import org.jetbrains.annotations.Nullable;
import net.minecraft.resources.Identifier;

public interface ITrayItem {
	String getService();
	String getPath();
	@Nullable Identifier getIcon();
}
