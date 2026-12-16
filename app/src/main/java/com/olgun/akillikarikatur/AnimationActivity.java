package com.olgun.akillikarikatur;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class AnimationActivity extends Activity {
    final int BG=0xfff6f4f1,INK=0xff222332,MUTED=0xff686776,ACC=0xff6a47c8,WHITE=0xffffffff,LIGHT=0xffeae4f9,BORDER=0xffe2dfeb;
    static final int PICK=31,CAMERA=32,SAVE=33;
    LinearLayout root,options;TextView gallery,camera,generate,play,share,save,previewButton,clear,status,modeHelp,cancel;
    Spinner mode,motion,weather,sound,orientation;EditText command;ProgressBar progress;SceneView canvas;
    Uri sourceUri,videoUri,captureUri;File videoFile;Bitmap photo;Scene scene;boolean loading,exporting,playing,dead;
    final ArrayList<Scene.Region> regions=new ArrayList<>();final ExecutorService worker=Executors.newSingleThreadExecutor();Future<?> task; int exportToken;
    final Handler handler=new Handler(Looper.getMainLooper());long playStart;
    final Runnable refresh=()->rebuild();
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);createUi();
        if(state!=null){String s=state.getString("source");String cap=state.getString("capture");if(cap!=null)captureUri=Uri.parse(cap);if(s!=null)load(Uri.parse(s));}else if(getIntent().getData()!=null)load(getIntent().getData());
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(sourceUri!=null)b.putString("source",sourceUri.toString());if(captureUri!=null)b.putString("capture",captureUri.toString());}
    @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);resize();}
    @Override protected void onDestroy(){dead=true;handler.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    LinearLayout.LayoutParams size(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    GradientDrawable bg(int fill,int border,int r){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(r));if(border!=0)d.setStroke(dp(1),border);return d;}
    TextView text(String s,int font,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(font);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));return t;}
    TextView button(String s,boolean primary){TextView t=text(s,14,primary?WHITE:ACC,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(2),dp(9),dp(2));t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x336a47c8),bg(primary?ACC:WHITE,primary?0:BORDER,12),null));t.setClickable(true);t.setFocusable(true);return t;}
    void addWeighted(LinearLayout r,View v,int margin,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);p.setMarginStart(dp(margin));r.addView(v,p);}
    void gap(LinearLayout v,int h){v.addView(new View(this),size(-1,h));}
    void label(LinearLayout p,String s){p.addView(text(s,13,INK,true));}
    Spinner spinner(LinearLayout p,String title,String[] values){label(p,title);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);s.setAdapter(a);s.setBackground(bg(LIGHT,0,10));s.setPadding(dp(10),0,dp(8),0);p.addView(s,size(-1,44));gap(p,7);return s;}
    void createUi(){
        root=col();root.setBackgroundColor(BG);setContentView(root);
        if(Build.VERSION.SDK_INT>=30){root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(in.left,in.top,in.right,in.bottom);return i;});root.requestApplyInsets();}
        LinearLayout head=row();head.setPadding(dp(16),dp(9),dp(16),dp(10));TextView back=button("‹",false);head.addView(back,size(40,42));back.setOnClickListener(v->{if(exporting)new AlertDialog.Builder(this).setMessage("Video oluşturuluyor. İşlem iptal edilsin mi?").setNegativeButton("Devam et",null).setPositiveButton("İptal",(d,w)->finish()).show();else finish();});
        LinearLayout titles=col();titles.setPadding(dp(12),0,0,0);titles.addView(text("Resim Efekt",21,INK,true));titles.addView(text("Canlandırma stüdyosu",12,MUTED,false));head.addView(titles,new LinearLayout.LayoutParams(0,-2,1));ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.app_icon);head.addView(icon,size(48,48));root.addView(head);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);LinearLayout content=col();content.setPadding(dp(16),0,dp(16),dp(20));scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout imports=row();gallery=button("Galeriden seç",false);camera=button("Fotoğraf çek",true);addWeighted(imports,gallery,0,44);addWeighted(imports,camera,8,44);content.addView(imports);gallery.setOnClickListener(v->pick());camera.setOnClickListener(v->capture());gap(content,10);
        LinearLayout frame=col();frame.setPadding(dp(8),dp(8),dp(8),dp(8));frame.setBackground(bg(WHITE,BORDER,17));canvas=new SceneView();frame.addView(canvas,size(-1,272));resize();gap(frame,6);
        LinearLayout prevrow=row();previewButton=button("▶ Hareket önizle",false);clear=button("Alanları sil",false);addWeighted(prevrow,previewButton,0,40);addWeighted(prevrow,clear,8,40);frame.addView(prevrow);
        previewButton.setOnClickListener(v->{if(photo==null)return;playing=!playing;playStart=SystemClock.uptimeMillis();sync();canvas.invalidate();});clear.setOnClickListener(v->{regions.clear();playing=false;rebuild();});
        content.addView(frame);gap(content,12);
        TextView spec=text("720p HD  •  15 saniye  •  30 FPS  •  MP4",13,ACC,true);spec.setGravity(Gravity.CENTER);spec.setBackground(bg(LIGHT,0,12));content.addView(spec,size(-1,42));gap(content,12);
        options=col();options.setPadding(dp(14),dp(12),dp(14),dp(10));options.setBackground(bg(WHITE,BORDER,16));
        mode=spinner(options,"Canlandırma yöntemi",new String[]{"Otomatik bölge algılama","Manuel alan seçimi","Türkçe hareket komutu"});
        modeHelp=text("Beyaz kâğıttaki şekiller algılanır. Fotoğraflarda kamera hareketi uygulanır.",12,MUTED,false);options.addView(modeHelp);gap(options,9);
        motion=spinner(options,"Hareket",Scene.MOTION);
        command=new EditText(this);command.setTextSize(14);command.setMinLines(2);command.setHint("Örnek: araba sağa ilerlesin, yağmur yağsın");command.setBackground(bg(BG,BORDER,10));command.setPadding(dp(10),dp(6),dp(10),dp(6));options.addView(command,size(-1,-2));gap(options,9);
        weather=spinner(options,"Ortam efekti",Scene.WEATHER);
        sound=spinner(options,"Video sesi",new String[]{"Sessiz","Müzik","Ses efekti","Müzik + ses efekti"});sound.setSelection(3);
        orientation=spinner(options,"Video yönü",new String[]{"Yatay 1280 × 720","Dikey 720 × 1280"});
        TextView note=text("Hareketler cihazda üretilir. Türkçe komutlar desteklenen anahtar sözcüklerle işlenir; üretken AI kullanılmaz.",11,MUTED,false);options.addView(note);content.addView(options);gap(content,12);
        status=text("Bir çizim veya fotoğraf seçin.",13,MUTED,false);content.addView(status);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(ACC));progress.setVisibility(View.GONE);content.addView(progress,size(-1,8));
        cancel=button("Oluşturmayı iptal et",false);cancel.setVisibility(View.GONE);content.addView(cancel,size(-1,40));cancel.setOnClickListener(v->cancelExport());
        LinearLayout footer=col();footer.setPadding(dp(16),dp(10),dp(16),dp(10));footer.setBackgroundColor(WHITE);
        generate=button("MP4 Video Oluştur",true);footer.addView(generate,size(-1,49));generate.setOnClickListener(v->createVideo());gap(footer,7);
        LinearLayout out=row();play=button("Videoyu izle",false);share=button("Paylaş",false);save=button("Kaydet",false);
        addWeighted(out,play,0,40);addWeighted(out,share,7,40);addWeighted(out,save,7,40);footer.addView(out);root.addView(footer);play.setOnClickListener(v->playFile());share.setOnClickListener(v->{try{MediaIO.share(this,videoUri,"video/mp4");}catch(Exception e){toast("Paylaşma uygulaması bulunamadı.");}});save.setOnClickListener(v->saveFile());
        android.widget.AdapterView.OnItemSelectedListener selected=new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int index,long id){if(p==mode){modeHelp.setText(index==0?"Kâğıttaki şekiller algılanır; normal fotoğrafa kamera hareketi uygulanır.":index==1?"Hareket edecek bölgeyi resmin üzerinde sürükleyerek işaretleyin (en fazla 5 alan).":"Komutta yürü, zıpla, dön, uç, salla, ilerle, yaklaş, yağmur veya kar yağ gibi kelimeleri kullanın.");command.setVisibility(index==2?View.VISIBLE:View.GONE);playing=false;}schedule();sync();}public void onNothingSelected(AdapterView<?> p){}};
        mode.setOnItemSelectedListener(selected);motion.setOnItemSelectedListener(selected);weather.setOnItemSelectedListener(selected);orientation.setOnItemSelectedListener(selected);
        command.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){schedule();}public void afterTextChanged(android.text.Editable e){}});
        command.setVisibility(View.GONE);sync();
    }
    void resize(){if(canvas==null)return;ViewGroup.LayoutParams p=canvas.getLayoutParams();p.height=dp(getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?210:Math.max(220,Math.min(330,getResources().getConfiguration().screenHeightDp*38/100)));canvas.setLayoutParams(p);}
    void enabled(View v,boolean e){v.setEnabled(e);v.setAlpha(e?1:.43f);}
    void sync(){if(dead||generate==null)return;boolean ready=photo!=null&&!loading&&!exporting;enabled(gallery,!loading&&!exporting);enabled(camera,!loading&&!exporting);enabled(generate,ready&&scene!=null);enabled(previewButton,ready);enabled(clear,ready&&mode.getSelectedItemPosition()==1);enabled(play,videoUri!=null&&!exporting);enabled(share,videoUri!=null&&!exporting);enabled(save,videoUri!=null&&!exporting);enabled(mode,!exporting);enabled(motion,!exporting);enabled(weather,!exporting);enabled(sound,!exporting);enabled(orientation,!exporting);enabled(command,!exporting);previewButton.setText(playing?"Ⅱ Durdur":"▶ Hareket önizle");progress.setVisibility(exporting?View.VISIBLE:View.GONE);cancel.setVisibility(exporting?View.VISIBLE:View.GONE);}
    void schedule(){handler.removeCallbacks(refresh);handler.postDelayed(refresh,160);}
    void rebuild(){if(photo==null||exporting||dead)return;ArrayList<Scene.Region> selected=mode.getSelectedItemPosition()==1?new ArrayList<>(regions):null;String words=mode.getSelectedItemPosition()==2?command.getText().toString():"";
        try{scene=new Scene(photo,selected,motion.getSelectedItemPosition(),words,weather.getSelectedItemPosition());if(mode.getSelectedItemPosition()==1&&regions.isEmpty())status.setText("Resimde hareket edecek alanı işaretleyin.");else status.setText(scene.regions.size()>0?scene.regions.size()+" hareket bölgesi hazır.":"Kamera hareketi hazır.");}
        catch(Exception|OutOfMemoryError e){scene=null;status.setText("Resim işlenemedi.");}
        canvas.invalidate();sync();
    }
    void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){toast("Fotoğraf seçici açılamadı.");}}
    void capture(){try{File f=new File(MediaFileProvider.folder(this),"capture_"+System.currentTimeMillis()+".jpg");f.createNewFile();captureUri=MediaFileProvider.uri(f);Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);i.putExtra(MediaStore.EXTRA_OUTPUT,captureUri);i.setClipData(ClipData.newUri(getContentResolver(),"Kamera",captureUri));i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,CAMERA);}catch(Exception e){toast("Kamera açılamadı.");}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK)return;if(req==PICK&&data!=null&&data.getData()!=null){Uri u=data.getData();try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}load(u);}else if(req==CAMERA&&captureUri!=null)load(captureUri);else if(req==SAVE&&data!=null&&data.getData()!=null&&videoFile!=null){Uri dest=data.getData();File f=videoFile;worker.execute(()->{try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(dest)){MediaIO.copy(in,out);runOnUiThread(()->toast("Video kaydedildi."));}catch(Exception e){runOnUiThread(()->toast("Video kaydedilemedi."));}});}}
    void load(Uri u){if(loading||exporting)return;loading=true;playing=false;sourceUri=u;status.setText("Fotoğraf açılıyor…");sync();
        worker.execute(()->{try{Bitmap b=MediaIO.decode(this,u,1400);runOnUiThread(()->{if(dead){b.recycle();return;}photo=b;regions.clear();loading=false;orientation.setSelection(b.getHeight()>b.getWidth()?1:0);rebuild();});}catch(Exception|OutOfMemoryError e){runOnUiThread(()->{loading=false;status.setText("Fotoğraf açılamadı.");sync();});}});
    }
    void createVideo(){
        if(photo==null||exporting||loading)return;if(mode.getSelectedItemPosition()==1&&regions.isEmpty()){toast("Önce hareket edecek alanı işaretleyin.");return;}
        final Bitmap input=photo;final ArrayList<Scene.Region> selected=mode.getSelectedItemPosition()==1?new ArrayList<>(regions):null;final int move=motion.getSelectedItemPosition(),env=weather.getSelectedItemPosition(),audio=sound.getSelectedItemPosition();final String words=mode.getSelectedItemPosition()==2?command.getText().toString():"";final boolean vertical=orientation.getSelectedItemPosition()==1;
        final int token=++exportToken;exporting=true;playing=false;getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);progress.setProgress(0);status.setText("Video hazırlanıyor…");sync();canvas.invalidate();
        task=worker.submit(()->{File f=new File(MediaFileProvider.folder(this),"ResimEfekt_"+System.currentTimeMillis()+".mp4");
            try{Scene snapshot=new Scene(input,selected,move,words,env);VideoEncoder.create(snapshot,f,vertical,audio,p->runOnUiThread(()->{if(!dead&&exporting&&token==exportToken){progress.setProgress(p);status.setText("Video oluşturuluyor: %"+p);}}));if(Thread.currentThread().isInterrupted())throw new CancellationException();
                Uri u=MediaIO.publish(this,f,true);runOnUiThread(()->{if(dead||token!=exportToken)return;videoFile=f;videoUri=u;finishExport("15 saniyelik sesli MP4 hazır • "+String.format(Locale.US,"%.1f",f.length()/1048576f)+" MB");toast(Build.VERSION.SDK_INT>=29?"Video galeriye kaydedildi.":"Video hazır. Kaydet ile dosya konumunu seçin.");});
            }catch(CancellationException e){f.delete();runOnUiThread(()->{if(token==exportToken)finishExport("İşlem iptal edildi.");});}
            catch(Exception|OutOfMemoryError e){f.delete();runOnUiThread(()->{if(token==exportToken)finishExport("Video oluşturulamadı. "+(e.getMessage()==null?"Cihaz kodlayıcısını veya boş alanı kontrol edin.":e.getMessage()));});}
        });
    }
    void finishExport(String message){if(dead)return;exporting=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);status.setText(message);sync();}
    void cancelExport(){exportToken++;if(task!=null)task.cancel(true);finishExport("İşlem iptal edildi.");}
    void playFile(){if(videoUri==null)return;VideoView v=new VideoView(this);LinearLayout layout=col();layout.setBackgroundColor(0xff16161d);layout.addView(v,size(-1,Math.min(450,getResources().getConfiguration().screenHeightDp*60/100)));AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Video önizleme").setView(layout).setPositiveButton("Kapat",(d,w)->v.stopPlayback()).create();dlg.setOnDismissListener(d->v.stopPlayback());dlg.show();MediaController c=new MediaController(this);c.setAnchorView(v);v.setMediaController(c);v.setVideoURI(videoUri);v.setOnPreparedListener(mp->{mp.setLooping(false);v.start();});v.setOnErrorListener((mp,w,e)->{toast("Cihaz video oynatıcısı dosyayı açamadı.");return true;});}
    void saveFile(){if(videoFile==null)return;if(Build.VERSION.SDK_INT>=29){toast("Video galeride Movies/ResimEfekt klasöründe kayıtlı.");return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("video/mp4");i.putExtra(Intent.EXTRA_TITLE,videoFile.getName());startActivityForResult(i,SAVE);}
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    class SceneView extends View{
        Paint p=new Paint(3);RectF image=new RectF();PointF down=null,now=null;SceneView(){super(AnimationActivity.this);setContentDescription("Resim ve hareket alanları");}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();c.drawColor(0xffeee9f7);if(photo==null){p.setColor(ACC);p.setTextSize(dp(16));p.setTextAlign(Paint.Align.CENTER);c.drawText("Fotoğraf çekin veya resim seçin",w/2,h/2,p);return;}
            if(playing&&scene!=null){scene.render(c,(int)w,(int)h,((SystemClock.uptimeMillis()-playStart)%15000)/1000f);postInvalidateOnAnimation();return;}
            float fit=Math.min(w/photo.getWidth(),h/photo.getHeight()),iw=photo.getWidth()*fit,ih=photo.getHeight()*fit;image.set((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2);c.drawColor(0xff242431);p.setColor(WHITE);c.drawBitmap(photo,null,image,p);
            if(mode!=null&&mode.getSelectedItemPosition()==1){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(0xffa887ff);for(Scene.Region r:regions)c.drawRect(image.left+r.box.left*image.width(),image.top+r.box.top*image.height(),image.left+r.box.right*image.width(),image.top+r.box.bottom*image.height(),p);if(down!=null&&now!=null)c.drawRect(Math.min(down.x,now.x),Math.min(down.y,now.y),Math.max(down.x,now.x),Math.max(down.y,now.y),p);p.setStyle(Paint.Style.FILL);}
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(photo==null||playing||exporting||mode.getSelectedItemPosition()!=1)return false;float x=Math.max(image.left,Math.min(image.right,e.getX())),y=Math.max(image.top,Math.min(image.bottom,e.getY()));
            if(e.getAction()==MotionEvent.ACTION_DOWN&&image.contains(e.getX(),e.getY())){getParent().requestDisallowInterceptTouchEvent(true);down=new PointF(x,y);now=new PointF(x,y);invalidate();return true;}
            if(down!=null&&e.getAction()==MotionEvent.ACTION_MOVE){now.set(x,y);invalidate();return true;}
            if(down!=null&&(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL)){if(e.getAction()==MotionEvent.ACTION_UP&&Math.abs(x-down.x)>dp(12)&&Math.abs(y-down.y)>dp(12)){RectF rect=new RectF((Math.min(x,down.x)-image.left)/image.width(),(Math.min(y,down.y)-image.top)/image.height(),(Math.max(x,down.x)-image.left)/image.width(),(Math.max(y,down.y)-image.top)/image.height());if(regions.size()>=5)toast("En fazla 5 alan.");else{boolean overlap=false;for(Scene.Region r:regions)if(RectF.intersects(r.box,rect))overlap=true;if(!overlap)regions.add(new Scene.Region(rect,motion.getSelectedItemPosition()));else toast("Alanlar üst üste gelmemeli.");}}
                down=null;now=null;getParent().requestDisallowInterceptTouchEvent(false);rebuild();return true;}return false;}
    }
}
