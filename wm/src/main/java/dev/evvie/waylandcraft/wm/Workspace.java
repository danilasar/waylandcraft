package dev.evvie.waylandcraft.wm;

public class Workspace implements IWorkspace {
    private final int index;
    private String label;
    private boolean persistent;

    public Workspace(int index, String label) {
        this.index = index;
        this.label = label;
        this.persistent = false;
    }

    @Override
    public int getIndex() {
        return index;
    }

    @Override
    public String getLabel() {
        return label;
    }

    @Override
    public void setLabel(String label) {
        this.label = label;
    }

    @Override
    public boolean isPersistent() {
        return persistent;
    }

    @Override
    public void setPersistent(boolean persistent) {
        this.persistent = persistent;
    }
}
