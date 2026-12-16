package com.olgun.akillikarikatur;

/** Deterministic, on-device image processing. All coordinates in Face are normalized. */
public final class ImageEngine {
    public static final String[] NAMES = {"Karikatür", "Renkli çizgi", "Kurşun kalem", "Mürekkep", "Poster", "Pastel"};
    public static final class Step {
        public final int style; public final float strength,line;
        public Step(int s,float a,float b){style=s;strength=a;line=b;}
    }
    /** Single, ordered stack, or equal-weight independent effects. Empty is the pixel-exact original. */
    public static int[] applyStack(int[] input,int w,int h,Step[] steps,int mode,Face[] faces){
        if(steps==null||steps.length==0)return input.clone();
        if(mode==0){Step s=steps[steps.length-1];return apply(input,w,h,s.style,s.strength,s.line,faces);}
        if(mode==1){int[] out=input;for(Step s:steps){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();out=apply(out,w,h,s.style,s.strength,s.line,faces);}return out==input?input.clone():out;}
        int[] out=null;int count=0;for(Step s:steps){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();int[] next=apply(input,w,h,s.style,s.strength,s.line,faces);count++;if(out==null)out=next;else for(int i=0;i<out.length;i++)out[i]=mix(out[i],next[i],1f/count);}return out;
    }
    public static final class Face {
        public final float x,y,eye;
        public Face(float x,float y,float eye){this.x=x;this.y=y;this.eye=eye;}
    }
    private static int clamp(int a){return a<0?0:Math.min(255,a);}
    private static int lum(int c){return ((c>>16&255)*77+(c>>8&255)*150+(c&255)*29)>>8;}
    private static int rgb(int r,int g,int b){return 0xff000000|clamp(r)<<16|clamp(g)<<8|clamp(b);}
    private static int mix(int a,int b,float t){return rgb(Math.round((a>>16&255)*(1-t)+(b>>16&255)*t),Math.round((a>>8&255)*(1-t)+(b>>8&255)*t),Math.round((a&255)*(1-t)+(b&255)*t));}
    private static int sample(int[] a,int w,int h,float x,float y){
        x=Math.max(0,Math.min(w-1,x)); y=Math.max(0,Math.min(h-1,y));
        int xi=(int)x,yi=(int)y,xj=Math.min(xi+1,w-1),yj=Math.min(yi+1,h-1);
        return mix(mix(a[yi*w+xi],a[yi*w+xj],x-xi),mix(a[yj*w+xi],a[yj*w+xj],x-xi),y-yi);
    }
    private static int[] warp(int[] a,int w,int h,Face[] faces,float strength){
        if(faces==null||faces.length==0||strength<0.01f)return a;
        int[] output=a.clone();
        for(Face f:faces){
            float cx=f.x*w, cy=f.y*h+f.eye*w*.48f, eye=f.eye*w;
            float rx=eye*1.8f,ry=eye*2.15f;
            if(rx<5||ry<5)continue;
            for(int y=Math.max(0,(int)(cy-ry));y<=Math.min(h-1,(int)(cy+ry));y++){
                for(int x=Math.max(0,(int)(cx-rx));x<=Math.min(w-1,(int)(cx+rx));x++){
                    float dx=x-cx,dy=y-cy,d2=dx*dx/(rx*rx)+dy*dy/(ry*ry);
                    if(d2>=1)continue;
                    float scale=1-.19f*strength*(1-d2)*(1-d2);
                    output[y*w+x]=sample(a,w,h,cx+dx*scale,cy+dy*scale);
                }
            }
        }
        return output;
    }
    /** Edge-aware horizontal/vertical smoothing. Keeps the colors of distinct objects from bleeding. */
    private static int[] smooth(int[] a,int w,int h,int radius,int tolerance){
        int[] b=new int[a.length],c=new int[a.length];
        for(int pass=0;pass<2;pass++){
            int[] src=pass==0?a:b,dst=pass==0?b:c;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int center=src[y*w+x],cr=center>>16&255,cg=center>>8&255,cb=center&255;
                int rr=cr*4,gg=cg*4,bb=cb*4,ww=4;
                for(int k=-radius;k<=radius;k++){
                    if(k==0)continue;
                    int xx=pass==0?Math.max(0,Math.min(w-1,x+k)):x, yy=pass==0?y:Math.max(0,Math.min(h-1,y+k));
                    int p=src[yy*w+xx],r=p>>16&255,g=p>>8&255,bl=p&255;
                    int diff=Math.max(Math.abs(cr-r),Math.max(Math.abs(cg-g),Math.abs(cb-bl)));
                    int weight=diff<tolerance?Math.max(1,4-diff*4/tolerance):0;
                    rr+=r*weight;gg+=g*weight;bb+=bl*weight;ww+=weight;
                }
                dst[y*w+x]=rgb(rr/ww,gg/ww,bb/ww);
            }
        }
        return c;
    }
    private static byte[] grayscale(int[] a){byte[] b=new byte[a.length];for(int i=0;i<a.length;i++)b[i]=(byte)lum(a[i]);return b;}
    private static int v(byte[] a,int i){return a[i]&255;}
    private static byte[] box(byte[] a,int w,int h,int radius){
        byte[] b=new byte[a.length],c=new byte[a.length]; int d=radius*2+1;
        for(int y=0;y<h;y++){
            int row=y*w,sum=0; for(int j=-radius;j<=radius;j++)sum+=v(a,row+Math.max(0,Math.min(w-1,j)));
            for(int x=0;x<w;x++){b[row+x]=(byte)(sum/d);sum+=v(a,row+Math.min(w-1,x+radius+1))-v(a,row+Math.max(0,x-radius));}
        }
        for(int x=0;x<w;x++){
            int sum=0;for(int j=-radius;j<=radius;j++)sum+=v(b,Math.max(0,Math.min(h-1,j))*w+x);
            for(int y=0;y<h;y++){c[y*w+x]=(byte)(sum/d);sum+=v(b,Math.min(h-1,y+radius+1)*w+x)-v(b,Math.max(0,y-radius)*w+x);}
        }
        return c;
    }
    private static float edge(byte[] g,int w,int h,int x,int y,int step,float line){
        int l=Math.max(0,x-step),r=Math.min(w-1,x+step),t=Math.max(0,y-step)*w,b=Math.min(h-1,y+step)*w,m=y*w;
        int gx=v(g,t+r)+2*v(g,m+r)+v(g,b+r)-v(g,t+l)-2*v(g,m+l)-v(g,b+l);
        int gy=v(g,b+l)+2*v(g,b+x)+v(g,b+r)-v(g,t+l)-2*v(g,t+x)-v(g,t+r);
        float magnitude=(Math.abs(gx)+Math.abs(gy))*.25f;
        float threshold=38-24*line;
        return Math.max(0,Math.min(1,(magnitude-threshold)/(37-17*line)))*(.4f+.6f*line);
    }
    private static int quant(float v,int levels){return Math.round(Math.round(clamp(Math.round(v))*(levels-1)/255f)*255f/(levels-1));}
    public static int[] apply(int[] input,int w,int h,int style,float strength,float line,Face[] faces){
        if(w<1||h<1||input.length!=w*h||style<0||style>=NAMES.length)throw new IllegalArgumentException("Image");
        strength=Math.max(0,Math.min(1,strength));line=Math.max(0,Math.min(1,line));
        if(strength==0)return input.clone();
        int[] src=style==0?warp(input,w,h,faces,strength):input;
        float scale=Math.max(w,h)/1000f;
        int radius=Math.max(1,Math.min(6,Math.round(scale*(style==5?4:2.5f))));
        int[] soft=smooth(src,w,h,radius,style==5?64:45);
        byte[] gray=grayscale(soft);
        byte[] blur=(style==2||style==3)?box(box(gray,w,h,Math.max(2,Math.round(scale*6))),w,h,Math.max(2,Math.round(scale*6))):null;
        int[] out=new int[input.length];int step=Math.max(1,Math.round(scale*1.2f));
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*w+x,p=soft[i],red=p>>16&255,green=p>>8&255,blue=p&255,l=v(gray,i);
            float e=edge(gray,w,h,x,y,step,line);int color;
            if(style==2){
                float sketch=Math.min(255,255f*l/Math.max(1,v(blur,i)+5));
                int shade=clamp(Math.round(sketch*(1-.68f*e) - (255-l)*.09f));
                color=rgb(shade,shade,shade);
            }else if(style==3){
                int shade=clamp(Math.round(255-(255-l)*.23f-e*225-(l<65?105:0)));
                color=rgb(shade,shade,shade);
            }else{
                float sat=style==0?1.20f:style==1?1.12f:style==4?1.3f:.83f;
                int levels=style==4?5:style==0?8:style==1?10:14;
                float bias=style==5?15:style==0?6:2;
                int r=quant(l+(red-l)*sat+bias,levels),g=quant(l+(green-l)*sat+bias,levels),b=quant(l+(blue-l)*sat+bias,levels);
                if(style==5){r=(int)(r*.83+43);g=(int)(g*.83+43);b=(int)(b*.83+43);}
                float ink=e*(style==0?.92f:style==1?.78f:style==4?.37f:.25f);
                color=rgb(Math.round(r*(1-ink)+30*ink),Math.round(g*(1-ink)+24*ink),Math.round(b*(1-ink)+42*ink));
            }
            out[i]=mix(input[i],color,strength);
        }
        return out;
    }
}
