package com.olgun.akillikarikatur;

/** Pure position math shared by preview and export. Coordinates are relative to legal center bounds. */
public final class MotionPath {
    private MotionPath(){}
    public static float clamp(float n){return Math.max(0,Math.min(1,n));}
    public static float mix(float a,float b,float t){return a+(b-a)*clamp(t);}
    public static float smooth(float t){t=clamp(t);return t*t*(3-2*t);}
    public static boolean travels(int m){return m==1||m==4||m==8||m==9||m==10||m==13||m==16||m==17||m==18||m==19||m==20||m==21;}
    public static boolean travels(int[] m){for(int x:m)if(travels(x))return true;return false;}
    /** Walk through every quadrant and all four corners over the clip, starting at the original center. */
    public static float[] roam(float x,float y,float p){
        float[][] points={{x,y},{0,0},{1,0},{1,1},{0,1},{.5f,.5f}};
        float z=clamp(p)*(points.length-1);int i=Math.min(points.length-2,(int)z);
        float f=smooth(z-i);return new float[]{mix(points[i][0],points[i+1][0],f),mix(points[i][1],points[i+1][1],f)};
    }
    public static float[] step(int motion,float x,float y,float p){
        p=clamp(p);float s=smooth(p);
        switch(motion){
            case 1:case 13:return new float[]{mix(x,1,s),y};
            case 8:return new float[]{mix(x,0,s),y};
            case 9:return new float[]{x,mix(y,0,s)};
            case 10:return new float[]{x,mix(y,1,s)};
            case 4:case 16:return roam(x,y,p);
            case 17:return new float[]{mix(x,.5f,s),mix(y,.5f,s)};
            case 18:return new float[]{mix(x,1,s),mix(y,0,s)};
            case 19:return new float[]{mix(x,0,s),mix(y,0,s)};
            case 21:return new float[]{mix(x,0,s),mix(y,1,s)};
            case 20:return new float[]{mix(x,1,s),mix(y,1,s)};
            default:return new float[]{x,y};
        }
    }
    public static float[] position(int[] moves,int mode,float x,float y,float time,float duration,float speed){
        if(moves.length==0)return new float[]{x,y};float elapsed=Math.max(0,time);
        if(mode==MotionPlan.SINGLE)return step(moves[moves.length-1],x,y,elapsed/duration*speed);
        if(mode==MotionPlan.SEQUENTIAL){
            float slot=duration/moves.length;
            for(int i=0;i<moves.length;i++){if(elapsed<i*slot)break;float p=(elapsed-i*slot)/slot;float[] v=step(moves[i],x,y,p>=1?1:p*speed);x=v[0];y=v[1];}
            return new float[]{x,y};
        }
        float dx=0,dy=0,p=elapsed/duration*speed;
        for(int m:moves){float[] v=step(m,x,y,p);dx+=v[0]-x;dy+=v[1]-y;}
        return new float[]{clamp(x+dx),clamp(y+dy)};
    }
}
