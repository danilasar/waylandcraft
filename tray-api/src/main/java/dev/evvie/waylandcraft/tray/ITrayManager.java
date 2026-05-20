package dev.evvie.waylandcraft.tray;

import java.util.List;

public interface ITrayManager {
	List<? extends ITrayItem> items();
	List<? extends ITrayMenuItem> menuItems(ITrayItem item);
}
