package com.shakil.byg.editor;
import android.app.*;
import android.os.Looper;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
/** Actual native asset entry/password dialog. No private token or live download. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class AssetsUiTest {
    ActivityController<BygAssetsActivity> controller;BygAssetsActivity activity;
    @Before public void create(){controller=Robolectric.buildActivity(BygAssetsActivity.class);activity=controller.get();activity.setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();}
    @After public void close(){controller.pause().stop().destroy();}
    View decor(){return activity.getWindow().getDecorView();}
    View text(View root,String value){if(root instanceof TextView&&((TextView)root).getText().toString().equals(value))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=text(((ViewGroup)root).getChildAt(i),value);if(found!=null)return found;}return null;}
    EditText entry(View root){if(root instanceof EditText)return(EditText)root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){EditText found=entry(((ViewGroup)root).getChildAt(i));if(found!=null)return found;}return null;}
    @Test public void assetsStartEmptyWithExplicitSearchAndAIAndNoPreloadedModel(){assertNotNull(text(decor(),"Search"));assertNotNull(text(decor(),"AI Find"));assertNotNull(text(decor(),"Choose project"));assertNotNull(text(decor(),"Models provided by Sketchfab · Powered by Poly Haven · approved custom APIs"));assertNull(text(decor(),"Download"));assertEquals("",entry(decor()).getText().toString());assertTrue((activity.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);}
    @Test public void tokenEntryIsAnEmptyMaskedSecureFieldNotABundledCredential(){text(decor(),"Token settings").performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();EditText key=entry(dialog.getWindow().getDecorView());assertNotNull(key);assertEquals("",key.getText().toString());assertTrue((key.getInputType()&InputType.TYPE_TEXT_VARIATION_PASSWORD)!=0);assertFalse(key.isSaveEnabled());assertTrue((dialog.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);assertFalse(SketchfabSettings.saved(activity));dialog.getButton(-2).performClick();}
    @Test public void actualResultHasNativePreviewAndProviderAttribution()throws Exception{AssetRecord model=AssetRecord.external("polyhaven","Poly Haven","fixture-triangle","Triangle","Fixture author","CC0-1.0","https://polyhaven.com/a/fixture-triangle","",1,true);java.lang.reflect.Method show=BygAssetsActivity.class.getDeclaredMethod("show",AssetService.Search.class);show.setAccessible(true);show.invoke(activity,new AssetService.Search(java.util.Arrays.asList(model),"Poly Haven: 1 permitted result. "));assertNotNull(text(decor(),"Preview 3D"));assertNotNull(text(decor(),"Download"));assertNotNull(text(decor(),"View source"));assertNotNull(decor().findViewWithTag("asset_preview_3d"));}
    @Test public void customApiTokenIsMaskedAndRequiresExplicitHostConsent(){decor().findViewWithTag("asset_custom_apis").performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();picker.getListView().performItemClick(null,0,0);Shadows.shadowOf(Looper.getMainLooper()).idle();AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();EditText key=dialog.getWindow().getDecorView().findViewWithTag("asset_custom_key");assertNotNull(key);assertEquals("",key.getText().toString());assertFalse(key.isSaveEnabled());assertTrue((key.getInputType()&InputType.TYPE_TEXT_VARIATION_PASSWORD)!=0);assertFalse(dialog.getButton(-1).isEnabled());CheckBox approval=dialog.getWindow().getDecorView().findViewWithTag("asset_custom_consent");approval.setChecked(true);assertTrue(dialog.getButton(-1).isEnabled());((EditText)dialog.getWindow().getDecorView().findViewWithTag("asset_custom_base")).setText("https://different.example/v1");assertFalse(approval.isChecked());assertFalse(dialog.getButton(-1).isEnabled());dialog.getButton(-2).performClick();}
    CheckBox consent(View root){if(root instanceof CheckBox)return(CheckBox)root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){CheckBox found=consent(((ViewGroup)root).getChildAt(i));if(found!=null)return found;}return null;}
    @Test public void importReviewRequiresConsentAndCancelDeletesOnlyStaging()throws Exception{
        java.io.File staged=new java.io.File(activity.getCacheDir(),"review-stage");staged.mkdirs();java.nio.file.Files.write(new java.io.File(staged,"scene.gltf").toPath(),new byte[]{1});java.io.File target=new java.io.File(activity.getCacheDir(),"project-destination");target.mkdirs();java.io.File existing=new java.io.File(target,"unchanged.txt");java.nio.file.Files.write(existing.toPath(),new byte[]{9});
        org.json.JSONObject model=new org.json.JSONObject().put("uid","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").put("name","Review fixture").put("isDownloadable",true).put("license",new org.json.JSONObject().put("uid",AssetRecord.BY)).put("user",new org.json.JSONObject().put("username","fixture_creator"));java.util.Map<String,String> hashes=new java.util.LinkedHashMap<>();hashes.put("scene.gltf","review-only-placeholder");AssetImporter.Prepared prepared=new AssetImporter.Prepared(staged,AssetRecord.parse(model),hashes,"scene.gltf",1);
        java.lang.reflect.Method review=BygAssetsActivity.class.getDeclaredMethod("review",AssetImporter.Prepared.class,java.io.File.class);review.setAccessible(true);review.invoke(activity,prepared,target);Shadows.shadowOf(Looper.getMainLooper()).idle();AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();assertFalse(dialog.getButton(-1).isEnabled());CheckBox checkbox=consent(dialog.getWindow().getDecorView());assertNotNull(checkbox);checkbox.setChecked(true);assertTrue(dialog.getButton(-1).isEnabled());checkbox.setChecked(false);assertFalse(dialog.getButton(-1).isEnabled());dialog.getButton(-2).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();assertFalse(staged.exists());assertArrayEquals(new byte[]{9},java.nio.file.Files.readAllBytes(existing.toPath()));
    }

}
