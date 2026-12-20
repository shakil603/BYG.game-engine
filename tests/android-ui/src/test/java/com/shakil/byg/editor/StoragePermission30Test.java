package com.shakil.byg.editor;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.view.*;
import java.io.*;
import java.nio.file.Files;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowEnvironment;
import static org.junit.Assert.*;
/** API 30 is in its own bounded VM, not retained alongside every other UI SDK. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=30,manifest=Config.NONE,application=BygTestApplication.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class StoragePermission30Test {
 Application app;File base;ActivityController<BygHomeActivity> controller;
 @Before public void setup()throws Exception{app=RuntimeEnvironment.getApplication();base=Files.createTempDirectory("byg-storage-api30-test-").toFile();ShadowEnvironment.setExternalStorageDirectory(base.toPath());ShadowEnvironment.setExternalStoragePublicDirectory(base.toPath());ShadowEnvironment.addExternalDir(base.getAbsolutePath());app.getSharedPreferences("byg_workspace_v1",0).edit().clear().commit();}
 @After public void finish(){if(controller!=null)controller.pause().stop().destroy();remove(base);}
 void remove(File f){File[] list=f.listFiles();if(list!=null)for(File child:list)remove(child);f.delete();}
 void home(){controller=Robolectric.buildActivity(BygHomeActivity.class);controller.get().setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();}
 void allFilesMode(int mode){AppOpsManager ops=(AppOpsManager)app.getSystemService(Context.APP_OPS_SERVICE);Shadows.shadowOf(ops).setMode(AppOpsManager.OPSTR_MANAGE_EXTERNAL_STORAGE,android.os.Process.myUid(),app.getPackageName(),mode);}
 @Test public void oldWritePermissionDoesNotBypassAndroidElevenAllFilesDenial(){allFilesMode(AppOpsManager.MODE_ERRORED);assertFalse(WorkspacePaths.hasFileAccess(app));home();assertFalse(WorkspacePaths.brandRoot().exists());}
 @Test public void settingsReturnCreatesRootFoldersOnlyAfterActualAllFilesGrant(){allFilesMode(AppOpsManager.MODE_ERRORED);home();assertFalse(WorkspacePaths.brandRoot().exists());controller.pause();allFilesMode(AppOpsManager.MODE_ALLOWED);assertTrue(WorkspacePaths.hasFileAccess(app));controller.resume();for(String name:new String[]{"Projects","Imports","Exports"})assertTrue(new File(WorkspacePaths.brandRoot(),name).isDirectory());}
}
