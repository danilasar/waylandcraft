package dev.evvie.waylandcraft.wm;

public interface IWorkspaceListener {
    default void onWorkspaceChanged(int oldWorkspace, int newWorkspace) {}
    default void onWindowMoved(long windowHandle, int oldWorkspace, int newWorkspace) {}
    default void onShowingAllChanged(boolean showingAll) {}
}
