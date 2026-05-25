package dev.evvie.waylandcraft.gui;

import java.awt.Color;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.wm.WMAddon;
import dev.evvie.waylandcraft.bridge.WLCAbstractWindow;
import dev.evvie.waylandcraft.bridge.WLCPopup;
import dev.evvie.waylandcraft.bridge.WLCSurface;
import dev.evvie.waylandcraft.bridge.WLCToplevel;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge;
import dev.evvie.waylandcraft.bridge.WaylandCraftBridge.Size;
import dev.evvie.waylandcraft.desktop.DesktopEntry;
import dev.evvie.waylandcraft.desktop.TrayMenuItem;
import dev.evvie.waylandcraft.desktop.TrayItem;
import dev.evvie.waylandcraft.desktop.TrayManager;
import dev.evvie.waylandcraft.desktop.XDGDesktopManager;
import dev.evvie.waylandcraft.tray.TrayAddon;
import dev.evvie.waylandcraft.xdg.XDGAddon;
import dev.evvie.waylandcraft.grabs.WindowGrab;
import dev.evvie.waylandcraft.mixin.IMouseHandlerMixin;
import dev.evvie.waylandcraft.render.RenderUtils;
import dev.evvie.waylandcraft.render.WindowFramebuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

public class WindowManagerScreen extends Screen {
	
	private WaylandCraft wlc;
	
	private SelectorWidget<WLCToplevel> selector;
	private ArrayList<Button> buttons = new ArrayList<Button>();
	private ArrayList<Button> workspaceButtons = new ArrayList<Button>();
	private Button grabButton;
	private Button resizeButton;
	private Button hideButton;
	private Button pinButton;
	private Button itemButton;
	private Button moveWsButton;
	private EditBox editLabel;
	private Button persistentToggle;
	private static final int TRAY_ICON_SIZE = 12;
	private static final int TRAY_ICON_GAP = 3;
	private static final int TRAY_Y = 15;
	private TrayMenuPopup trayMenuPopup = null;

	
	private boolean resizeMode = false;
	private WLCToplevel resizeToplevel = null;
	private double resizeLastX = Double.NaN;
	private double resizeLastY = Double.NaN;
	private int resizeWidth = -1;
	private int resizeHeight = -1;
	
	// GUI parameters (in GUI scale coordinates!!)
	private final int margin = 3;
	private final int leftMargin = 30;
	private final int topMargin = 40;
	private int areaWidth;
	private int areaHeight;
	private int guiScale;
	
	private WLCToplevel focused = null;
	private WLCToplevel lastFocused = null;
	
	// All window elements currently displayed, sorted by depth from bottom-most (root) to top-most (last leaf)
	public ArrayList<WindowElement> windows = new ArrayList<WindowElement>();
	
	private ImplicitGrab implicitGrab = null;
	private @Nullable dev.evvie.waylandcraft.block.WorkspaceBlockEntity sourceBlockEntity = null;
	private @Nullable WorkspaceEditPopup editPopup = null;
	
	public WindowManagerScreen(WaylandCraft wlc) {
		this(wlc, -1, null);
	}

	public WindowManagerScreen(WaylandCraft wlc, int initialWorkspace, @Nullable dev.evvie.waylandcraft.block.WorkspaceBlockEntity blockEntity) {
		super(Component.literal("Window Manager"));
		this.wlc = wlc;
		wlc.suppressWindowAutoFocus = true;
		this.sourceBlockEntity = blockEntity;

		if (WMAddon.workspaceManager != null) {
			if (initialWorkspace >= 0 && initialWorkspace < WMAddon.workspaceManager.getWorkspaces().size()) {
				WMAddon.workspaceManager.setActiveWorkspace(initialWorkspace);
				WMAddon.workspaceManager.setShowingAll(false);
			} else if (initialWorkspace == -2) { // Special case for "ALL"
				WMAddon.workspaceManager.setShowingAll(true);
			}
		}
	}
	
