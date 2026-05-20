package dev.evvie.waylandcraft.gui;

import java.util.List;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.tray.TrayAddon;
import dev.evvie.waylandcraft.desktop.TrayItem;
import dev.evvie.waylandcraft.desktop.TrayMenuItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class TrayOverlay {
	private static final int ICON_SIZE = 14;
	private static final int ICON_GAP = 4;
	private static final int MARGIN = 6;

	private final WaylandCraft wlc;
	private TrayMenuPopup menuPopup = null;

	public TrayOverlay(WaylandCraft wlc) {
		this.wlc = wlc;
	}

	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if(TrayAddon.trayManager == null) return;

		int x = context.guiWidth() - MARGIN;
		for(TrayItem item : TrayAddon.trayManager.items()) {
			Identifier icon = item.getIcon();
			if(icon == null) continue;

			x -= ICON_SIZE;
			context.blit(icon, x, MARGIN, x + ICON_SIZE, MARGIN + ICON_SIZE, 0.0f, 1.0f, 0.0f, 1.0f);
			x -= ICON_GAP;
		}

		if(menuPopup != null) {
			menuPopup.extractRenderState(context, mouseX, mouseY);
		}
	}

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if(TrayAddon.trayManager == null) return false;

		TrayItem trayItem = trayItemAt(mouseX, mouseY);
		if(trayItem != null) {
			menuPopup = null;
			if(button == 0) return wlc.bridge.activateTrayItem(trayItem.service, trayItem.path);
			if(button == 1) {
				openTrayMenu(trayItem);
				return true;
			}
			return true;
		}

		if(menuPopup != null) {
			if(menuPopup.mouseClicked(mouseX, mouseY)) return true;
			menuPopup = null;
		}

		return false;
	}

	private TrayItem trayItemAt(double mouseX, double mouseY) {
		if(mouseY < MARGIN || mouseY > MARGIN + ICON_SIZE) return null;

		int x = Minecraft.getInstance().getWindow().getGuiScaledWidth() - MARGIN;
		for(TrayItem item : TrayAddon.trayManager.items()) {
			if(item.getIcon() == null) continue;

			x -= ICON_SIZE;
			if(mouseX >= x && mouseX <= x + ICON_SIZE) return item;
			x -= ICON_GAP;
		}
		return null;
	}

	private void openTrayMenu(TrayItem item) {
		List<TrayMenuItem> items = TrayAddon.trayManager.menuItems(item);
		if(items.isEmpty()) {
			wlc.bridge.openTrayItemContextMenu(item.service, item.path);
			return;
		}
		int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		menuPopup = new TrayMenuPopup(wlc, item, items, screenWidth - MARGIN, MARGIN + ICON_SIZE + 4, () -> menuPopup = null);
	}
}
