package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** Controls that use one drawing layer instead of a themed compound button plus a custom background. */
final class RhythmControls {
    private RhythmControls() {}
    private static final int BLUE=0xffb6d9fa;
    private static final int INK=0xff152f48;
    private static final int SLATE=0xff8b9198;

    private abstract static class Control extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF bounds=new RectF();
        final boolean checked;
        Control(Context context,boolean checked,String description,Runnable action) {
            super(context);this.checked=checked;
            setContentDescription(description);setFocusable(true);setClickable(true);
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)setDefaultFocusHighlightEnabled(false);
            setOnClickListener(v->action.run());
        }
        final float dp(float n){return n*getResources().getDisplayMetrics().density;}
        final void fill(Canvas c,RectF r,float corner,int color){
            paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRoundRect(r,corner,corner,paint);
        }
        final void outline(Canvas c,RectF r,float corner,int color,float width){
            paint.setStyle(Paint.Style.STROKE);paint.setColor(color);paint.setStrokeWidth(width);
            c.drawRoundRect(r,corner,corner,paint);paint.setStyle(Paint.Style.FILL);
        }
        final void focusRing(Canvas c,RectF r,float corner){
            if(isFocused())outline(c,r,corner,0xffd3ebff,dp(1.25f));
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);
            info.setCheckable(true);info.setChecked(checked);
        }
    }

    static final class Radio extends Control {
        private final Path tick=new Path();
        Radio(Context context,boolean checked,String label,Runnable act){super(context,checked,label,act);}
        @Override public CharSequence getAccessibilityClassName(){return "android.widget.RadioButton";}
        @Override protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f,r=dp(10.5f);
            bounds.set(x-r,y-r,x+r,y+r);
            fill(c,bounds,r,checked?BLUE:0xff152334);
            if(!checked)outline(c,bounds,r,0xff8ba6bc,dp(1));
            if(checked){
                paint.setColor(INK);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.75f));
                paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                tick.reset();tick.moveTo(x-dp(4.2f),y);tick.lineTo(x-dp(1.1f),y+dp(3));tick.lineTo(x+dp(4.9f),y-dp(3.9f));
                c.drawPath(tick,paint);paint.setStyle(Paint.Style.FILL);
            }
            bounds.inset(-dp(3),-dp(3));focusRing(c,bounds,r+dp(3));
        }
    }

    static final class Toggle extends Control {
        Toggle(Context context,boolean checked,String label,Runnable act){super(context,checked,label,act);}
        @Override public CharSequence getAccessibilityClassName(){return "android.widget.Switch";}
        @Override protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f,w=dp(35),h=dp(20),r=h*.5f;
            bounds.set(x-w*.5f,y-r,x+w*.5f,y+r);
            if(checked)fill(c,bounds,r,BLUE);
            else outline(c,bounds,r,SLATE,dp(1));
            paint.setStyle(Paint.Style.FILL);paint.setColor(checked?0xff25415a:0xff9a9fa5);
            float knob=dp(6.8f);
            c.drawCircle(checked?bounds.right-dp(9.5f):bounds.left+dp(9.5f),y,knob,paint);
            bounds.inset(-dp(3),-dp(3));focusRing(c,bounds,r+dp(3));
        }
    }

    static final class Size extends Control {
        private final String text;
        Size(Context context,String text,boolean checked,String label,Runnable act){
            super(context,checked,label,act);this.text=text;
            paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        }
        @Override public CharSequence getAccessibilityClassName(){return "android.widget.RadioButton";}
        @Override protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f;
            bounds.set(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1));
            if(checked)fill(c,bounds,dp(4),BLUE);
            else if(isPressed())fill(c,bounds,dp(4),0xff293e53);
            paint.setStyle(Paint.Style.FILL);paint.setColor(checked?INK:0xffe0eaf5);
            paint.setTextSize(Math.min(getHeight()*.68f,dp(12)));
            c.drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint);
            focusRing(c,bounds,dp(4));
        }
    }
}