	@Override
	protected void init() {
		areaWidth = width - margin - leftMargin;
		areaHeight = height - margin - topMargin;
		
		int buttonWidth = width / 3 - 5;
		int buttonHeight = 17;
		
		selector = new SelectorWidget<WLCToplevel>(leftMargin - 1, topMargin - 17, areaWidth + 2, 17) {
			@Override
			public Component titleForElement(WLCToplevel element) {
				return Component.literal(Optional.ofNullable(element.title).or(() -> Optional.ofNullable(element.appID)).orElse(""));
			}
			
			@Override
			public boolean elementDimColor(WLCToplevel element) {
				return !wlc.hasDisplayFor(element);
			}
			
			@Override
			public @Nullable Identifier iconForElement(WLCToplevel element) {
				XDGDesktopManager xdgMgr = XDGAddon.xdgManager;
				DesktopEntry entry = xdgMgr != null ? xdgMgr.forAppId(element.appID) : null;
				if(entry == null) return null;
				
				Identifier icon = entry.getIcon();
				if(icon == null) return null;
				
				return icon;
			}
		};
		addRenderableWidget(selector);

		if (WMAddon.workspaceManager != null) {
			int wsX = leftMargin;
			int wsY = topMargin - 17 - 22;

			Button allBtn = Button.builder(Component.literal("ALL"), b -> {
				WMAddon.workspaceManager.setShowingAll(true);
			}).pos(wsX, wsY).size(30, 18).build();
			addRenderableWidget(allBtn);
			wsX += 35;

			for (dev.evvie.waylandcraft.wm.IWorkspace ws : WMAddon.workspaceManager.getWorkspaces()) {
				final int idx = ws.getIndex();
				Button wsBtn = Button.builder(Component.literal(ws.getLabel()), b -> {
					WMAddon.workspaceManager.setActiveWorkspace(idx);
				}).pos(wsX, wsY).size(40, 18).build();
				addRenderableWidget(wsBtn);
				workspaceButtons.add(wsBtn);
				wsX += 45;
			}
		}
		
		grabButton = Button.builder(Component.literal("Grab"), this::onGrabPressed)
				.pos(width - buttonWidth - margin + 1, margin)
				.size(buttonWidth, buttonHeight)
				.build();
		buttons.add(grabButton);
		
		resizeButton = Button.builder(Component.literal("Resize"), this::onResizePressed)
				.pos(width / 2 - buttonWidth / 2, margin)
				.size(buttonWidth, buttonHeight)
				.build();
		buttons.add(resizeButton);
		
		hideButton = SpriteIconButton.builder(Component.literal("Hide"), this::onHidePressed, true)
				.sprite(Identifier.fromNamespaceAndPath("waylandcraft", "hide"), 15, 15)
				.size(22, 22)
				.build();
		hideButton.setPosition(3, topMargin);
		hideButton.setTooltip(Tooltip.create(Component.literal("Hide")));
		hideButton.setTooltipDelay(Duration.ofMillis(700));
		buttons.add(hideButton);
		
		pinButton = SpriteIconButton.builder(Component.literal("Pin"), this::onPinPressed, true)
				.sprite(Identifier.fromNamespaceAndPath("waylandcraft", "pin"), 15, 15)
				.size(22, 22)
				.build();
		pinButton.setPosition(3, topMargin + 30);
		pinButton.setTooltip(Tooltip.create(Component.literal("Pin")));
		pinButton.setTooltipDelay(Duration.ofMillis(700));
		buttons.add(pinButton);
		
		itemButton = SpriteIconButton.builder(Component.literal("Give Window Item"), this::onItemPressed, true)
				.sprite(Identifier.fromNamespaceAndPath("waylandcraft", "window"), 16, 16)
				.size(22, 22)
				.build();
		itemButton.setPosition(3, topMargin + 60);
		itemButton.setTooltip(Tooltip.create(Component.literal("Give Window Item")));
		itemButton.setTooltipDelay(Duration.ofMillis(700));
		buttons.add(itemButton);

		moveWsButton = SpriteIconButton.builder(Component.literal("Move to WS"), this::onMoveWsPressed, true)
				.sprite(Identifier.fromNamespaceAndPath("waylandcraft", "move"), 16, 16)
				.size(22, 22)
				.build();
		moveWsButton.setPosition(3, topMargin + 90);
		moveWsButton.setTooltip(Tooltip.create(Component.literal("Move to Next Workspace")));
		moveWsButton.setTooltipDelay(Duration.ofMillis(700));
		buttons.add(moveWsButton);
		
		addRenderableWidget(grabButton);
		addRenderableWidget(resizeButton);
		addRenderableWidget(hideButton);
		addRenderableWidget(pinButton);
		addRenderableWidget(itemButton);
		addRenderableWidget(moveWsButton);

		editLabel = new EditBox(Minecraft.getInstance().font, 0, 0, 80, 12, Component.literal("Label"));
		editLabel.visible = false;
		addRenderableWidget(editLabel);

		persistentToggle = Button.builder(Component.literal("Persistent: No"), b -> {
			if (editPopup != null) {
				editPopup.togglePersistent();
				b.setMessage(Component.literal("Persistent: " + (editPopup.workspace.isPersistent() ? "Yes" : "No")));
			}
		}).pos(0, 0).size(80, 12).build();
		persistentToggle.visible = false;
		addRenderableWidget(persistentToggle);
		
		wlc.bridge.activateKeyboard();
	}
	
