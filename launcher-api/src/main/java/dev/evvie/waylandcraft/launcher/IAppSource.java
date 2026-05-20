package dev.evvie.waylandcraft.launcher;

import dev.evvie.waylandcraft.xdg.IDesktopEntry;
import java.util.List;

public interface IAppSource {
	List<? extends IDesktopEntry> getEntries();
}
