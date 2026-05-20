package dev.evvie.waylandcraft.desktop;

import net.minecraft.resources.Identifier;

public class TrayItem {
	public final String service;
	public final String path;
	public final String title;
	public final String status;
	public final String iconName;
	public final String iconPath;
	private DesktopIcon icon;
	
	public TrayItem(RawTrayItem raw) {
		this.service = raw.service;
		this.path = raw.path;
		this.title = raw.title;
		this.status = raw.status;
		this.iconName = raw.iconName;
		this.iconPath = raw.iconPath;
		
		if(iconPath != null) {
			this.icon = new DesktopIcon(service + path, iconPath);
		}
	}
	
	public String id() {
		return service + path;
	}
	
	public Identifier getIcon() {
		if(icon == null) return null;
		return icon.getTextureLocation();
	}
}
