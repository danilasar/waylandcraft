package dev.evvie.waylandcraft.gui;

import java.awt.Color;
import java.util.List;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.desktop.TrayItem;
import dev.evvie.waylandcraft.desktop.TrayMenuItem;
import dev.evvie.waylandcraft.tray.TrayAddon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

public class TrayScreen extends Screen {

	private static final int ICON_SIZE = 32;
	private static final int ICON_LABEL_GAP = 3;
	private static final int ITEM_WIDTH = ICON_SIZE + 16;
	private static final int ITEM_HEIGHT = ICON_SIZE + ICON_LABEL_GAP + 9 + 4;
	private static final int PANEL_PADDING = 10;
	private static final int PANEL_HEIGHT = ITEM_HEIGHT + PANEL_PADDING * 2 + 14; // 14 for title

	private final WaylandCraft wlc;
	private TrayMenuPopup menuPopup = null;

	public TrayScreen(WaylandCraft wlc) {
		super(Component.literal("System Tray"));
		this.wlc = wlc;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(context, mouseX, mouseY, partialTick);

		List<TrayItem> items = trayItems();
		if(items.isEmpty()) {
			drawEmptyState(context);
			return;
		}

		int panelWidth = Math.max(120, items.size() * ITEM_WIDTH + PANEL_PADDING * 2);
		int panelX = width / 2 - panelWidth / 2;
		int panelY = height / 2 - PANEL_HEIGHT / 2;

		// Background
		context.fill(panelX, panelY, panelX + panelWidth, panelY + PANEL_HEIGHT, ARGB.color(220, 18, 18, 18));
		context.outline(panelX, panelY, panelWidth, PANEL_HEIGHT, Color.white.getRGB());

		// Title
		Font font = Minecraft.getInstance().font;
		context.text(font, getTitle(), panelX + PANEL_PADDING, panelY + PANEL_PADDING, Color.white.getRGB(), false);

		// Items
		int itemsY = panelY + PANEL_PADDING + 14;
		int itemX = panelX + PANEL_PADDING;
		for(TrayItem item : items) {
			drawTrayItem(context, item, itemX, itemsY, mouseX, mouseY, font);
			itemX += ITEM_WIDTH;
		}

		// Popup
		if(menuPopup != null) {
			menuPopup.extractRenderState(context, mouseX, mouseY);
		}
	}

	private void drawTrayItem(GuiGraphicsExtractor context, TrayItem item, int x, int y, int mouseX, int mouseY, Font font) {
		Identifier icon = item.getIcon();
		boolean hovered = menuPopup == null && mouseX >= x && mouseX < x + ITEM_WIDTH && mouseY >= y && mouseY < y + ITEM_HEIGHT;

		if(hovered) {
			context.fill(x, y, x + ITEM_WIDTH, y + ITEM_HEIGHT, ARGB.color(80, 80, 80, 80));
		}

		if(icon != null) {
			int iconX = x + (ITEM_WIDTH - ICON_SIZE) / 2;
			context.blit(icon, iconX, y, iconX + ICON_SIZE, y + ICON_SIZE, 0.0f, 1.0f, 0.0f, 1.0f);
		}

		String label = item.title != null ? item.title : item.service;
		if(label != null && label.length() > 8) label = label.substring(0, 7) + "…";
		if(label != null) {
			int textX = x + ITEM_WIDTH / 2 - font.width(label) / 2;
			context.text(font, label, textX, y + ICON_SIZE + ICON_LABEL_GAP, Color.lightGray.getRGB(), false);
		}
	}

	private void drawEmptyState(GuiGraphicsExtractor context) {
		Font font = Minecraft.getInstance().font;
		String msg = "No tray items";
		int x = width / 2 - font.width(msg) / 2;
		int y = height / 2 - font.lineHeight / 2;
		context.text(font, msg, x, y, Color.gray.getRGB(), false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if(menuPopup != null) {
			if(menuPopup.mouseClicked(event.x(), event.y())) return true;
			menuPopup = null;
			return true;
		}

		List<TrayItem> items = trayItems();
		if(items.isEmpty()) return super.mouseClicked(event, doubleClick);

		int panelWidth = Math.max(120, items.size() * ITEM_WIDTH + PANEL_PADDING * 2);
		int panelX = width / 2 - panelWidth / 2;
		int itemsY = height / 2 - PANEL_HEIGHT / 2 + PANEL_PADDING + 14;
		int itemX = panelX + PANEL_PADDING;

		for(TrayItem item : items) {
			if(event.x() >= itemX && event.x() < itemX + ITEM_WIDTH && event.y() >= itemsY && event.y() < itemsY + ITEM_HEIGHT) {
				if(event.button() == 0) {
					wlc.bridge.activateTrayItem(item.service, item.path);
					return true;
				}
				if(event.button() == 1) {
					openContextMenu(item, itemX + ITEM_WIDTH, itemsY);
					return true;
				}
			}
			itemX += ITEM_WIDTH;
		}

		return super.mouseClicked(event, doubleClick);
	}

	private void openContextMenu(TrayItem item, int anchorX, int anchorY) {
		if(TrayAddon.trayManager == null) return;
		List<TrayMenuItem> menuItems = TrayAddon.trayManager.menuItems(item);
		if(menuItems.isEmpty()) {
			wlc.bridge.openTrayItemContextMenu(item.service, item.path);
			return;
		}
		menuPopup = new TrayMenuPopup(wlc, item, menuItems, anchorX, anchorY, () -> menuPopup = null);
	}

	private List<TrayItem> trayItems() {
		if(TrayAddon.trayManager == null) return List.of();
		return TrayAddon.trayManager.items();
	}
}
