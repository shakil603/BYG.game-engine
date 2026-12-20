package com.shakil.byg.editor;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;

/** Explicitly invoked APK-level suite. It parses the actual binary manifest.
 * Intent filters come from PackageParser, never a hand-made ResolveInfo fixture.
 * This is a host Android framework/resolver test, not a physical install. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class LauncherApkVerification {
    private static final String ID="com.shakil.byg.editor",HOME=ID+".BygHomeActivity";
    PackageParser.Package parse(String property)throws Exception{
        String path=System.getProperty(property);assertNotNull("Real APK path is required",path);
        File apk=new File(path);assertTrue("Real compiled APK must exist: "+path,apk.isFile());
        PackageParser.Package parsed=new PackageParser().parsePackage(apk,0);assertNotNull(parsed);assertEquals(ID,parsed.packageName);return parsed;
    }
    void registerParsed(PackageParser.Package parsed){
        PackageManager pm=RuntimeEnvironment.getApplication().getPackageManager();ShadowPackageManager shadow=Shadows.shadowOf(pm);
        PackageInfo info=new PackageInfo();info.packageName=parsed.packageName;info.applicationInfo=parsed.applicationInfo;
        shadow.installPackage(info);
        for(PackageParser.Activity activity:parsed.activities){
            shadow.addOrUpdateActivity(activity.info);
            for(PackageParser.ActivityIntentInfo filter:activity.intents)shadow.addIntentFilterForActivity(new ComponentName(ID,activity.info.name),filter);
        }
    }
    PackageManager pm(){return RuntimeEnvironment.getApplication().getPackageManager();}
    boolean text(View view,String value){if(view instanceof TextView&&((TextView)view).getText().toString().contains(value))return true;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)if(text(((ViewGroup)view).getChildAt(i),value))return true;return false;}
    @Test public void previousWorkingBygReleaseRetainsExactlyOneLauncherAndCanBeUpgraded()throws Exception{
        PackageParser.Package baseline=parse("byg.launcher.baselineApk");registerParsed(baseline);
        Intent launch=pm().getLaunchIntentForPackage(ID);assertNotNull("Prior working BYG baseline must already resolve correctly",launch);assertEquals(HOME,launch.getComponent().getClassName());
        Intent drawer=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ID);assertEquals(1,pm().queryIntentActivities(drawer,0).size());
        PackageParser.Package current=parse("byg.launcher.apk");assertTrue("Update must increase the real parsed version code",current.mVersionCode>baseline.mVersionCode);
    }
    @Test public void fixedCompiledApkResolvesInstalledPackageLaunchIntent()throws Exception{
        PackageParser.Package fixed=parse("byg.launcher.apk");assertTrue(fixed.applicationInfo.enabled);registerParsed(fixed);
        Intent launch=pm().getLaunchIntentForPackage(ID);assertNotNull("Installer OPEN requires a real launch intent",launch);assertEquals(HOME,launch.getComponent().getClassName());assertEquals(ID,launch.getComponent().getPackageName());
        Intent drawer=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ID);List<ResolveInfo> rows=pm().queryIntentActivities(drawer,0);assertEquals("Exactly one app-drawer row",1,rows.size());assertEquals(HOME,rows.get(0).activityInfo.name);assertTrue(rows.get(0).activityInfo.enabled);assertTrue(rows.get(0).activityInfo.exported);
    }
    @Test public void resolvedLaunchIntentStartsTheActualBygHomeWidgets()throws Exception{
        registerParsed(parse("byg.launcher.apk"));Intent launch=pm().getLaunchIntentForPackage(ID);assertNotNull(launch);
        ActivityController<BygHomeActivity> controller=Robolectric.buildActivity(BygHomeActivity.class,launch);BygHomeActivity activity=controller.get();activity.setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();
        try{View root=activity.getWindow().getDecorView();assertTrue(text(root,"YOUR WORKSPACE"));assertTrue(text(root,"Import project"));assertTrue(text(root,"Files / Archives"));assertTrue(text(root,BygBrand.VERSION));}finally{controller.pause().stop().destroy();}
    }
    @Test public void onlyHomeIsExportedAmongOwnedApkActivities()throws Exception{
        PackageParser.Package fixed=parse("byg.launcher.apk");int exported=0;
        for(PackageParser.Activity activity:fixed.activities)if(activity.info.name.startsWith(ID+".")){if(activity.info.exported){exported++;assertEquals(HOME,activity.info.name);}assertTrue(activity.info.enabled);}
        assertEquals(1,exported);
    }
}
