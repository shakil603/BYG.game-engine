package com.shakil.byg.editor;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

/** Actual Android bitmap decoding/layout/Skia drawing. Not a phone screenshot. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,manifest=Config.NONE,application=BygTestApplication.class,qualifiers="w392dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class LogoUiTest {
    View logo(View root){
        if("BYG complete Slipstream logo, Build Your Game".contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=logo(((ViewGroup)root).getChildAt(i));if(found!=null)return found;}
        return null;
    }
    boolean exactText(View root,String text){
        if(root instanceof TextView&&text.contentEquals(((TextView)root).getText()))return true;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++)if(exactText(((ViewGroup)root).getChildAt(i),text))return true;
        return false;
    }
    void size(View view,int width,int height){view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height);}
    int darkPixels(Bitmap image,int y0,int y1){int n=0;for(int y=y0;y<Math.min(y1,image.getHeight());y++)for(int x=0;x<image.getWidth();x++){int p=image.getPixel(x,y);if(Color.alpha(p)>240&&Color.red(p)<230)n++;}return n;}

    @Test public void originalMasterAndEmbeddedDisplayAreTheSameApprovedFiles()throws Exception{
        byte[] svg=Files.readAllBytes(new File(System.getProperty("byg.test.master.svg")).toPath());
        StringBuilder hex=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(svg))hex.append(String.format("%02x",b&255));
        assertEquals("5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8",hex.toString());
        assertEquals(hex.toString(),BygLogo.MASTER_SHA256);
        assertArrayEquals(svg,BygLogo.svg().getBytes(StandardCharsets.UTF_8));
        assertArrayEquals(Files.readAllBytes(new File(System.getProperty("byg.test.master.png")).toPath()),android.util.Base64.decode(BygLogoData.PNG_BASE64,android.util.Base64.DEFAULT));
        Bitmap bitmap=BygLogo.bitmap();assertEquals(960,bitmap.getWidth());assertEquals(560,bitmap.getHeight());
    }
    @Test public void fittingWholeLogoIntoSquareRetainsTheOriginalBottomLettering(){
        Bitmap image=Bitmap.createBitmap(120,120,Bitmap.Config.ARGB_8888);BygLogo.draw(new Canvas(image),120,120);
        assertEquals(0,Color.alpha(image.getPixel(0,0)));assertEquals(Color.WHITE,image.getPixel(1,26));
        assertTrue("Full BUILD YOUR GAME lettering must survive below the underline, not be cropped to BYG",darkPixels(image,81,88)>8);
        assertTrue("Primary BYG lettering is also present",darkPixels(image,45,73)>60);
    }
    @Test public void homeUsesCompleteLogoInsteadOfOldSquareAndRetypedWord()throws Exception{
        ActivityController<BygHomeActivity> controller=Robolectric.buildActivity(BygHomeActivity.class);
        BygHomeActivity a=controller.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);
        controller.create().start().resume().visible();
        try{
            View root=a.getWindow().getDecorView();size(root,392,840);View mark=logo(root);assertNotNull(mark);assertTrue(mark.getWidth()>150);assertTrue(mark.getHeight()>90);assertFalse(exactText(root,"BYG"));
            Bitmap image=Bitmap.createBitmap(392,840,Bitmap.Config.ARGB_8888);root.draw(new Canvas(image));
            String target=System.getProperty("byg.test.logo.preview");if(target!=null){File out=new File(target);out.getParentFile().mkdirs();try(FileOutputStream f=new FileOutputStream(out)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,f));}}
        }finally{controller.pause().stop().destroy();}
    }
    @Test public void portraitAndCompactLoadingViewsUseTheSameFullLogoAndCredits(){
        for(String qualifiers:new String[]{"w392dp-h800dp","w640dp-h360dp"}){
            RuntimeEnvironment.setQualifiers(qualifiers);
            BygLoadingView view=new BygLoadingView(RuntimeEnvironment.getApplication());int w=qualifiers.contains("640")?640:392,h=qualifiers.contains("360")?360:800;
            size(view,w,h);View mark=logo(view);assertNotNull(mark);assertTrue(mark.getWidth()>100);assertTrue(mark.getHeight()>60);assertFalse(exactText(view,"BYG"));
            assertTrue(exactText(view,"SHAKIL"));assertTrue(exactText(view,"OWNER & DEVELOPER"));assertTrue(exactText(view,"LOADING EDITOR…"));
            Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);view.draw(new Canvas(bitmap));
            int[] position=new int[2];mark.getLocationOnScreen(position);assertTrue(position[1]>=0);assertTrue(position[1]+mark.getHeight()<=h);
        }
    }
}
