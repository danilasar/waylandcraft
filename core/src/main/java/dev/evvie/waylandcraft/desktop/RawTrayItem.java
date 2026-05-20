package dev.evvie.waylandcraft.desktop;

public class RawTrayItem {
	public final String service;
	public final String path;
	public final String title;
	public final String status;
	public final String iconName;
	public final String iconPath;
	
	public RawTrayItem(String service, String path, String title, String status, String iconName, String iconPath) {
		this.service = service;
		this.path = path;
		this.title = title;
		this.status = status;
		this.iconName = iconName;
		this.iconPath = iconPath;
	}
}
