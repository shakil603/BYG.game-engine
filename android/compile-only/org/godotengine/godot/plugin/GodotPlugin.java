/* Compile-only ABI declarations for the upstream Godot MIT plugin API.
 * These declarations are NOT shipped. Runtime definitions come from Godot's
 * original DEX. tools/check_loading_abi.py validates every used descriptor.
 */
package org.godotengine.godot.plugin;
import android.app.Activity;
import android.view.View;
import org.godotengine.godot.Godot;
import javax.microedition.khronos.opengles.GL10;
public abstract class GodotPlugin {
    public GodotPlugin(Godot godot) { }
    public abstract String getPluginName();
    public View onMainCreate(Activity activity) { return null; }
    public boolean shouldBeOnTop() { return true; }
    public void onGodotSetupCompleted() { }
    public void onGodotMainLoopStarted() { }
    public void onGLDrawFrame(GL10 gl) { }
    public void onVkDrawFrame() { }
    public void onMainDestroy() { }
}
