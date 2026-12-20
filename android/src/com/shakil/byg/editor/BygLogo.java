/* Full original Slipstream logo. Source SVG is unchanged; this is its lossless display raster. MIT. */
package com.shakil.byg.editor;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Base64;

public final class BygLogo {
    public static final String MASTER_SHA256=BygLogoData.MASTER_SHA256;
    public static final float ASPECT=960f/560f;
    private static Bitmap image;
    private static final Paint FILTER=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private BygLogo(){}
    static String svg(){return new String(Base64.decode(BygLogoData.SVG_BASE64,Base64.DEFAULT),java.nio.charset.StandardCharsets.UTF_8);}
    static synchronized Bitmap bitmap(){
        if(image==null){
            byte[] bytes=Base64.decode(BygLogoData.PNG_BASE64,Base64.DEFAULT);
            BitmapFactory.Options options=new BitmapFactory.Options();options.inScaled=false;
            image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
            if(image==null||image.getWidth()!=960||image.getHeight()!=560)throw new IllegalStateException("Complete BYG logo resource is invalid.");
        }
        return image;
    }
    public static void draw(Canvas canvas,float width,float height){
        if(width<=0||height<=0)return;
        Bitmap b=bitmap();float scale=Math.min(width/b.getWidth(),height/b.getHeight());
        float w=b.getWidth()*scale,h=b.getHeight()*scale;
        RectF target=new RectF((width-w)/2f,(height-h)/2f,(width+w)/2f,(height+h)/2f);
        // No crop, mask, tint, colour filter or independently re-created text.
        canvas.drawBitmap(b,null,target,FILTER);
    }
}
