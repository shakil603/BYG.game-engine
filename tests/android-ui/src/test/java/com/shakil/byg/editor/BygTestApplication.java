package com.shakil.byg.editor;
import android.app.Application;
import org.robolectric.Shadows;
/** Test-only emulated storage permission; never packaged in the app. */
public final class BygTestApplication extends Application {
    @Override public void onCreate(){super.onCreate();Shadows.shadowOf(this).grantPermissions(android.Manifest.permission.READ_EXTERNAL_STORAGE,android.Manifest.permission.WRITE_EXTERNAL_STORAGE);}
}
