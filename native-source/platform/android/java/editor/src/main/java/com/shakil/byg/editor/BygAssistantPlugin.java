/* Original BYG editor-only AI launcher. MIT. Supported Godot Android API. */
package com.shakil.byg.editor;
import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import java.io.File;

public final class BygAssistantPlugin extends GodotPlugin {
    private Activity host;
    private View overlay;
    public BygAssistantPlugin(Godot godot){super(godot);}
    @Override public String getPluginName(){return "BygAssistant";}
    @Override public boolean shouldBeOnTop(){return true;}
    private int dp(Activity a,int value){return Math.round(value*a.getResources().getDisplayMetrics().density);}
    @Override public View onMainCreate(Activity activity){
        if(activity==null||!EditorLoadingState.EDITOR_ACTIVITY.equals(activity.getClass().getName()))return null;
        host=activity;FrameLayout root=new FrameLayout(activity);root.setLayoutParams(new FrameLayout.LayoutParams(-1,-1));root.setClickable(false);root.setElevation(dp(activity,4));
        Button button=new Button(activity);button.setText("AI");button.setAllCaps(false);button.setTextSize(13);button.setTextColor(Color.rgb(244,244,242));button.setContentDescription("Open BYG custom agents");
        GradientDrawable bg=new GradientDrawable();bg.setColor(Color.rgb(16,16,16));bg.setCornerRadius(dp(activity,10));bg.setStroke(dp(activity,1),Color.rgb(85,85,85));button.setBackground(bg);button.setPadding(0,0,0,0);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(activity,48),dp(activity,42),Gravity.BOTTOM|Gravity.END);p.rightMargin=dp(activity,12);p.bottomMargin=dp(activity,64);root.addView(button,p);
        button.setOnClickListener(v->{Intent i=new Intent(activity,BygChatActivity.class);String project=project(activity);if(project!=null)i.putExtra(BygAssistantActivity.PROJECT_EXTRA,project);activity.startActivity(i);});overlay=root;return root;
    }
    private static String project(Activity a){
        // Never guess from stale last-project preferences. The actual editor
        // intent determines context; unknown external launches ask the user.
        Intent i=a.getIntent();if(i==null)return null;
        Uri uri=i.getData();if(uri!=null&&"file".equals(uri.getScheme()))try{File config=new File(uri.getPath()).getCanonicalFile();if(config.getName().equals("project.godot")&&config.isFile())return config.getParent();}catch(Exception ignored){}
        String[] args=i.getStringArrayExtra("command_line_params");if(args!=null)for(int n=0;n+1<args.length;n++)if("--path".equals(args[n]))try{File root=new File(args[n+1]).getCanonicalFile();if(new File(root,"project.godot").isFile())return root.getPath();}catch(Exception ignored){}
        return null;
    }
    @Override public void onMainDestroy(){Activity a=host;View v=overlay;host=null;overlay=null;if(a!=null&&v!=null)a.runOnUiThread(()->{if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);});}
}
