import com.olgun.akillikarikatur.ImageEngine;
import com.olgun.akillikarikatur.MotionPlan;
import java.util.*;
import com.olgun.akillikarikatur.MotionPath;
import com.olgun.akillikarikatur.AudioMix;
public class FeatureTest {
    static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
    static void eq(int[] a,int... b){check(Arrays.equals(a,b),Arrays.toString(a)+" != "+Arrays.toString(b));}
    public static void main(String[] args){
        int w=50,h=40;int[] image=new int[w*h];for(int i=0;i<image.length;i++)image[i]=0xff000000|((i*41&255)<<16)|((i*17&255)<<8)|(i*7&255);int[] original=image.clone();
        for(int mode=0;mode<3;mode++)eq(ImageEngine.applyStack(image,w,h,new ImageEngine.Step[0],mode,null),image);
        ImageEngine.Step a=new ImageEngine.Step(1,.85f,.65f),b=new ImageEngine.Step(4,.7f,.8f);
        eq(ImageEngine.applyStack(image,w,h,new ImageEngine.Step[]{a,b},0,null),ImageEngine.apply(image,w,h,b.style,b.strength,b.line,null));
        int[] seq=ImageEngine.applyStack(image,w,h,new ImageEngine.Step[]{a,b},1,null),parallel=ImageEngine.applyStack(image,w,h,new ImageEngine.Step[]{a,b},2,null);
        eq(seq,ImageEngine.apply(ImageEngine.apply(image,w,h,a.style,a.strength,a.line,null),w,h,b.style,b.strength,b.line,null));
        check(!Arrays.equals(seq,parallel),"parallel != sequential");eq(image,original);
        eq(MotionPlan.effective(new int[]{1,8,16},MotionPlan.SINGLE),16);
        eq(MotionPlan.effective(new int[]{1,8,16},MotionPlan.SEQUENTIAL),1,8,16);
        eq(MotionPlan.effective(new int[]{1,8,16},MotionPlan.TOGETHER),1,8,16);
        check(MotionPlan.MOTIONS.length==22&&MotionPlan.WEATHER.length==6,"motion and weather choices");
        check(MotionPlan.localTime(0,2,1,2,10)==2 && MotionPlan.localTime(1,2,1,2,10)<0,"first slot");
        check(MotionPlan.localTime(1,2,1,7,10)==2 && MotionPlan.localTime(0,2,1,7,10)<0,"second slot");
        check(MotionPlan.localTime(0,2,2,7,10)==7&&MotionPlan.localTime(1,2,2,7,10)==7,"simultaneous");
        float[] corner=MotionPath.position(new int[]{16},0,.5f,.5f,2,10,1);
        check(corner[0]==0&&corner[1]==0,"upper left");
        corner=MotionPath.position(new int[]{16},0,.5f,.5f,4,10,1);check(corner[0]==1&&corner[1]==0,"upper right");
        corner=MotionPath.position(new int[]{16},0,.5f,.5f,6,10,1);check(corner[0]==1&&corner[1]==1,"lower right");
        corner=MotionPath.position(new int[]{16},0,.5f,.5f,8,10,1);check(corner[0]==0&&corner[1]==1,"lower left");
        float[] p=MotionPath.position(new int[]{1,10},1,.2f,.3f,5,10,1);check(p[0]==1&&Math.abs(p[1]-.3f)<.001,"sequence retains position");
        p=MotionPath.position(new int[]{1,10},1,.2f,.3f,9.99f,10,1);check(p[0]==1&&p[1]>.99,"second leg reaches lower edge");
        p=MotionPath.position(new int[]{1,9},2,.3f,.7f,10,10,1);check(p[0]==1&&p[1]==0,"combined diagonal");
        check(AudioMix.sample(new short[]{10,20},3,true)==20&&AudioMix.sample(new short[]{10,20},3,false)==0,"loop / one shot");
        check(AudioMix.mix((short)0,new short[]{1000},new short[]{1000},0,1)==1000,"mix imported tracks");
        check(AudioMix.clip(60000)==32767&&AudioMix.interpolate((short)0,(short)1000,.5f)==500,"PCM clipping and resampling");
        System.out.println("Original, single, sequential, simultaneous, movement selections, audio mixing and 10-second timeline tests PASSED");
    }
}
