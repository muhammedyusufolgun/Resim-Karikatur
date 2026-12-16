package com.olgun.akillikarikatur;
import android.graphics.*;
import android.media.*;
import android.opengl.*;
import android.view.Surface;
import java.io.*;
import java.nio.*;
import java.util.concurrent.CancellationException;

public final class VideoEncoder {
    public static final int FPS=30,SECONDS=10,FRAMES=FPS*SECONDS,SAMPLE_RATE=44100;
    public interface Progress {void onProgress(int p);}
    private static void check(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    public static void create(Scene scene,File dst,boolean vertical,int sound,short[] music,short[] effect,float gain,Progress progress)throws Exception{
        File dir=dst.getParentFile(),v=File.createTempFile("video_",".mp4",dir),a=File.createTempFile("audio_",".mp4",dir);
        try{encodeVideo(scene,v,vertical?720:1280,vertical?1280:720,progress);encodeAudio(a,sound,music,effect,gain);progress.onProgress(94);merge(v,a,dst);validate(dst,vertical?720:1280,vertical?1280:720);progress.onProgress(100);}
        catch(Exception|Error e){dst.delete();throw e;}finally{v.delete();a.delete();}
    }
    private static void encodeVideo(Scene scene,File file,int w,int h,Progress p)throws Exception{
        MediaCodec codec=null;MediaMuxer mux=null;Surface surface=null;Gl gl=null;Bitmap frame=null;boolean started=false,muxStarted=false;int track=-1;
        try{
            MediaFormat fmt=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,w,h);
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);fmt.setInteger(MediaFormat.KEY_BIT_RATE,2400000);fmt.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            fmt.setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
            codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            try{codec.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);}catch(Exception ex){
                codec.release();codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
                fmt=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,w,h);fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);fmt.setInteger(MediaFormat.KEY_BIT_RATE,2400000);fmt.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);codec.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            }
            surface=codec.createInputSurface();codec.start();started=true;gl=new Gl(surface,w,h);
            mux=new MediaMuxer(file.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(frame);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean eos=false;int n=0;long idle=0;
            while(!eos){
                check();
                if(n<FRAMES){scene.render(canvas,w,h,n/(float)FPS);gl.draw(frame,n*1000000000L/FPS);n++;if(n%10==0)p.onProgress(n*88/FRAMES);if(n==FRAMES)codec.signalEndOfInputStream();}
                boolean drain=true;
                while(drain){int index=codec.dequeueOutputBuffer(info,n==FRAMES?10000:0);
                    if(index==MediaCodec.INFO_TRY_AGAIN_LATER){drain=false;if(n==FRAMES){if(idle==0)idle=System.nanoTime();else if(System.nanoTime()-idle>20_000_000_000L)throw new IOException("Video kodlayıcı zaman aşımı");}}
                    else if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){if(muxStarted)throw new IOException("Kodlayıcı biçimi değişti");track=mux.addTrack(codec.getOutputFormat());mux.start();muxStarted=true;idle=0;}
                    else if(index>=0){idle=0;ByteBuffer b=codec.getOutputBuffer(index);if(b!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&muxStarted){b.position(info.offset);b.limit(info.offset+info.size);mux.writeSampleData(track,b,info);}eos=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(index,false);if(eos)drain=false;}
                }
            }
            if(!muxStarted)throw new IOException("Video kodlanamadı");mux.stop();muxStarted=false;
        }finally{if(gl!=null)gl.close();if(surface!=null)surface.release();if(codec!=null){if(started)try{codec.stop();}catch(Exception ignored){}codec.release();}if(mux!=null){if(muxStarted)try{mux.stop();}catch(Exception ignored){}mux.release();}if(frame!=null)frame.recycle();}
    }
    static short pcm(int i,int choice){
        if(choice==0)return 0;double t=i/(double)SAMPLE_RATE;
        double val=0;
        if(choice==1||choice==3){
            int[] notes={60,64,67,72,67,64,62,65,69,74,69,65,60,64,67,76};int beat=(int)(t/.375)%notes.length;double f=440*Math.pow(2,(notes[beat]-69)/12.0),local=t%.375,env=Math.min(1,local/.018)*Math.exp(-local*5.8);
            val=3900*env*(Math.sin(2*Math.PI*f*t)+.25*Math.sin(4*Math.PI*f*t));
            val+=1550*Math.sin(2*Math.PI*130.8128*t)*(.55+.45*Math.sin(2*Math.PI*t/3));
        }
        if(choice==2||choice==3){double local=t%1.5;double env=Math.exp(-local*14)*Math.min(1,local/.004);val+=3100*env*Math.sin(2*Math.PI*(620*local-100*local*local));}
        double fade=Math.min(1,Math.min(t/.12,(SECONDS-t)/.25));return (short)Math.max(-32767,Math.min(32767,val*Math.max(0,fade)));
    }
    private static void encodeAudio(File file,int sound,short[] music,short[] effect,float gain)throws Exception{
        MediaCodec codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);MediaMuxer mux=null;boolean started=false,muxStarted=false;int track=-1;
        try{
            MediaFormat fmt=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,SAMPLE_RATE,1);fmt.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);fmt.setInteger(MediaFormat.KEY_BIT_RATE,96000);fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,8192);codec.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();started=true;
            mux=new MediaMuxer(file.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();int sample=0,total=SAMPLE_RATE*SECONDS;boolean inputEnd=false,outputEnd=false;long last=System.nanoTime();
            while(!outputEnd){check();if(!inputEnd){int idx=codec.dequeueInputBuffer(10000);if(idx>=0){ByteBuffer in=codec.getInputBuffer(idx);in.clear();in.order(ByteOrder.LITTLE_ENDIAN);int count=Math.min(Math.min(1024,in.remaining()/2),total-sample);for(int j=0;j<count;j++)in.putShort(AudioMix.mix(pcm(sample+j,sound),music,effect,sample+j,gain));codec.queueInputBuffer(idx,0,count*2,sample*1000000L/SAMPLE_RATE,count==0?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);sample+=count;inputEnd=count==0;last=System.nanoTime();}}
                int n=codec.dequeueOutputBuffer(info,10000);if(n==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(codec.getOutputFormat());mux.start();muxStarted=true;last=System.nanoTime();}
                else if(n>=0){ByteBuffer out=codec.getOutputBuffer(n);if(out!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&muxStarted){out.position(info.offset);out.limit(info.offset+info.size);mux.writeSampleData(track,out,info);}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(n,false);last=System.nanoTime();}
                if(System.nanoTime()-last>20_000_000_000L)throw new IOException("Ses kodlama zaman aşımı");
            }
            if(!muxStarted)throw new IOException("Ses kodlanamadı");mux.stop();muxStarted=false;
        }finally{if(started)try{codec.stop();}catch(Exception ignored){}codec.release();if(mux!=null){if(muxStarted)try{mux.stop();}catch(Exception ignored){}mux.release();}}
    }
    private static void merge(File v,File a,File dst)throws IOException{
        MediaExtractor ve=new MediaExtractor(),ae=new MediaExtractor();MediaMuxer m=null;boolean running=false;
        try{ve.setDataSource(v.getAbsolutePath());ae.setDataSource(a.getAbsolutePath());ve.selectTrack(0);ae.selectTrack(0);
            m=new MediaMuxer(dst.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);int vt=m.addTrack(ve.getTrackFormat(0)),at=m.addTrack(ae.getTrackFormat(0));m.start();running=true;
            ByteBuffer b=ByteBuffer.allocateDirect(4*1024*1024);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long videoZero=ve.getSampleTime(),audioZero=ae.getSampleTime();
            // Interleave samples by timestamp so streaming playback and sharing clients can seek efficiently.
            while(true){check();long vp=ve.getSampleTime(),ap=ae.getSampleTime();if(vp>=0)vp-=videoZero;if(ap>=0)ap-=audioZero;if(ap>=SECONDS*1000000L)ap=-1;if(vp<0&&ap<0)break;boolean video=vp>=0&&(ap<0||vp<=ap);MediaExtractor ex=video?ve:ae;long ts=video?vp:ap;b.clear();int count=ex.readSampleData(b,0);if(count<0)break;b.position(0);b.limit(count);info.set(0,count,ts,(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);m.writeSampleData(video?vt:at,b,info);ex.advance();}
            m.stop();running=false;
        }finally{ve.release();ae.release();if(m!=null){if(running)try{m.stop();}catch(Exception ignored){}m.release();}}
    }
    /** Reject a partial, silent-track-missing, or incorrectly sized export before sharing. */
    public static void validate(File f,int width,int height)throws IOException{
        MediaExtractor ex=new MediaExtractor();try{ex.setDataSource(f.getAbsolutePath());
            int video=-1,audio=-1;for(int i=0;i<ex.getTrackCount();i++){MediaFormat fmt=ex.getTrackFormat(i);String mime=fmt.getString(MediaFormat.KEY_MIME);
                if(MediaFormat.MIMETYPE_VIDEO_AVC.equals(mime)){video=i;if(fmt.getInteger(MediaFormat.KEY_WIDTH)!=width||fmt.getInteger(MediaFormat.KEY_HEIGHT)!=height)throw new IOException("Video çözünürlüğü hatalı");}
                else if(MediaFormat.MIMETYPE_AUDIO_AAC.equals(mime)){audio=i;if(fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)!=SAMPLE_RATE)throw new IOException("Ses örnekleme hızı hatalı");}
            }
            if(video<0||audio<0)throw new IOException("Ses veya görüntü parçası eksik");
            ex.selectTrack(video);int frames=0;long first=-1,last=-1;
            while(ex.getSampleTime()>=0){long time=ex.getSampleTime();if(first<0)first=time;last=Math.max(last,time);frames++;ex.advance();}
            if(frames!=FRAMES||first<0||Math.abs((last-first)-((FRAMES-1)*1000000L/FPS))>100000)throw new IOException("Video kare sayısı/süresi hatalı: "+frames);
            ex.unselectTrack(video);ex.selectTrack(audio);ex.seekTo(0,MediaExtractor.SEEK_TO_CLOSEST_SYNC);long audioFirst=ex.getSampleTime(),audioLast=audioFirst;while(ex.getSampleTime()>=0){audioLast=Math.max(audioLast,ex.getSampleTime());ex.advance();}
            if(audioFirst<0||audioLast-audioFirst<SECONDS*1_000_000L-150_000L||audioLast-audioFirst>SECONDS*1_000_000L+100_000L)throw new IOException("Ses süresi hatalı");
        }finally{ex.release();}
    }
    private static final class Gl{
        EGLDisplay display=EGL14.EGL_NO_DISPLAY;EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surf=EGL14.EGL_NO_SURFACE;
        int program,texture,w,h;FloatBuffer vertices;
        Gl(Surface input,int w,int h)throws IOException{
            this.w=w;this.h=h;display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] version=new int[2];if(!EGL14.eglInitialize(display,version,0,version,1))throw new IOException("EGL");
            int[] attr={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,0x3142,1,EGL14.EGL_NONE};
            EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];if(!EGL14.eglChooseConfig(display,attr,0,configs,0,1,count,0)||count[0]<1)throw new IOException("EGL config");
            context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);surf=EGL14.eglCreateWindowSurface(display,configs[0],input,new int[]{EGL14.EGL_NONE},0);
            if(!EGL14.eglMakeCurrent(display,surf,surf,context))throw new IOException("EGL surface");
            int vs=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 pos;attribute vec2 uv;varying vec2 tex;void main(){gl_Position=vec4(pos,0.,1.);tex=uv;}");
            int fs=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float;varying vec2 tex;uniform sampler2D image;void main(){gl_FragColor=texture2D(image,tex);}");
            program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);int[] ok=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IOException(GLES20.glGetProgramInfoLog(program));
            GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);int[] ids=new int[1];GLES20.glGenTextures(1,ids,0);texture=ids[0];GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,GLES20.GL_RGBA,w,h,0,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,null);
            vertices=ByteBuffer.allocateDirect(16*4).order(ByteOrder.nativeOrder()).asFloatBuffer();vertices.put(new float[]{-1,-1,0,1, 1,-1,1,1, -1,1,0,0, 1,1,1,0}).position(0);
        }
        static int shader(int type,String src)throws IOException{int id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,src);GLES20.glCompileShader(id);int[] ok=new int[1];GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IOException(GLES20.glGetShaderInfoLog(id));return id;}
        void draw(Bitmap frame,long nanos)throws IOException{
            GLES20.glViewport(0,0,w,h);GLES20.glUseProgram(program);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D,0,0,0,frame);GLES20.glUniform1i(GLES20.glGetUniformLocation(program,"image"),0);
            int p=GLES20.glGetAttribLocation(program,"pos"),u=GLES20.glGetAttribLocation(program,"uv");vertices.position(0);GLES20.glVertexAttribPointer(p,2,GLES20.GL_FLOAT,false,16,vertices);GLES20.glEnableVertexAttribArray(p);vertices.position(2);GLES20.glVertexAttribPointer(u,2,GLES20.GL_FLOAT,false,16,vertices);GLES20.glEnableVertexAttribArray(u);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
            if(!EGLExt.eglPresentationTimeANDROID(display,surf,nanos)||!EGL14.eglSwapBuffers(display,surf))throw new IOException("Video karesi gönderilemedi");
        }
        void close(){if(display!=EGL14.EGL_NO_DISPLAY){EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surf!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surf);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglReleaseThread();EGL14.eglTerminate(display);}}
    }
}