	private void onGrabPressed(Button button) {
		if(focused == null) return;
		
		wlc.pointerGrabs.startExclusive(new WindowGrab(wlc.getOrCreateDisplay(focused), 0));
		this.onClose();
	}
	
	private void onHidePressed(Button button) {
		if(focused == null) return;
		
		wlc.displays.removeIf((w) -> w.window == focused);
	}
	
	private void onResizePressed(Button button) {
		if(focused == null || focused.fullscreen) return;
		
		wlc.bridge.sendMotionOutside();
		GLFW.glfwSetInputMode(Minecraft.getInstance().getWindow().handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
		
		resizeMode = true;
		resizeToplevel = focused;
		resizeWidth = focused.geometry.width();
		resizeHeight = focused.geometry.height();
		resizeLastX = resizeLastY = Double.NaN;
	}
	
	private void onPinPressed(Button button) {
		if(focused == null) return;
		
		if(wlc.pinnedToplevel != focused) wlc.pinnedToplevel = focused;
		else wlc.pinnedToplevel = null;
	}
	
	private void onItemPressed(Button button) {
		if(focused == null) return;
		wlc.itemManager.giveItem(focused);
	}

	private void onMoveWsPressed(Button button) {
		if (focused == null || WMAddon.workspaceManager == null) return;
		int current = WMAddon.workspaceManager.getWorkspaceFor(focused.getHandle()).getIndex();
		int next = (current + 1) % WMAddon.workspaceManager.getWorkspaces().size();
		WMAddon.workspaceManager.moveToWorkspace(focused.getHandle(), next);
	}
	
	private void exitResizeMode() {
		if(resizeToplevel != null && resizeToplevel.isAlive()) wlc.bridge.resizeToplevel(resizeToplevel, resizeWidth, resizeHeight);
		
		long window = Minecraft.getInstance().getWindow().handle();
		GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
		
		/* <HACK> */
		/* The following code makes the game remember at what position the cursor is after it was moved in disabled mode during resize */
		double mouseX[] = new double[1];
		double mouseY[] = new double[1];
		GLFW.glfwGetCursorPos(window, mouseX, mouseY);
		
		MouseHandler mouseHandler = Minecraft.getInstance().mouseHandler;
		mouseHandler.setIgnoreFirstMove(); // don't accumulate any movement in accumulatedDX,DY
		((IMouseHandlerMixin) mouseHandler).invokeOnMove(window, mouseX[0], mouseY[0]);
		/* </HACK> */
		
		resizeMode = false;
		resizeToplevel = null;
	}
	
	@Override
	public boolean isPauseScreen() {
		return false;
	}
	
	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int i, int j, float f) {
		super.extractBlurredBackground(context);
		
		context.outline(leftMargin - 1, topMargin - 1, areaWidth + 2, areaHeight + 2, Color.white.getRGB());
		
		guiScale = (int) Minecraft.getInstance().getWindow().getGuiScale();
		wlc.bridge.setOutputBounds(areaWidth * guiScale, areaHeight * guiScale);
		
		WLCToplevel[] toplevels = wlc.bridge.getMappedToplevels();
		
		if (WMAddon.workspaceManager != null) {
			if (!WMAddon.workspaceManager.isShowingAll()) {
				int activeWs = WMAddon.workspaceManager.getActiveWorkspaceIndex();
				toplevels = java.util.Arrays.stream(toplevels)
						.filter(t -> WMAddon.workspaceManager.getWorkspaceFor(t.getHandle()).getIndex() == activeWs)
						.toArray(WLCToplevel[]::new);
			}
		}

		selector.setEntries(toplevels);
		
		if(resizeMode && !resizeToplevel.isAlive()) {
			exitResizeMode();
		}
		
		WLCToplevel renderToplevel = null;
		lastFocused = focused;
		
		if(!resizeMode) {
			// Update focus to toplevel that has highest focus priority
			focused = wlc.bridge.getMostRecentFocus();
			wlc.bridge.focusSurface(focused);
			
			// Update selected toplevel in selector to currently focused toplevel, only if it changed
			if(selector.selection() == null || focused != lastFocused) {
				selector.select(focused);
			}
			
			// When the selection has changed, change the currently focused toplevel
			if(selector.selection() != focused) {
				focused = selector.selection();
				wlc.bridge.focusSurface(focused);
			}
			
			renderToplevel = focused;
		}
		else {
			focused = null;
			renderToplevel = resizeToplevel;
			
			wlc.bridge.focusSurface(null);
			setFocused(null); // Unfocus any widgets too
		}
		
		windows.clear();
		
		float guiScale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		Matrix3x2fStack poseStack = context.pose();
		poseStack.pushMatrix();
		poseStack.scale(1 / guiScale, 1 / guiScale);
		
		if(renderToplevel != null) {
			prepareToplevel(renderToplevel);
			
			for(WindowElement element : windows) {
				WindowFramebuffer buf = element.window.framebuffer;
				if(buf == null) continue;
				
				int x = (int) element.x - buf.getXOff();
				int y = (int) element.y - buf.getYOff();
				int w = buf.getWidth();
				int h = buf.getHeight();
				
				RenderUtils.renderFramebuffer2D(context, buf, x, y, w, h);
			}
		}
		
		poseStack.popMatrix();
		
		buttons.forEach((b) -> b.setFocused(false));
		
		if(focused != null) {
			grabButton.active = true;
			resizeButton.active = true;
			hideButton.active = wlc.hasDisplayFor(focused);
			pinButton.active = true;
			itemButton.active = true;
			moveWsButton.active = true;
		}
		else {
			grabButton.active = false;
			resizeButton.active = false;
			hideButton.active = false;
			pinButton.active = false;
			itemButton.active = false;
			moveWsButton.active = false;
		}
		
		buttons.forEach((b) -> b.visible = true);
		selector.visible = true;
		
		if(focused != null && focused.fullscreen) {
			buttons.forEach((b) -> b.visible = false);
			selector.visible = false;
		}
		
		if (WMAddon.workspaceManager != null) {
			List<? extends dev.evvie.waylandcraft.wm.IWorkspace> workspaces = WMAddon.workspaceManager.getWorkspaces();
			for (int idx = 0; idx < workspaceButtons.size() && idx < workspaces.size(); idx++) {
				workspaceButtons.get(idx).setMessage(Component.literal(workspaces.get(idx).getLabel()));
			}
		}

		super.extractRenderState(context, i, j, f);
		extractTrayRenderState(context);
		extractTrayMenuRenderState(context, i, j);
		extractWorkspaceEditRenderState(context, i, j);
	}
	
