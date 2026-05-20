package dev.evvie.waylandcraft.xdg;

import org.jetbrains.annotations.Nullable;
import net.minecraft.resources.Identifier;

public interface IDesktopEntry {
	String getAppId();
	String getName();
	@Nullable String getGenericName();
	@Nullable String getComment();
	@Nullable Identifier getIcon();
	boolean isVisible();
}
