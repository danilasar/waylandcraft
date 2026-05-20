package dev.evvie.waylandcraft.desktop;

public class TrayMenuItem {
	public final int id;
	public final String label;
	public final boolean enabled;
	public final boolean visible;
	public final boolean separator;
	public final int toggleState;
	public final int depth;
	public final boolean hasChildren;
	
	public TrayMenuItem(RawTrayMenuItem raw) {
		this.id = raw.id;
		this.label = raw.label;
		this.enabled = raw.enabled;
		this.visible = raw.visible;
		this.separator = raw.separator;
		this.toggleState = raw.toggleState;
		this.depth = raw.depth;
		this.hasChildren = raw.hasChildren;
	}
}
