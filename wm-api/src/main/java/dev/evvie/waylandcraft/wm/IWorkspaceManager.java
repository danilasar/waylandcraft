package dev.evvie.waylandcraft.wm;

import java.util.List;

public interface IWorkspaceManager {
    List<? extends IWorkspace> getWorkspaces();
    
    int getActiveWorkspaceIndex();
    void setActiveWorkspace(int index);
    
    boolean isShowingAll();
    void setShowingAll(boolean all);

    IWorkspace getWorkspaceFor(long windowHandle);
    void moveToWorkspace(long windowHandle, int workspaceIndex);
    
    void updateWorkspace(int index, String label, boolean persistent);
    
    void addListener(IWorkspaceListener listener);
    void removeListener(IWorkspaceListener listener);
}
