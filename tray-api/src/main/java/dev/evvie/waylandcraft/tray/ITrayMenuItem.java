package dev.evvie.waylandcraft.tray;

import org.jetbrains.annotations.Nullable;

public interface ITrayMenuItem {
	@Nullable String getLabel();
	boolean isSeparator();
	@Nullable Boolean getCheckboxState();
}
