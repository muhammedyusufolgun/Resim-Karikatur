package com.olgun.akillikarikatur;
import android.graphics.*;
import java.util.*;
/** Paper drawing segmentation and deterministic motion. No cloud/model dependencies. */
public final class Scene {
    public static final String[] MOTION={"Otomatik","Sağa / sola","Zıpla","Sallan","Uç / süzül","Yakınlaş","Dön","Titreş"};
    public static final String[] WEATHER={"Yok","Yağmur","Kar","Işıltı"};
    public static final class Region {
        public final RectF box; public final int motion;
        public Region(RectF b,int m){box=new RectF(b);motion=m;}
    }
    static class Sprite {Bitmap bitmap;Rect rect;int motion;Sprite(Bitmap b,Rect r,int m){bitmap=b;rect=r;motion=m;}}
    final Bitmap source,base;final ArrayList<Sprite> sprites=new ArrayList<>();final boolean paper;
    final int width,height,ambient,weather,globalMotion;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    public final ArrayList<Region> regions;
    public Scene(Bitmap input,ArrayList<Region> manual,int defaultMotion,String command,int chosenWeather){
        source=input;width=input.getWidth();height=input.getHeight();int[] pixels=new int[width*height];input.getPixels(pixels,0,width,0,0,width,height);
        long rr=0,gg=0,bb=0,bright=0,n=0;for(int y=0;y<height;y+=Math.max(1,height/100))for(int x=0;x<width;x+=Math.max(1,width/100)){
            if(x>width*.06&&x<width*.94&&y>height*.06&&y<height*.94)continue;int c=pixels[y*width+x];int r=c>>16&255,g=c>>8&255,b=c&255;
            rr+=r;gg+=g;bb+=b;n++;if(Math.min(r,Math.min(g,b))>155&&Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<60)bright++;
        }
        ambient=Color.rgb((int)(rr/Math.max(1,n)),(int)(gg/Math.max(1,n)),(int)(bb/Math.max(1,n)));paper=bright>n*.72;
        String cmd=command==null?"":command.toLowerCase(new Locale("tr","TR"));
        int commanded=commandMotion(cmd);globalMotion=commanded>0?commanded:defaultMotion>0?defaultMotion:5;
        weather=cmd.contains("yağmur")?1:cmd.contains("kar yağ")?2:cmd.contains("ışıl")?3:chosenWeather;
        regions=manual!=null&&!manual.isEmpty()?new ArrayList<>(manual):paper?autoRegions(pixels):new ArrayList<>();
        int[] background=pixels.clone();
        for(Region reg:regions){
            RectF r=reg.box;int l=Math.max(0,Math.round(r.left*width)),t=Math.max(0,Math.round(r.top*height)),right=Math.min(width,Math.round(r.right*width)),bottom=Math.min(height,Math.round(r.bottom*height));
            if(right-l<4||bottom-t<4)continue;
            Rect rect=new Rect(l,t,right,bottom);
            int[] ar=new int[rect.width()*rect.height()];int k=0;
            for(int y=t;y<bottom;y++)for(int x=l;x<right;x++){
                int color=pixels[y*width+x];if(paper){int delta=distance(color,ambient);int alpha=Math.max(0,Math.min(255,(delta-18)*8));ar[k++]=alpha<<24|color&0xffffff;background[y*width+x]=ambient;}
                else{ar[k++]=color;background[y*width+x]=ambient;}
            }
            int movement=reg.motion>0?reg.motion:commanded>0?commanded:defaultMotion>0?defaultMotion:rect.width()>rect.height()*1.5?1:rect.height()>rect.width()*1.35?2:3;
            sprites.add(new Sprite(Bitmap.createBitmap(ar,rect.width(),rect.height(),Bitmap.Config.ARGB_8888),rect,movement));
        }
        base=sprites.isEmpty()?input:Bitmap.createBitmap(background,width,height,Bitmap.Config.ARGB_8888);
    }
    static int commandMotion(String s){
        if(s.contains("dön")||s.contains("teker"))return 6;
        if(s.contains("zıpla")||s.contains("yürü")||s.contains("koş")||s.contains("dans"))return 2;
        if(s.contains("uç")||s.contains("bulut")||s.contains("kanat"))return 4;
        if(s.contains("salla")||s.contains("rüzgar")||s.contains("rüzgâr"))return 3;
        if(s.contains("araba")||s.contains("araç")||s.contains("sağ")||s.contains("sol")||s.contains("ilerle")||s.contains("ak"))return 1;
        if(s.contains("yakın")||s.contains("büyü"))return 5;
        if(s.contains("titre"))return 7;return 0;
    }
    static int distance(int a,int b){return Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))));}
    private ArrayList<Region> autoRegions(int[] px){
        int gw=Math.min(150,width),gh=Math.min(150,height);boolean[] mask=new boolean[gw*gh],joined=new boolean[mask.length],seen=new boolean[mask.length];
        for(int y=0;y<gh;y++)for(int x=0;x<gw;x++){int c=px[Math.min(height-1,(int)((y+.5)*height/gh))*width+Math.min(width-1,(int)((x+.5)*width/gw))];mask[y*gw+x]=distance(c,ambient)>55;}
        for(int y=0;y<gh;y++)for(int x=0;x<gw;x++){boolean ink=false;for(int dy=-2;dy<=2&&!ink;dy++)for(int dx=-2;dx<=2;dx++){int xx=x+dx,yy=y+dy;if(xx>=0&&xx<gw&&yy>=0&&yy<gh&&mask[yy*gw+xx]){ink=true;break;}}joined[y*gw+x]=ink;}
        ArrayList<Rect> rects=new ArrayList<>();int[] queue=new int[mask.length];
        for(int i=0;i<mask.length;i++){if(!joined[i]||seen[i])continue;int head=0,tail=1;queue[0]=i;seen[i]=true;int l=gw,r=0,t=gh,b=0,ink=0;
            while(head<tail){int j=queue[head++],x=j%gw,y=j/gw;if(mask[j]){l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);ink++;}
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int xx=x+dx,yy=y+dy;if(xx<0||xx>=gw||yy<0||yy>=gh)continue;int k=yy*gw+xx;if(joined[k]&&!seen[k]){seen[k]=true;queue[tail++]=k;}}
            }if(ink>Math.max(5,gw*gh/1200)&&r-l>2&&b-t>2)rects.add(new Rect(Math.max(0,l-2),Math.max(0,t-2),Math.min(gw,r+3),Math.min(gh,b+3)));
        }
        rects.sort((a,b)->Integer.compare(b.width()*b.height(),a.width()*a.height()));ArrayList<Region> out=new ArrayList<>();
        for(Rect r:rects){if(out.size()==5)break;RectF candidate=new RectF(r.left/(float)gw,r.top/(float)gh,r.right/(float)gw,r.bottom/(float)gh);boolean overlap=false;for(Region old:out)if(RectF.intersects(old.box,candidate)){overlap=true;break;}if(!overlap)out.add(new Region(candidate,0));}
        return out;
    }
    public void render(Canvas c,int outW,int outH,float seconds){
        c.drawColor(paper?ambient:0xff23242f);float fit=Math.min(outW/(float)width,outH/(float)height);
        float dw=width*fit,dh=height*fit,x=(outW-dw)/2,y=(outH-dh)/2;
        c.save();c.translate(x,y);c.scale(fit,fit);c.clipRect(0,0,width,height);
        if(sprites.isEmpty()){
            c.save();float loop=(float)Math.sin(seconds*Math.PI*2/5),zoom=1.05f+.055f*loop;
            c.translate(width*.5f,height*.5f);if(globalMotion==6)c.rotate(loop*5);else if(globalMotion==3)c.rotate(loop*3);
            if(globalMotion==1)c.translate(loop*width*.024f,0);if(globalMotion==2||globalMotion==4)c.translate(0,loop*height*.025f);
            c.scale(zoom,zoom);c.translate(-width/2f,-height/2f);c.drawBitmap(source,0,0,paint);c.restore();
        }else{
            c.drawBitmap(base,0,0,paint);
            for(int i=0;i<sprites.size();i++){Sprite s=sprites.get(i);Rect r=s.rect;float phase=seconds+(i*.45f),wave=(float)Math.sin(phase*Math.PI*2/3),dx=0,dy=0,angle=0,scale=1;
                switch(s.motion){case 1:dx=wave*Math.min(width*.11f,r.width()*.4f);break;case 2:dy=-(float)Math.abs(Math.sin(phase*Math.PI))*Math.min(height*.11f,r.height()*.22f);dx=wave*r.width()*.07f;angle=wave*4;break;case 3:angle=wave*9;break;case 4:dx=wave*width*.065f;dy=(float)Math.cos(phase*Math.PI)*height*.035f;angle=wave*5;break;case 5:scale=1+.10f*wave;break;case 6:angle=seconds*24;break;case 7:dx=(float)Math.sin(phase*Math.PI*16)*r.width()*.025f;break;}
                // keep moving drawing inside image
                dx=Math.max(-r.left,Math.min(width-r.right,dx));dy=Math.max(-r.top,Math.min(height-r.bottom,dy));
                c.save();c.translate(dx,dy);c.rotate(angle,r.exactCenterX(),r.exactCenterY());c.scale(scale,scale,r.exactCenterX(),r.exactCenterY());c.drawBitmap(s.bitmap,r.left,r.top,paint);c.restore();
            }
        }
        if(weather>0){paint.setColor(weather==1?0xaa65bafc:weather==2?0xddffffff:0xcaffd154);paint.setStrokeWidth(Math.max(1,width/500f));
            for(int i=0;i<45;i++){float xx=((i*67.13f+(weather==2?seconds*8:0))%width+width)%width;float yy=((i*101.37f+seconds*(weather==1?height*.65f:height*.10f))%height+height)%height;
                if(weather==1)c.drawLine(xx,yy,xx-width*.012f,yy+height*.055f,paint);else c.drawCircle(xx,yy,Math.max(1,width*(weather==2?.004f:.0025f)),paint);
            }paint.setColor(Color.WHITE);
        }c.restore();
    }
}
