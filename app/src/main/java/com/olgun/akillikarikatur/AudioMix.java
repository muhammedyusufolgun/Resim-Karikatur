package com.olgun.akillikarikatur;

/** Shared audio mixing and resampling; no Android dependencies. */
public final class AudioMix {
    private AudioMix(){}
    public static short clip(float n){return (short)Math.max(Short.MIN_VALUE,Math.min(Short.MAX_VALUE,Math.round(n)));}
    public static short sample(short[] pcm,int frame,boolean repeat){
        if(pcm==null||pcm.length==0||frame<0)return 0;
        return frame<pcm.length?pcm[frame]:repeat?pcm[frame%pcm.length]:0;
    }
    public static short mix(short builtIn,short[] music,short[] effect,int frame,float gain){
        // Leave headroom when both imported tracks play; separate track types can be combined.
        float m=sample(music,frame,true),e=sample(effect,frame,false);
        return clip(builtIn+(m+e)*gain*(music!=null&&effect!=null?.5f:.85f));
    }
    public static short interpolate(short a,short b,float fraction){return clip(a+(b-a)*Math.max(0,Math.min(1,fraction)));}
}
