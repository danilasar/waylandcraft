package dev.evvie.waylandcraft.xdg;

import org.jetbrains.annotations.Nullable;
import java.util.List;

public interface IXDGManager {
	@Nullable IDesktopEntry forAppId(String appId);
	List<? extends IDesktopEntry> allEntries();
}
