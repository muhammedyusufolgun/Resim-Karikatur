package com.olgun.akillikarikatur;
import java.util.*;


/** Motion selection names and reusable timeline rules. */
public final class MotionPlan {
    public static final int SINGLE=0,SEQUENTIAL=1,TOGETHER=2;
    public static final String[] MOTIONS={"Otomatik","Sağa","Zıpla","Sallan","Uç / süzül","Yakınlaş","Dön","Titreş","Sola","Yukarı","Aşağı","Uzaklaş","Göz kırp / yanıp sön","Yürü / koş","Dans","Dur","Dolaş","Ortaya gel","Sağ üst","Sol üst","Sağ alt","Sol alt"};
    public static final String[] WEATHER={"Yok","Yağmur","Kar","Işıltı","Sis","Rüzgâr"};
    public static final int[] NONE={};
    public static int[] array(Collection<Integer> c){int[] a=new int[c.size()];int i=0;for(int n:c)a[i++]=n;return a;}
    public static int[] effective(int[] a,int mode){if(a==null||a.length==0)return NONE;if(mode==SINGLE)return new int[]{a[a.length-1]};return a.clone();}
    public static String describe(int[] a,String[] names){if(a==null||a.length==0)return "Yok";StringBuilder b=new StringBuilder();for(int n:a){if(n<0||n>=names.length)continue;if(b.length()>0)b.append(" → ");b.append(names[n]);}return b.length()==0?"Yok":b.toString();}
    /** Seconds local to the active sequence segment. Negative means not active. */
    public static float localTime(int index,int count,int mode,float t,float duration){
        if(count<=0||duration<=0)return -1;
        float time=Math.max(0,Math.min(duration-.0001f,t));
        if(mode==SINGLE)return index==count-1?time:-1;
        if(mode==TOGETHER)return time;
        float slot=duration/count;int active=Math.min(count-1,(int)(time/slot));return index==active?time-active*slot:-1;
    }
}
