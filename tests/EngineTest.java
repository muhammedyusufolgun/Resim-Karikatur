import com.olgun.akillikarikatur.ImageEngine;
import java.util.Arrays;
import java.util.HashSet;

public class EngineTest {
    static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
    static int[] sample(int w,int h){
        int[] input=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int r=(x*255/Math.max(1,w-1)),g=(y*255/Math.max(1,h-1)),b=((x+y)*255/Math.max(1,w+h-2));
            if((x-w*.52)*(x-w*.52)+(y-h*.49)*(y-h*.49)<(Math.min(w,h)*.24)*(Math.min(w,h)*.24)){r=239;g=168;b=99;}
            if(x>w*.4&&x<w*.43&&y>h*.4&&y<h*.46){r=g=b=20;}
            input[y*w+x]=0xff000000|(r<<16)|(g<<8)|b;
        }return input;
    }
    public static void main(String[] args){
        for(int[] size:new int[][]{{1,1},{2,5},{13,7},{180,240},{1100,825}}){
            int w=size[0],h=size[1];int[] src=sample(w,h),backup=src.clone();
            HashSet<Integer> hashes=new HashSet<>();
            for(int style=0;style<6;style++){
                int[] out=ImageEngine.apply(src,w,h,style,.85f,.65f,new ImageEngine.Face[]{new ImageEngine.Face(.5f,.42f,.12f)});
                check(out.length==src.length,"dimensions"); check(Arrays.equals(src,backup),"source mutation"); 
                for(int c:out)check((c>>>24)==255,"opacity");hashes.add(Arrays.hashCode(out));
                check(Arrays.equals(src,ImageEngine.apply(src,w,h,style,0,.65f,null)),"zero strength");
                if(w>100)check(!Arrays.equals(src,out),"effect not applied "+style);
            }
            if(w>100)check(hashes.size()==6,"effects not distinct");
            System.out.println(w+"x"+h+": 6 styles passed");
        }
        int[] src=sample(2560,1920);long t=System.currentTimeMillis();
        check(ImageEngine.apply(src,2560,1920,0,.85f,.65f,new ImageEngine.Face[]{new ImageEngine.Face(.5f,.42f,.12f)}).length==src.length,"export");
        System.out.println("2560x1920 export passed ("+(System.currentTimeMillis()-t)+" ms on host)");
    }
}
