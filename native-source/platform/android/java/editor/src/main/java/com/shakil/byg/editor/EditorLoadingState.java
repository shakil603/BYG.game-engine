/* Original BYG loading lifecycle policy. MIT. No fake percentages or timed wait. */
package com.shakil.byg.editor;

public final class EditorLoadingState {
    public static final String EDITOR_ACTIVITY = "org.godotengine.editor.GodotEditor";
    private boolean editor;
    private boolean started;
    private boolean completed;
    private boolean destroyed;
    private int frames;

    public synchronized boolean bindHost(String activityClassName) {
        editor = EDITOR_ACTIVITY.equals(activityClassName);
        return editor && !completed && !destroyed;
    }
    public synchronized void mainLoopStarted() { if (!destroyed) started = true; }
    public synchronized boolean renderedFrame() {
        if (!editor || !started || completed || destroyed) return false;
        if (++frames < 2) return false;
        completed = true;
        return true;
    }
    public synchronized boolean shouldShow() { return editor && !completed && !destroyed; }
    public synchronized void destroy() { destroyed = true; }
}
