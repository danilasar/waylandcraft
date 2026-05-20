package dev.evvie.waylandcraft.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.tray.TrayAddon;
import dev.evvie.waylandcraft.desktop.TrayItem;
import dev.evvie.waylandcraft.desktop.TrayMenuItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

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
		menuPopup = new TrayMenuPopup(item, items);
	}
	
	private class TrayMenuPopup {
		private final TrayItem trayItem;
		private List<TrayMenuItem> items;
		private final HashSet<Integer> expanded = new HashSet<Integer>();
		private final int x;
		private final int y;
		private final int width;
		private final int rowHeight;
		
		private TrayMenuPopup(TrayItem trayItem, List<TrayMenuItem> items) {
			this.trayItem = trayItem;
			this.items = items;
			
			Font font = Minecraft.getInstance().font;
			int maxTextWidth = 80;
			for(TrayMenuItem item : items) {
				if(item.separator) continue;
				maxTextWidth = Math.max(maxTextWidth, item.depth * 12 + font.width(menuLabel(item)) + (item.hasChildren ? 10 : 0));
			}
			
			this.rowHeight = font.lineHeight + 6;
			this.width = Math.min(240, maxTextWidth + 24);
			this.x = Math.max(2, Minecraft.getInstance().getWindow().getGuiScaledWidth() - width - MARGIN);
			this.y = MARGIN + ICON_SIZE + 4;
		}
		
		private void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY) {
			Font font = Minecraft.getInstance().font;
			int height = height();
			context.fill(x, y, x + width, y + height, ARGB.color(230, 12, 12, 12));
			context.outline(x, y, width, height, Color.white.getRGB());
			
			int rowY = y + 2;
			for(TrayMenuItem item : visibleItems()) {
				if(item.separator) {
					int lineY = rowY + rowHeight / 2;
					context.fill(x + 5, lineY, x + width - 5, lineY + 1, Color.darkGray.getRGB());
					rowY += rowHeight;
					continue;
				}
				
				boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= rowY && mouseY <= rowY + rowHeight;
				if(hovered && item.enabled) {
					context.fill(x + 2, rowY, x + width - 2, rowY + rowHeight, ARGB.color(160, 70, 70, 70));
				}
				
				int color = item.enabled ? Color.white.getRGB() : Color.gray.getRGB();
				int textX = x + 8 + item.depth * 12;
				context.text(font, menuLabel(item), textX, rowY + 3, color, true);
				if(item.hasChildren) {
					context.text(font, expanded.contains(item.id) ? "<" : ">", x + width - 13, rowY + 3, color, true);
				}
				rowY += rowHeight;
			}
		}
		
		private boolean mouseClicked(double mouseX, double mouseY) {
			int height = height();
			if(mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) return false;
			
			int idx = (int) ((mouseY - y - 2) / rowHeight);
			List<TrayMenuItem> visibleItems = visibleItems();
			if(idx < 0 || idx >= visibleItems.size()) return true;
			
			TrayMenuItem item = visibleItems.get(idx);
			if(item.enabled && !item.separator && item.hasChildren) {
				if(expanded.contains(item.id)) {
					expanded.remove(item.id);
				}
				else {
					wlc.bridge.aboutToShowTrayMenuItem(trayItem.service, trayItem.path, item.id);
					expanded.add(item.id);
					items = TrayAddon.trayManager.menuItems(trayItem);
				}
			}
			else if(item.enabled && !item.separator) {
				wlc.bridge.clickTrayMenuItem(trayItem.service, trayItem.path, item.id);
				menuPopup = null;
			}
			return true;
		}
		
		private int height() {
			return Math.max(1, visibleItems().size()) * rowHeight + 4;
		}
		
		private List<TrayMenuItem> visibleItems() {
			ArrayList<TrayMenuItem> visible = new ArrayList<TrayMenuItem>();
			boolean[] depthVisible = new boolean[32];
			depthVisible[0] = true;
			for(TrayMenuItem item : items) {
				int depth = Math.clamp(item.depth, 0, depthVisible.length - 1);
				boolean itemVisible = depthVisible[depth];
				if(itemVisible) visible.add(item);
				
				if(depth + 1 < depthVisible.length) {
					depthVisible[depth + 1] = itemVisible && item.hasChildren && expanded.contains(item.id);
					for(int i = depth + 2; i < depthVisible.length; i++) {
						depthVisible[i] = false;
					}
				}
			}
			return visible;
		}
		
		private String menuLabel(TrayMenuItem item) {
			String label = item.label == null || item.label.isBlank() ? "(untitled)" : item.label;
			label = label.replace("__", "\u0000").replace("_", "").replace("\u0000", "_");
			if(item.toggleState == 1) return "[x] " + label;
			if(item.toggleState == 0) return "[ ] " + label;
			return label;
		}
	}
}
