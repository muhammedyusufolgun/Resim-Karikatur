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
        eq(MotionPlan.parse("Araba sağa ilerlesin, sonra kuş uçsun",0).moves,1,4);
        eq(MotionPlan.parse("Sola gitsin ve zıplasın",0).moves,8,2);
        eq(MotionPlan.parse("yakınlaş, uzaklaş, titreş",2).moves,5,11,7);
        eq(MotionPlan.parse("Yukarı çıksın, sonra aşağı insin",0).moves,9,10);
        eq(MotionPlan.parse("Yağmur yağsın, kar yağsın, ışıldasın",2).weather,1,2,3);
        MotionPlan multi=MotionPlan.parse("1. alan sağa, 2. alan zıplasın",2);
        eq(multi.forRegion(0),1);eq(multi.forRegion(1),2);eq(multi.forRegion(2));check(multi.hasTargets(),"target parsing");
        check(MotionPlan.parse("önce zıpla sonra dön",0).mode==1,"sequence");
        check(MotionPlan.parse("aynı anda dön ve zıpla",0).mode==2,"parallel");
        check(!MotionPlan.parse("bilinmeyen bir ifade",0).recognized,"unknown command");
        check(MotionPlan.parse("hızlı zıpla",0).speed>1,"speed");
        check(MotionPlan.parse("yavaş yürü",0).speed<1,"speed slow");
        check(MotionPlan.localTime(0,2,1,2,10)==2 && MotionPlan.localTime(1,2,1,2,10)<0,"first slot");
        check(MotionPlan.localTime(1,2,1,7,10)==2 && MotionPlan.localTime(0,2,1,7,10)<0,"second slot");
        check(MotionPlan.localTime(0,2,2,7,10)==7&&MotionPlan.localTime(1,2,2,7,10)==7,"simultaneous");
        eq(MotionPlan.parse("Resmin her köşesini dolaşsın",0).moves,16);
        eq(MotionPlan.parse("Önce sağ üst, sonra sağ alt, sonra sol alt, sonra sol üst",0).moves,18,20,21,19);
        eq(MotionPlan.parse("Önce sağa, sonra sola, sonra tekrar sağa",0).moves,1,8,1);
        eq(MotionPlan.parse("2. alan her yerde gezsin",0).forRegion(1),16);
        eq(MotionPlan.parse("ortaya gelsin",0).moves,17);
        check(MotionPlan.parse("sağa sola",0).mode==1,"implicit sequence");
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
        System.out.println("Original, single, sequential, simultaneous, Turkish commands, targeting and 10-second timeline tests PASSED");
    }
}
