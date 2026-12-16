package com.olgun.akillikarikatur;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.TextView;

/** Shared, light, accessible interface styling for the two editing screens. */
final class StudioUi {
    static final int BG=0xfff5f7fb, WHITE=0xffffffff, INK=0xff19263b, MUTED=0xff64748b,
        ACC=0xff4856cf, LIGHT=0xffedf0ff, BORDER=0xffdce3ee, CANVAS=0xff182438;
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable surface(Context c,int fill,int stroke,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(c,radius));if(stroke!=0)d.setStroke(dp(c,1),stroke);return d;
    }
    static RippleDrawable ripple(Context c,int fill,int stroke,float radius){
        return new RippleDrawable(ColorStateList.valueOf(0x254856cf),surface(c,fill,stroke,radius),null);
    }
    static void selected(TextView v,boolean chosen){
        v.setTextColor(chosen?WHITE:INK);v.setBackground(ripple(v.getContext(),chosen?ACC:WHITE,chosen?0:BORDER,12));v.setSelected(chosen);
    }
    static void preview(View v,boolean empty){
        v.setBackground(surface(v.getContext(),empty?LIGHT:CANVAS,0,14));v.setClipToOutline(true);
    }
    static void empty(Canvas c,Paint p,Context ctx,float w,float h,String label){
        c.drawColor(LIGHT);
        float s=Math.min(dp(ctx,48),Math.min(w,h)*.30f),cx=w/2,cy=h*.38f;
        RectF box=new RectF(cx-s*.5f,cy-s*.45f,cx+s*.5f,cy+s*.45f);
        p.setColor(WHITE);p.setStyle(Paint.Style.FILL);c.drawRoundRect(new RectF(box.left-dp(ctx,6),box.top-dp(ctx,6),box.right+dp(ctx,6),box.bottom+dp(ctx,6)),dp(ctx,12),dp(ctx,12),p);
        p.setColor(ACC);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(ctx,2));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        c.drawRoundRect(box,dp(ctx,6),dp(ctx,6),p);c.drawCircle(cx+s*.21f,cy-s*.17f,s*.09f,p);
        Path hill=new Path();hill.moveTo(box.left+s*.1f,box.bottom-s*.18f);hill.lineTo(cx-s*.16f,cy+s*.02f);hill.lineTo(cx+s*.02f,cy+s*.17f);hill.lineTo(cx+s*.19f,cy+s*.02f);hill.lineTo(box.right-s*.1f,box.bottom-s*.15f);c.drawPath(hill,p);
        p.setStyle(Paint.Style.FILL);p.setColor(INK);p.setTypeface(Typeface.create("sans-serif-medium",0));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(ctx,13));c.drawText(label,cx,Math.min(h-dp(ctx,8),cy+s*.5f+dp(ctx,25)),p);
    }
}
