package dev.evvie.waylandcraft.desktop;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.jetbrains.annotations.Nullable;

import dev.evvie.waylandcraft.WaylandCraft;

public class XDGDesktopManager {
	
	private final WaylandCraft wlc;
	private volatile CompletableFuture<List<DesktopEntry>> systemEntryFetch;
	
	public XDGDesktopManager(WaylandCraft wlc) {
		this.wlc = wlc;
		refresh();
	}
	
	public void refresh() {
		systemEntryFetch = CompletableFuture.supplyAsync(this::loadSystemEntries);
	}

	private List<DesktopEntry> loadSystemEntries() {
		/* Calling this in a separate thread is probably a huge crime but I'm desperate */
		
		Instant start = Instant.now();
		
		RawDesktopEntry[] rawEntries = wlc.bridge.loadSystemDesktopEntries();
		ArrayList<DesktopEntry> systemEntries = new ArrayList<DesktopEntry>();
		for(RawDesktopEntry raw : rawEntries) {
			systemEntries.add(new DesktopEntry(raw.appId, raw.name, raw.genericName, raw.exec, raw.execTerminal, raw.comment, raw.keywords, raw.categories, raw.visible, raw.iconPath));
		}
		
		WaylandCraft.LOGGER.info("Completed desktop entry loading in " + Duration.between(start, Instant.now()).toMillis() / 1000.0f + "s");
		
		CompletableFuture.runAsync(() -> preloadIcons(systemEntries));
		return List.copyOf(systemEntries);
	}
	
	private void preloadIcons(List<DesktopEntry> systemEntries) {
		Instant start = Instant.now();
		
		for(DesktopEntry entry : systemEntries) {
			entry.preloadIcon();
		}
		
		WaylandCraft.LOGGER.info("Completed icon preloading in " + Duration.between(start, Instant.now()).toMillis() / 1000.0f + "s");
	}
	
	private List<DesktopEntry> loadedEntries() {
		if(!systemEntryFetch.isDone()) {
			return List.of();
		}
		try {
			return systemEntryFetch.join();
		} catch(CompletionException e) {
			WaylandCraft.LOGGER.error("Failed to load desktop entries", e);
			return List.of();
		}
	}
	
	public List<DesktopEntry> entries() {
		ArrayList<DesktopEntry> entries = new ArrayList<DesktopEntry>();
		entries.addAll(loadedEntries());
		return entries;
	}
	
	public @Nullable DesktopEntry forAppId(String appId) {
		if(appId == null) return null;
		
		for(DesktopEntry entry : loadedEntries()) {
			if(entry.appId.equals(appId)) return entry;
			if(entry.appId.equalsIgnoreCase(appId)) return entry;
			if(entry.appId.endsWith(".desktop") && entry.appId.substring(0, entry.appId.length() - ".desktop".length()).equalsIgnoreCase(appId)) return entry;
		}
		return null;
	}
	
}
