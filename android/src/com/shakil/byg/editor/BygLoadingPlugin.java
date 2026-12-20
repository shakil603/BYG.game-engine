/* Original BYG editor-only native loading overlay. MIT.
 * Uses the supported Godot Android plugin API; no engine hooks/code patches.
 */
package com.shakil.byg.editor;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import javax.microedition.khronos.opengles.GL10;

public final class BygLoadingPlugin extends GodotPlugin {
    private final EditorLoadingState state = new EditorLoadingState();
    private volatile Activity host;
    private volatile BygLoadingView loading;

    public BygLoadingPlugin(Godot godot) { super(godot); }
    @Override public String getPluginName() { return "BygLoading"; }
    @Override public boolean shouldBeOnTop() { return true; }

    @Override public View onMainCreate(Activity activity) {
        if (activity == null || !state.bindHost(activity.getClass().getName())) return null;
        host = activity;
        BygLoadingView view = new BygLoadingView(activity);
        loading = view;
        // The native renderer continues underneath the overlay. No synthetic
        // percent or minimum delay: only actual startup + drawn-frame callbacks
        // can complete this loading screen.
        return view;
    }
    @Override public void onGodotSetupCompleted() {
        Activity activity = host;
        if (activity == null) return;
        activity.runOnUiThread(() -> {
            BygLoadingView view = loading;
            if (view != null && state.shouldShow()) view.showSetupStage();
        });
    }
    @Override public void onGodotMainLoopStarted() { state.mainLoopStarted(); }
    @Override public void onGLDrawFrame(GL10 gl) { frameRendered(); }
    @Override public void onVkDrawFrame() { frameRendered(); }

    private void frameRendered() {
        if (loading == null || !state.renderedFrame()) return;
        Activity activity = host;
        if (activity == null) return;
        activity.runOnUiThread(() -> {
            BygLoadingView view = loading;
            if (view == null) return;
            view.revealEditor(() -> { if (loading == view) loading = null; });
        });
    }
    @Override public void onMainDestroy() {
        state.destroy();
        Activity activity = host;
        BygLoadingView view = loading;
        host = null;
        loading = null;
        if (activity != null && view != null) activity.runOnUiThread(() -> {
            view.animate().cancel();
            if (view.getParent() instanceof ViewGroup) ((ViewGroup)view.getParent()).removeView(view);
        });
    }
}
