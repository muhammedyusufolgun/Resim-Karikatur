import com.olgun.akillikarikatur.ImageEngine;
import com.olgun.akillikarikatur.MotionPlan;
import java.util.*;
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
        System.out.println("Original, single, sequential, simultaneous, Turkish commands, targeting and 10-second timeline tests PASSED");
    }
}
