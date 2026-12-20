/* Original BYG monochrome Android loading screen. MIT. Editor-only UI. */
package com.shakil.byg.editor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public final class BygLoadingView extends FrameLayout {
    private static final int WHITE = Color.rgb(244,244,242);
    private static final int MUTED = Color.rgb(137,137,137);
    private TextView status;
    private String stage = BygBrand.LOADING_TEXT;
    private boolean compact;
    private boolean dismissing;

    public BygLoadingView(Context context) {
        super(context);
        setLayoutParams(new FrameLayout.LayoutParams(-1,-1));
        setBackgroundColor(Color.rgb(5,5,5));
        setClickable(true);
        setElevation(dp(8));
        setContentDescription("BYG editor loading. SHAKIL, owner and developer.");
        compact = isCompact();
        buildContent();
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private boolean isCompact() { return getResources().getConfiguration().screenHeightDp < 440; }
    private TextView label(String value,int sp,int color) {
        TextView t = new TextView(getContext());
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }
    private void gap(LinearLayout parent,int height) { parent.addView(new View(getContext()),new LinearLayout.LayoutParams(1,dp(height))); }
    private void buildContent() {
        removeAllViews();
        setPadding(dp(20),dp(12),dp(20),dp(12));
        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams center = new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);
        addView(content,center);

        content.addView(new Logo(getContext()),new LinearLayout.LayoutParams(dp(compact?164:280),dp(compact?96:164)));
        gap(content,compact?9:16);
        TextView sub = label("NATIVE 2D / 3D ENGINE",8,MUTED);
        sub.setLetterSpacing(.19f);
        content.addView(sub);
        gap(content,compact?17:25);

        ProgressBar progress = new ProgressBar(getContext(),null,android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(ColorStateList.valueOf(WHITE));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(39,39,39)));
        content.addView(progress,new LinearLayout.LayoutParams(dp(154),dp(3)));
        gap(content,7);
        status = label(stage,12,Color.rgb(172,172,172));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);
        gap(content,compact?12:23);

        View divider = new View(getContext());
        divider.setBackgroundColor(Color.rgb(43,43,43));
        content.addView(divider,new LinearLayout.LayoutParams(dp(28),dp(1)));
        gap(content,compact?8:12);
        content.addView(label(BygBrand.OWNER_ROLE,11,MUTED));
        content.addView(label(BygBrand.OWNER_NAME,compact?23:28,WHITE));
    }
    @Override protected void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        boolean value = isCompact();
        if (value != compact && !dismissing) { compact = value; buildContent(); }
    }
    public void showSetupStage() {
        stage = BygBrand.SETUP_TEXT;
        if (status != null) status.setText(stage);
    }
    public void revealEditor(Runnable completion) {
        if (dismissing) return;
        dismissing = true;
        setClickable(false);
        animate().alpha(0f).setDuration(150).withEndAction(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup)getParent()).removeView(this);
            completion.run();
        }).start();
    }
    private static final class Logo extends View {
        Logo(Context context) { super(context); setContentDescription("BYG complete Slipstream logo, Build Your Game"); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            BygLogo.draw(canvas,getWidth(),getHeight());
        }
    }
}
