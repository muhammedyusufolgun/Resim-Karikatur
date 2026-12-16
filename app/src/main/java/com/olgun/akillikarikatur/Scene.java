package com.olgun.akillikarikatur;
import android.graphics.*;
import java.util.*;

/** Deterministic on-device paper segmentation, polygon masking and multi-effect motion. */
public final class Scene {
    public static final String[] MOTION=MotionPlan.MOTIONS,WEATHER=MotionPlan.WEATHER;
    public static final class Region {
        public final RectF box; public final int[] moves; public final float[] polygon; public final boolean square;
        public Region(RectF b,int m){this(b,m==0?new int[0]:new int[]{m},null,false);}
        public Region(RectF b,int[] m,float[] path,boolean square){box=new RectF(b);moves=m==null?new int[0]:m.clone();polygon=path==null?null:path.clone();this.square=square;}
        public Region withBox(RectF b){return new Region(b,moves,polygon,square);}
        public Region withMoves(int[] m){return new Region(box,m,polygon,square);}
        public Path path(RectF dest){Path p=new Path();if(polygon==null){p.addRect(dest,Path.Direction.CW);return p;}p.moveTo(dest.left+dest.width()*polygon[0],dest.top+dest.height()*polygon[1]);for(int i=2;i<polygon.length;i+=2)p.lineTo(dest.left+dest.width()*polygon[i],dest.top+dest.height()*polygon[i+1]);p.close();return p;}
        public boolean contains(float x,float y){if(!box.contains(x,y))return false;if(polygon==null)return true;float px=(x-box.left)/box.width(),py=(y-box.top)/box.height();boolean hit=false;for(int i=0,j=polygon.length-2;i<polygon.length;j=i,i+=2){float xi=polygon[i],yi=polygon[i+1],xj=polygon[j],yj=polygon[j+1];if((yi>py)!=(yj>py)&&px<(xj-xi)*(py-yi)/(yj-yi)+xi)hit=!hit;}return hit;}
    }
    static class Sprite {Bitmap bitmap;Rect rect;int[] moves;Sprite(Bitmap b,Rect r,int[] m){bitmap=b;rect=r;moves=m;}}
    final Bitmap source,base;final ArrayList<Sprite> sprites=new ArrayList<>();final boolean paper;
    final int width,height,ambient,mode;final int[] weather,globalMotion;final float speed;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    public final ArrayList<Region> regions;public final MotionPlan commandPlan; Bitmap overlay; int overlayAlpha=128;
    public void setOverlay(Bitmap bitmap,int alpha){overlay=bitmap;overlayAlpha=Math.max(0,Math.min(255,alpha));}
    // Compatibility constructor for callers that apply one movement.
    public Scene(Bitmap input,ArrayList<Region> manual,int movement,String command,int environment){this(input,manual,movement==0?new int[0]:new int[]{movement},command,environment==0?new int[0]:new int[]{environment},MotionPlan.SINGLE,true);}
    public Scene(Bitmap input,ArrayList<Region> manual,int[] moves,String command,int[] environments,int composition,boolean autoDetect){
        source=input;width=input.getWidth();height=input.getHeight();int[] pixels=new int[width*height];input.getPixels(pixels,0,width,0,0,width,height);
        long rr=0,gg=0,bb=0,bright=0,n=0;for(int y=0;y<height;y+=Math.max(1,height/100))for(int x=0;x<width;x+=Math.max(1,width/100)){
            if(x>width*.06&&x<width*.94&&y>height*.06&&y<height*.94)continue;int color=pixels[y*width+x];int r=color>>16&255,g=color>>8&255,b=color&255;
            rr+=r;gg+=g;bb+=b;n++;if(Math.min(r,Math.min(g,b))>155&&Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<60)bright++;
        }
        ambient=Color.rgb((int)(rr/Math.max(1,n)),(int)(gg/Math.max(1,n)),(int)(bb/Math.max(1,n)));paper=bright>n*.72;
        commandPlan=MotionPlan.parse(command,composition);mode=commandPlan.mode;speed=commandPlan.speed;
        int[] cmds=commandPlan.moves;globalMotion=cmds.length>0?cmds:moves.length>0?moves:new int[]{autoDetect?5:15};
        LinkedHashSet<Integer> env=new LinkedHashSet<>();for(int v:environments)if(v>0)env.add(v);for(int v:commandPlan.weather)env.add(v);weather=MotionPlan.array(env);
        regions=manual!=null?new ArrayList<>(manual):paper&&autoDetect?autoRegions(pixels):new ArrayList<>();
        // If no distinct subject is found, an explicit travel command moves the whole image as a layer.
        if(regions.isEmpty()&&manual==null&&(MotionPath.travels(globalMotion)||commandPlan.hasTargets()))
            regions.add(new Region(new RectF(0,0,1,1),globalMotion,null,false));
        int[] background=pixels.clone();int regionIndex=0;
        for(Region reg:regions){
            RectF r=reg.box;int l=Math.max(0,Math.round(r.left*width)),t=Math.max(0,Math.round(r.top*height)),right=Math.min(width,Math.round(r.right*width)),bottom=Math.min(height,Math.round(r.bottom*height));
            if(right-l<4||bottom-t<4){regionIndex++;continue;}
            Rect rect=new Rect(l,t,right,bottom);int rw=rect.width(),rh=rect.height();int[] ar=new int[rw*rh];int[] mask=null;
            if(reg.polygon!=null){
                Bitmap maskBmp=Bitmap.createBitmap(rw,rh,Bitmap.Config.ARGB_8888);Canvas mc=new Canvas(maskBmp);Paint mp=new Paint(Paint.ANTI_ALIAS_FLAG);mp.setColor(Color.WHITE);mc.drawPath(reg.path(new RectF(0,0,rw,rh)),mp);mask=new int[rw*rh];maskBmp.getPixels(mask,0,rw,0,0,rw,rh);maskBmp.recycle();
            }
            int k=0;
            for(int y=t;y<bottom;y++)for(int x=l;x<right;x++){
                int color=pixels[y*width+x],selected=mask==null?255:mask[k]>>>24;
                int alpha=selected;
                if(paper&&!(l==0&&t==0&&right==width&&bottom==height)){int delta=distance(color,ambient);alpha=alpha*Math.max(0,Math.min(255,(delta-18)*8))/255;}
                ar[k++]=alpha<<24|color&0xffffff;if(selected>0){
                    // Preserve unselected pixels, approximate filled background from the neighboring edge.
                    int fill=paper?ambient:edgeFill(pixels,x,y,rect);
                    int c1=color,c2=fill,inv=255-selected;background[y*width+x]=Color.rgb(((c1>>16&255)*inv+(c2>>16&255)*selected)/255,((c1>>8&255)*inv+(c2>>8&255)*selected)/255,((c1&255)*inv+(c2&255)*selected)/255);
                }
            }
            int[] parsed=commandPlan.forRegion(regionIndex);int[] movement=parsed.length>0?parsed:reg.moves.length>0?reg.moves:commandPlan.hasTargets()?new int[]{15}:manual==null&&moves.length>0?moves:new int[]{16};
            sprites.add(new Sprite(Bitmap.createBitmap(ar,rw,rh,Bitmap.Config.ARGB_8888),rect,movement));regionIndex++;
        }
        base=sprites.isEmpty()?input:Bitmap.createBitmap(background,width,height,Bitmap.Config.ARGB_8888);
    }
    private int edgeFill(int[] pixels,int x,int y,Rect rect){int dl=x-rect.left,dr=rect.right-1-x,dt=y-rect.top,db=rect.bottom-1-y;int min=Math.min(Math.min(dl,dr),Math.min(dt,db));if(min==dl&&rect.left>0)return pixels[y*width+rect.left-1];if(min==dr&&rect.right<width)return pixels[y*width+rect.right];if(min==dt&&rect.top>0)return pixels[(rect.top-1)*width+x];if(rect.bottom<height)return pixels[rect.bottom*width+x];return ambient;}
    static int commandMotion(String s){int[] a=MotionPlan.parse(s,MotionPlan.SINGLE).moves;return a.length==0?0:a[0];}
    static int distance(int a,int b){return Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))));}
    public void release(){if(base!=source&&!base.isRecycled())base.recycle();for(Sprite sprite:sprites)if(!sprite.bitmap.isRecycled())sprite.bitmap.recycle();}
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
        for(Rect r:rects){if(out.size()==8)break;RectF candidate=new RectF(r.left/(float)gw,r.top/(float)gh,r.right/(float)gw,r.bottom/(float)gh);boolean overlap=false;for(Region old:out)if(RectF.intersects(old.box,candidate)){overlap=true;break;}if(!overlap)out.add(new Region(candidate,0));}
        return out;
    }
    static final class Transform {float dx,dy,rotation,scale=1,opacity=1;}
    private Transform transform(int[] values,int comp,float time,float rw,float rh,boolean full){
        Transform out=new Transform();int[] list=MotionPlan.effective(values,comp);
        for(int i=0;i<list.length;i++){
            float local=MotionPlan.localTime(i,list.length,comp,time,VideoEncoder.SECONDS);
            if(local<0)continue;
            float t=local*speed,phase=(float)(t*Math.PI*2/3),wave=(float)Math.sin(phase),bounce=(float)Math.abs(Math.sin(t*Math.PI));
            float xAmp=Math.min(width*(full?.04f:.12f),rw*.42f),yAmp=Math.min(height*(full?.035f:.12f),rh*.35f);
            switch(list[i]){
                case 1:if(full)out.dx+=xAmp*(.5f-.5f*(float)Math.cos(phase));break;
                case 8:if(full)out.dx-=xAmp*(.5f-.5f*(float)Math.cos(phase));break;
                case 2:out.dy-=bounce*yAmp;break;
                case 3:out.rotation+=wave*(full?3:12);break;
                case 4:if(full)out.dx+=wave*xAmp;out.dy-=yAmp*.3f*bounce;out.rotation+=wave*4;break;
                case 5:out.scale*=1+.16f*(.5f-.5f*(float)Math.cos(phase));break;
                case 6:out.rotation+=full?wave*7:t*36;break;
                case 7:out.dx+=(float)Math.sin(t*Math.PI*16)*rw*.022f;break;
                case 9:if(full)out.dy-=yAmp*(.5f-.5f*(float)Math.cos(phase));break;
                case 10:if(full)out.dy+=yAmp*(.5f-.5f*(float)Math.cos(phase));break;
                case 11:out.scale*=1-.16f*(.5f-.5f*(float)Math.cos(phase));break;
                case 12:out.opacity*=.32f+.68f*(.5f+.5f*(float)Math.cos(t*Math.PI*3));break;
                case 13:if(full)out.dx+=xAmp*(.5f-.5f*(float)Math.cos(phase));out.dy-=bounce*yAmp*.25f;out.rotation+=wave*5;break;
                case 14:out.dx+=wave*xAmp*.45f;out.dy-=bounce*yAmp*.55f;out.rotation+=wave*12;break;
                case 15:break;
            }
        }
        out.scale=Math.max(.6f,Math.min(1.6f,out.scale));return out;
    }
    public void render(Canvas c,int outW,int outH,float seconds){
        c.drawColor(paper?ambient:0xff23242f);float fit=Math.min(outW/(float)width,outH/(float)height);
        float dw=width*fit,dh=height*fit,x=(outW-dw)/2,y=(outH-dh)/2;
        c.save();c.translate(x,y);c.scale(fit,fit);c.clipRect(0,0,width,height);paint.setAlpha(255);
        if(sprites.isEmpty()){
            Transform q=transform(globalMotion,mode,seconds,width,height,true);
            c.save();c.translate(width*.5f+q.dx,height*.5f+q.dy);c.rotate(q.rotation);c.scale(q.scale,q.scale);c.translate(-width/2f,-height/2f);paint.setAlpha((int)(255*q.opacity));c.drawBitmap(source,0,0,paint);c.restore();paint.setAlpha(255);
        }else{
            c.drawBitmap(base,0,0,paint);
            for(int i=0;i<sprites.size();i++){Sprite s=sprites.get(i);Rect r=s.rect;Transform t=transform(s.moves,mode,seconds,r.width(),r.height(),false);
                int[] effective=MotionPlan.effective(s.moves,mode);
                boolean travel=MotionPath.travels(effective);
                double angle=Math.toRadians(t.rotation);float ax=(float)Math.abs(Math.cos(angle)),ay=(float)Math.abs(Math.sin(angle));
                float rawW=ax*r.width()+ay*r.height(),rawH=ay*r.width()+ax*r.height();
                // Keep the rotated sprite inside the image. Large selections shrink to leave room to travel.
                float maxSpan=travel?.62f:1f;t.scale=Math.min(t.scale,Math.min(width*maxSpan/rawW,height*maxSpan/rawH));
                float halfW=rawW*t.scale/2,halfH=rawH*t.scale/2;
                float rangeX=Math.max(0,width-2*halfW),rangeY=Math.max(0,height-2*halfH);
                float startX=rangeX>0?MotionPath.clamp((r.exactCenterX()-halfW)/rangeX):.5f,startY=rangeY>0?MotionPath.clamp((r.exactCenterY()-halfH)/rangeY):.5f;
                float[] pos=MotionPath.position(effective,mode,startX,startY,seconds,VideoEncoder.SECONDS,speed);
                float cx=Math.max(halfW,Math.min(width-halfW,halfW+rangeX*pos[0]+t.dx)),cy=Math.max(halfH,Math.min(height-halfH,halfH+rangeY*pos[1]+t.dy));
                c.save();c.translate(cx,cy);c.rotate(t.rotation);c.scale(t.scale,t.scale);paint.setAlpha((int)(255*t.opacity));c.drawBitmap(s.bitmap,-r.width()/2f,-r.height()/2f,paint);paint.setAlpha(255);c.restore();
            }
        }
        int[] env=MotionPlan.effective(weather,mode);
        for(int i=0;i<env.length;i++){float local=MotionPlan.localTime(i,env.length,mode,seconds,VideoEncoder.SECONDS);if(local<0)continue;int type=env[i];float s=local*speed;
            if(type==4){paint.setColor(0x35ffffff);for(int j=0;j<5;j++){float xx=(j*width*.32f+s*width*.025f)%(width*1.6f)-width*.4f;c.drawOval(new RectF(xx,height*.55f,xx+width*.65f,height*.95f),paint);}continue;}
            paint.setColor(type==1?0xaa65bafc:type==2?0xddffffff:type==3?0xcaffd154:0x99d6e8f4);paint.setStrokeWidth(Math.max(1,width/500f));
            for(int j=0;j<45;j++){float xx=((j*67.13f+(type==2?s*8:type==5?s*width*.3f:0))%width+width)%width;float yy=((j*101.37f+s*(type==1?height*.65f:height*.10f))%height+height)%height;
                if(type==1)c.drawLine(xx,yy,xx-width*.012f,yy+height*.055f,paint);else if(type==5)c.drawLine(xx,yy,xx+width*.06f,yy-height*.008f,paint);else c.drawCircle(xx,yy,Math.max(1,width*(type==2?.004f:.0025f)),paint);
            }
        }
        if(overlay!=null&&!overlay.isRecycled()&&overlayAlpha>0){float z=Math.min(width/(float)overlay.getWidth(),height/(float)overlay.getHeight());float ow=overlay.getWidth()*z,oh=overlay.getHeight()*z;paint.setColor(Color.WHITE);paint.setAlpha(overlayAlpha);c.drawBitmap(overlay,null,new RectF((width-ow)/2,(height-oh)/2,(width+ow)/2,(height+oh)/2),paint);}
        paint.setColor(Color.WHITE);paint.setAlpha(255);c.restore();
    }
}