	private void extractTrayRenderState(GuiGraphicsExtractor context) {
		if(TrayAddon.trayManager == null) return;
		
		int x = context.guiWidth() - 2;
		for(TrayItem item : TrayAddon.trayManager.items()) {
			Identifier icon = item.getIcon();
			if(icon == null) continue;

			x -= TRAY_ICON_SIZE;
			context.blit(icon, x, TRAY_Y, x + TRAY_ICON_SIZE, TRAY_Y + TRAY_ICON_SIZE, 0.0f, 1.0f, 0.0f, 1.0f);
			x -= TRAY_ICON_GAP;
		}
	}
	
	private void extractTrayMenuRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if(trayMenuPopup == null) return;
		trayMenuPopup.extractRenderState(context, mouseX, mouseY);
	}

	private void extractWorkspaceEditRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (editPopup == null) return;
		editPopup.extractRenderState(context, mouseX, mouseY);
	}
	
	@Override
	public void extractBackground(GuiGraphicsExtractor guiGraphics, int i, int j, float f) {
	}
	
	private HoveredSurface surfaceUnderPointer(double x, double y) {
		for(int i = windows.size() - 1; i >= 0; i--) {
			WindowElement element = windows.get(i);
			
			float sx = (float) x - element.x;
			float sy = (float) y - element.y;
			
			for(WLCSurface surface = element.window.getSurfaceTreeLast(); surface != null; surface = surface.getPrevChild()) {
				float rx = sx - surface.xSubpos;
				float ry = sy - surface.ySubpos;
				
				int width = surface.width();
				int height = surface.height();
				
				if(rx < 0 || ry < 0 || rx > width || ry > height) {
					continue;
				}
				
				if(!surface.isAlive()) continue;
				
				if(wlc.bridge.inputRegionContains(surface, rx, ry)) {
					return new HoveredSurface(surface, rx, ry);
				}
			}
		}
		
		return null;
	}
	
	@Override
	public void mouseMoved(double x, double y) {
		Size bounds = wlc.bridge.getOutputBounds();
		
		x *= guiScale;
		y *= guiScale;
		
		if(resizeMode) {
			wlc.bridge.sendMotionOutside();
			
			if(!resizeToplevel.isAlive()) {
				exitResizeMode();
				return;
			}
			
			if(Double.isNaN(resizeLastX) || Double.isNaN(resizeLastY)) {
				resizeLastX = x;
				resizeLastY = y;
			}
			
			int dx = (int) (x - resizeLastX) / 2;
			int dy = (int) (y - resizeLastY) / 2;
			resizeLastX = x;
			resizeLastY = y;
			
			resizeWidth += dx;
			resizeHeight += dy;
			
			resizeWidth = Math.clamp(resizeWidth, 0, bounds.width());
			resizeHeight = Math.clamp(resizeHeight, 0, bounds.height());
			
//			WaylandCraft.LOGGER.info("RESIZE " + resizeWidth + ", " + resizeHeight + " [" + resizeInitialWidth + ", " + resizeInitialHeight + "]");
			wlc.bridge.resizeToplevelInteractive(resizeToplevel, resizeWidth, resizeHeight);
			
			return;
		}
		
		HoveredSurface hovered = surfaceUnderPointer(x, y);
		
		if(implicitGrab != null && !implicitGrab.surface.isAlive()) implicitGrab = null;
		
		if(implicitGrab == null) {
			if(hovered != null) wlc.bridge.sendMotionRefocus(hovered.surface, hovered.rx, hovered.ry);
			else wlc.bridge.sendMotionOutside();
		}
		else {
			for(WindowElement elem : windows) {
				WLCSurface surface;
				for(surface = elem.window.getSurfaceTree(); surface != null && surface != implicitGrab.surface; surface = surface.getNextChild()) {}
				if(surface == implicitGrab.surface) {
					// Surface was found in this window elements' surface tree
					
					float rx = (float) x - elem.x - surface.xSubpos;
					float ry = (float) y - elem.y - surface.ySubpos;
					
					wlc.bridge.sendMotion(rx, ry);
					break;
				}
			}
		}
	}
	
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if(resizeMode) return true;

		if (editPopup != null) {
			if (editPopup.mouseClicked(event.x(), event.y(), event.button())) return true;
			editPopup = null;
			return true;
		}
		
		TrayItem trayItem = trayItemAt(event.x(), event.y());
		if(trayItem != null) {
			trayMenuPopup = null;
			if(event.button() == 0) return wlc.bridge.activateTrayItem(trayItem.service, trayItem.path);
			if(event.button() == 1) {
				openTrayMenu(trayItem);
				return true;
			}
			return true;
		}

		if (WMAddon.workspaceManager != null && event.button() == 1) {
			int wsX = leftMargin;
			int wsY = topMargin - 17 - 22;
			// Skip ALL button
			wsX += 35;
			for (dev.evvie.waylandcraft.wm.IWorkspace ws : WMAddon.workspaceManager.getWorkspaces()) {
				if (event.x() >= wsX && event.x() < wsX + 40 && event.y() >= wsY && event.y() < wsY + 18) {
					editPopup = new WorkspaceEditPopup(ws, (int) event.x(), (int) event.y());
					return true;
				}
				wsX += 45;
			}
		}
		
		if(trayMenuPopup != null) {
			if(trayMenuPopup.mouseClicked(event.x(), event.y())) return true;
			trayMenuPopup = null;
		}
		
		if(super.mouseClicked(event, doubleClick)) return true;
		
		double x = event.x() * guiScale;
		double y = event.y() * guiScale;
		
		HoveredSurface hovered = surfaceUnderPointer(x, y);
		if(implicitGrab == null && hovered != null) {
			implicitGrab = new ImplicitGrab(hovered.surface);
		}
		
		if(implicitGrab != null && !implicitGrab.pressedMouseButtons.contains(event.button())) {
			implicitGrab.pressedMouseButtons.add(event.button());
			wlc.bridge.sendButton(0x110 + event.button(), 1);
			
			return true;
		}
		
		return false;
	}
	
	private TrayItem trayItemAt(double mouseX, double mouseY) {
		if(TrayAddon.trayManager == null) return null;
		if(mouseY < TRAY_Y || mouseY > TRAY_Y + TRAY_ICON_SIZE) return null;

		int x = this.width - 2;
		for(TrayItem item : TrayAddon.trayManager.items()) {
			if(item.getIcon() == null) continue;

			x -= TRAY_ICON_SIZE;
			if(mouseX >= x && mouseX <= x + TRAY_ICON_SIZE) return item;
			x -= TRAY_ICON_GAP;
		}
		return null;
	}

	private void openTrayMenu(TrayItem item) {
		if(TrayAddon.trayManager == null) return;

		List<TrayMenuItem> items = TrayAddon.trayManager.menuItems(item);
		if(items.isEmpty()) {
			wlc.bridge.openTrayItemContextMenu(item.service, item.path);
			return;
		}
		trayMenuPopup = new TrayMenuPopup(item, items);
	}
	
	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if(resizeMode) {
			exitResizeMode();
			return true;
		}
		
		if(super.mouseReleased(event)) return true;
		
		if(implicitGrab != null && implicitGrab.pressedMouseButtons.contains(event.button())) {
			implicitGrab.pressedMouseButtons.remove(event.button());
			wlc.bridge.sendButton(0x110 + event.button(), 0);
			
			if(implicitGrab.pressedMouseButtons.isEmpty()) implicitGrab = null;
			
			return true;
		}
		
		return false;
	}
	
	@Override
	public boolean keyPressed(KeyEvent event) {
		if(event.key() == GLFW.GLFW_KEY_ESCAPE) {
			this.onClose();
			return true;
		}
		
		if(resizeMode) return true;
		
		// Forward key press to currently focused widget
		if(getFocused() != null && getFocused().keyPressed(event)) return true;
		
		// Forward key press to current window
		if(focused != null) {
			int scancode = WaylandCraft.correctScancode(event.scancode());
			wlc.bridge.pressKey(scancode);
			return true;
		}
		
		return false;
	}
	
	@Override
	public boolean keyReleased(KeyEvent event) {
		if(resizeMode) return true;
		
		if(super.keyReleased(event)) return true;
		
		if(focused != null) {
			int scancode = WaylandCraft.correctScancode(event.scancode());
			wlc.bridge.releaseKey(scancode);
			return true;
		}
		
		return false;
	}
	
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if(resizeMode) return true;
		
		if(super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
		
		mouseX *= guiScale;
		mouseY *= guiScale;
		
		HoveredSurface hovered = surfaceUnderPointer(mouseX, mouseY);
		
		if(hovered != null) {
			wlc.bridge.sendScroll(0, -scrollY * 10);
			wlc.bridge.sendScroll(1, -scrollX * 10);
			return true;
		}
		
		return false;
	}
	
	@Override
	public void removed() {
		wlc.suppressWindowAutoFocus = false;
		if(resizeMode) exitResizeMode();
		if(implicitGrab != null) {
			implicitGrab.pressedMouseButtons.forEach((button) -> wlc.bridge.sendButton(0x110 + button, 0));
			implicitGrab = null;
		}
		wlc.bridge.deactivateKeyboard();

		if (sourceBlockEntity != null && WMAddon.workspaceManager != null) {
			if (WMAddon.workspaceManager.isShowingAll()) {
				sourceBlockEntity.setLinkedWorkspaceIndex(-2);
			} else {
				sourceBlockEntity.setLinkedWorkspaceIndex(WMAddon.workspaceManager.getActiveWorkspaceIndex());
			}
		}
	}
	
	private void prepareToplevel(WLCToplevel toplevel) {
		float x;
		float y;
		
		if(!toplevel.fullscreen) {
			x = leftMargin * guiScale + Math.max(0, areaWidth * guiScale / 2 - toplevel.geometry.width() / 2);
			y = topMargin * guiScale + Math.max(0, areaHeight * guiScale / 2 - toplevel.geometry.height() / 2);
		}
		else {
			x = 0;
			y = 0;
		}
		
		x -= toplevel.geometry.x();
		y -= toplevel.geometry.y();
		
		windows.add(new WindowElement(toplevel, x, y));
		
		WindowTree tree = WindowTree.constructTree(wlc.bridge, toplevel);
		preparePopupTree(tree, x, y);
	}
	
	private void preparePopupTree(WindowTree tree, float x, float y) {
		if(tree.window instanceof WLCPopup) {
			WLCPopup popup = (WLCPopup) tree.window;
			
			x += popup.getParent().geometry.x();
			y += popup.getParent().geometry.y();
			
			x += popup.offsetX;
			y += popup.offsetY;
			
			x -= popup.geometry.x();
			y -= popup.geometry.y();
			
			windows.add(new WindowElement(popup, x, y));
		}
		
		for(WindowTree child : tree.children) {
			preparePopupTree(child, x, y);
		}
	}
	
	public static class WindowElement {
		
		public WLCAbstractWindow window;
		public float x;
		public float y;
		
		public WindowElement(WLCAbstractWindow window, float x, float y) {
			this.window = window;
			this.x = x;
			this.y = y;
		}
		
	}
	
	public static class WindowTree {
		
		public WLCAbstractWindow window;
		public ArrayList<WindowTree> children;
		
		private WindowTree(WLCAbstractWindow window) {
			this.window = window;
			this.children = new ArrayList<WindowTree>();
		}
		
		public static WindowTree constructTree(WaylandCraftBridge bridge, WLCToplevel toplevel) {
			WindowTree tree = new WindowTree(toplevel);
			
			for(WLCPopup popup : bridge.getMappedPopups()) {
				WLCAbstractWindow root;
				for(root = popup; !(root instanceof WLCToplevel); root = ((WLCPopup) root).getParent()) {}
				if(root != toplevel) continue;
				addRecursive(tree, popup);
			}
			
			return tree;
		}
		
		private static WindowTree addRecursive(WindowTree tree, WLCPopup popup) {
			WLCAbstractWindow parentWindow = popup.getParent();
			WindowTree parent;
			if(parentWindow instanceof WLCPopup) {
				parent = addRecursive(tree, (WLCPopup) parentWindow);
			}
			else {
				parent = tree;
			}
			
			for(WindowTree child : parent.children) {
				if(child.window == popup) return child;
			}
			
			WindowTree child = new WindowTree(popup);
			parent.children.add(child);
			return child;
		}
		
	}
	
	private static record HoveredSurface(WLCSurface surface, float rx, float ry) {}
	
	private static class ImplicitGrab {
		
		public final WLCSurface surface;
		public HashSet<Integer> pressedMouseButtons = new HashSet<Integer>();
		
		public ImplicitGrab(WLCSurface surface) {
			this.surface = surface;
		}
		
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
			int maxTextWidth = 60;
			for(TrayMenuItem item : items) {
				if(item.separator) continue;
				maxTextWidth = Math.max(maxTextWidth, item.depth * 12 + font.width(menuLabel(item)) + (item.hasChildren ? 10 : 0));
			}
			
			this.rowHeight = font.lineHeight + 6;
			this.width = Math.min(220, maxTextWidth + 24);
			this.x = Math.max(2, WindowManagerScreen.this.width - width - 2);
			this.y = TRAY_Y + TRAY_ICON_SIZE + 4;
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
					if(TrayAddon.trayManager != null) items = TrayAddon.trayManager.menuItems(trayItem);
				}
			}
			else if(item.enabled && !item.separator) {
				wlc.bridge.clickTrayMenuItem(trayItem.service, trayItem.path, item.id);
				trayMenuPopup = null;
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

	private class WorkspaceEditPopup {
		private final dev.evvie.waylandcraft.wm.IWorkspace workspace;
		private final int x;
		private final int y;
		private final int width = 100;
		private final int height = 50;

		public WorkspaceEditPopup(dev.evvie.waylandcraft.wm.IWorkspace workspace, int x, int y) {
			this.workspace = workspace;
			this.x = Math.min(x, WindowManagerScreen.this.width - width - 5);
			this.y = Math.min(y, WindowManagerScreen.this.height - height - 5);

			editLabel.setX(this.x + 10);
			editLabel.setY(this.y + 15);
			editLabel.setValue(workspace.getLabel());
			editLabel.visible = true;
			editLabel.setFocused(true);
			WindowManagerScreen.this.setFocused(editLabel);

			persistentToggle.setX(this.x + 10);
			persistentToggle.setY(this.y + 32);
			persistentToggle.setMessage(Component.literal("Persistent: " + (workspace.isPersistent() ? "Yes" : "No")));
			persistentToggle.visible = true;
		}

		public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY) {
			context.fill(x, y, x + width, y + height, ARGB.color(240, 20, 20, 20));
			context.outline(x, y, width, height, Color.white.getRGB());
			
			Font font = Minecraft.getInstance().font;
			context.text(font, "Edit Workspace", x + 5, y + 4, Color.lightGray.getRGB(), false);
		}

		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
				return true; // Clicked inside
			}
			
			// Clicked outside, save and close
			save();
			return false;
		}

		public void togglePersistent() {
			workspace.setPersistent(!workspace.isPersistent());
		}

		public void save() {
			if (WMAddon.workspaceManager != null) {
				WMAddon.workspaceManager.updateWorkspace(workspace.getIndex(), editLabel.getValue(), workspace.isPersistent());
			}
			editLabel.visible = false;
			persistentToggle.visible = false;
			WindowManagerScreen.this.setFocused(null);
		}
	}
}
