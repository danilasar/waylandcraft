package dev.evvie.waylandcraft.desktop;

public class RawTrayMenuItem {
	public final int id;
	public final String label;
	public final boolean enabled;
	public final boolean visible;
	public final boolean separator;
	public final int toggleState;
	public final int depth;
	public final boolean hasChildren;
	
	public RawTrayMenuItem(int id, String label, boolean enabled, boolean visible, boolean separator, int toggleState, int depth, boolean hasChildren) {
		this.id = id;
		this.label = label;
		this.enabled = enabled;
		this.visible = visible;
		this.separator = separator;
		this.toggleState = toggleState;
		this.depth = depth;
		this.hasChildren = hasChildren;
	}
}
