package dev.evvie.waylandcraft.wm;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;

public class WorkspaceManager implements IWorkspaceManager {
    private final List<Workspace> workspaces = new ArrayList<>();
    private final Map<String, Integer> windowWorkspaces = new HashMap<>();
    private final List<IWorkspaceListener> listeners = new ArrayList<>();
    private int activeWorkspaceIndex = 0;
    private boolean showingAll = false;
    private final File saveFile;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public WorkspaceManager(int count) {
        this.saveFile = new File(Minecraft.getInstance().gameDirectory, "waylandcraft/workspaces.json");
        for (int i = 0; i < count; i++) {
            workspaces.add(new Workspace(i, String.valueOf(i + 1)));
        }
        load();
    }

    public void save() {
        try {
            if (!saveFile.getParentFile().exists()) saveFile.getParentFile().mkdirs();
            JsonArray array = new JsonArray();
            for (Workspace ws : workspaces) {
                if (ws.isPersistent()) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("index", ws.getIndex());
                    obj.addProperty("label", ws.getLabel());
                    obj.addProperty("persistent", true);
                    array.add(obj);
                }
            }
            try (FileWriter writer = new FileWriter(saveFile)) {
                GSON.toJson(array, writer);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void load() {
        if (!saveFile.exists()) return;
        try (FileReader reader = new FileReader(saveFile)) {
            JsonArray array = GSON.fromJson(reader, JsonArray.class);
            if (array == null) return;
            for (JsonElement el : array) {
                JsonObject obj = el.getAsJsonObject();
                int index = obj.get("index").getAsInt();
                String label = obj.get("label").getAsString();
                boolean persistent = obj.get("persistent").getAsBoolean();

                if (index >= 0 && index < workspaces.size()) {
                    Workspace ws = workspaces.get(index);
                    ws.setLabel(label);
                    ws.setPersistent(persistent);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<Workspace> getWorkspaces() {
        return workspaces;
    }

    @Override
    public int getActiveWorkspaceIndex() {
        return activeWorkspaceIndex;
    }

    @Override
    public void setActiveWorkspace(int index) {
        if (index < 0 || index >= workspaces.size() || index == activeWorkspaceIndex) return;
        int old = activeWorkspaceIndex;
        activeWorkspaceIndex = index;
        showingAll = false;
        for (IWorkspaceListener listener : listeners) {
            listener.onWorkspaceChanged(old, activeWorkspaceIndex);
        }
    }

    @Override
    public boolean isShowingAll() {
        return showingAll;
    }

    @Override
    public void setShowingAll(boolean all) {
        if (this.showingAll == all) return;
        this.showingAll = all;
        for (IWorkspaceListener listener : listeners) {
            listener.onShowingAllChanged(all);
        }
    }

    @Override
    public IWorkspace getWorkspaceFor(long windowHandle) {
        String id = String.valueOf(windowHandle);
        int index = windowWorkspaces.getOrDefault(id, activeWorkspaceIndex);
        // Ensure index is valid (could happen if count decreased, though not implemented yet)
        if (index >= workspaces.size()) index = 0;
        return workspaces.get(index);
    }

    @Override
    public void moveToWorkspace(long windowHandle, int workspaceIndex) {
        if (workspaceIndex < 0 || workspaceIndex >= workspaces.size()) return;
        String id = String.valueOf(windowHandle);
        int old = windowWorkspaces.getOrDefault(id, activeWorkspaceIndex);
        if (old == workspaceIndex) return;

        windowWorkspaces.put(id, workspaceIndex);
        for (IWorkspaceListener listener : listeners) {
            listener.onWindowMoved(windowHandle, old, workspaceIndex);
        }
    }

    @Override
    public void updateWorkspace(int index, String label, boolean persistent) {
        if (index < 0 || index >= workspaces.size()) return;
        Workspace ws = workspaces.get(index);
        ws.setLabel(label);
        ws.setPersistent(persistent);
        save();
    }

    @Override
    public void addListener(IWorkspaceListener listener) {
        listeners.add(listener);
    }

    @Override
    public void removeListener(IWorkspaceListener listener) {
        listeners.remove(listener);
    }
}
