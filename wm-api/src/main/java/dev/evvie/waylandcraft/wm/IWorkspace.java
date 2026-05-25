package dev.evvie.waylandcraft.wm;

public interface IWorkspace {
    int getIndex();
    
    String getLabel();
    void setLabel(String label);
    
    boolean isPersistent();
    void setPersistent(boolean persistent);
}
