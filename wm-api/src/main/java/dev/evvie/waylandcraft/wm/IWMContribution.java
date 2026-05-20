package dev.evvie.waylandcraft.wm;

public interface IWMContribution {
	default void onToplevelMapped(String appId) {}
	default void onToplevelUnmapped(String appId) {}
}
