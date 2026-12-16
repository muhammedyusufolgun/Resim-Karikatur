package com.olgun.akillikarikatur;

import android.app.Activity;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.FaceDetector;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final int BG=0xfff6f4f1, WHITE=0xffffffff, INK=0xff222332, MUTED=0xff686776, PURPLE=0xff6a47c8, LIGHT=0xffeae4f9, BORDER=0xffe2dfeb;
    private static final int PICK=15, PREVIEW_LIMIT=1100, EXPORT_LIMIT=2560;
    private static final String[] NOTES={"Yüz vurgusu ve konturlar","Canlı renk, yumuşak çizgi","Gri tonlu eskiz","Siyah beyaz çizim","Grafik renk katmanları","Açık renk ve yumuşak doku"};
    private static final int[] THUMB={0xffefbd74,0xffa6c8dc,0xffc4c3c7,0xffd8d2c5,0xffcc99da,0xffb9d9bb};
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private final AtomicInteger generation=new AtomicInteger();
    private ScheduledFuture<?> pending;
    private Uri photo; private File legacyImage;
    private Bitmap source,result;
    private int[] originalPixels;
    private ImageEngine.Face[] faces=new ImageEngine.Face[0];
    private int style=0,strength=85,line=65;
    private boolean loading=false,processing=false,exporting=false,comparing=false,dead=false;
    private float split=.5f;
    private LinearLayout root,controls,cardRow,footer;
    private Preview preview;
    private TextView gallery,compare,save,share,status,strengthValue,lineValue,reset,description;
    private SeekBar strengthBar,lineBar;
    private TextView[] effectLabels=new TextView[6];
    private LinearLayout[] effectCards=new LinearLayout[6];
    private ProgressBar progress;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        if(state!=null){
            style=state.getInt("style",0);strength=state.getInt("strength",85);line=state.getInt("line",65);split=state.getFloat("split",.5f);comparing=state.getBoolean("compare",false);
        }
        createUi();
        if(state!=null&&state.getString("photo")!=null)load(Uri.parse(state.getString("photo")));
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);setPreviewHeight();preview.invalidate();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);if(photo!=null)b.putString("photo",photo.toString());b.putInt("style",style);b.putInt("strength",strength);b.putInt("line",line);b.putFloat("split",split);b.putBoolean("compare",comparing);
    }
    @Override protected void onDestroy(){
        dead=true;generation.incrementAndGet();worker.shutdownNow();super.onDestroy();
    }

    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int fill,float radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView txt(String s,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setIncludeFontPadding(false);return t;
    }
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private void gap(LinearLayout parent,int size){parent.addView(new View(this),lp(-1,size));}
    private void spacer(LinearLayout parent){parent.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));}
    private TextView button(String s,int fill,int color,int border){
        TextView t=txt(s,14,color,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),0,dp(14),0);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x226a47c8),bg(fill,13,border),null));t.setClickable(true);t.setFocusable(true);return t;
    }
    private void createUi(){
        root=vertical();root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
        }
        setContentView(root);root.requestApplyInsets();
        LinearLayout header=row();header.setPadding(dp(16),dp(10),dp(16),dp(12));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.app_icon);header.addView(logo,lp(45,45));
        LinearLayout titles=vertical();titles.setPadding(dp(10),0,dp(8),0);
        TextView title=txt("Resim Efekt",21,INK,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(title);gap(titles,3);titles.addView(txt("Fotoğraf stüdyosu",12,MUTED,false));
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        gallery=button("+ Fotoğraf",WHITE,PURPLE,BORDER);gallery.setContentDescription("Galeriden yeni fotoğraf seç");header.addView(gallery,lp(-2,42));gallery.setOnClickListener(v->pick());
        root.addView(header,lp(-1,-2));
        LinearLayout nav=row();nav.setPadding(dp(16),0,dp(16),dp(9));TextView a=button("Fotoğraf efektleri",LIGHT,PURPLE,0);nav.addView(a,new LinearLayout.LayoutParams(0,dp(40),1));
        TextView video=button("Canlandırma  ▶",PURPLE,WHITE,0);LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,dp(40),1);vp.setMarginStart(dp(8));nav.addView(video,vp);
        video.setOnClickListener(v->{Intent i=new Intent(this,AnimationActivity.class);if(photo!=null){i.setData(photo);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);}startActivity(i);});root.addView(nav,lp(-1,-2));
        ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);
        LinearLayout content=vertical();content.setPadding(dp(16),0,dp(16),dp(20));sc.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout previewCard=vertical();previewCard.setPadding(dp(8),dp(8),dp(8),dp(10));previewCard.setBackground(bg(WHITE,20,BORDER));
        preview=new Preview();preview.setContentDescription("Fotoğraf önizlemesi. Fotoğraf seçmek için dokunun.");previewCard.addView(preview,lp(-1,290));setPreviewHeight();
        gap(previewCard,9);
        LinearLayout bar=row();bar.setPadding(dp(4),0,dp(4),0);
        status=txt("Fotoğraf seçilmedi",12,MUTED,false);status.setMaxLines(2);bar.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        compare=button("Karşılaştır",LIGHT,PURPLE,0);compare.setTextSize(12);compare.setPadding(dp(10),0,dp(10),0);bar.addView(compare,lp(-2,34));
        compare.setOnClickListener(v->{if(result==null)return;comparing=!comparing;split=.5f;preview.invalidate();update();});
        previewCard.addView(bar,lp(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setIndeterminateTintList(ColorStateList.valueOf(PURPLE));progress.setVisibility(View.GONE);previewCard.addView(progress,lp(-1,4));
        content.addView(previewCard,lp(-1,-2));gap(content,18);

        LinearLayout effectHead=row();effectHead.addView(txt("Efektler",19,INK,true));spacer(effectHead);
        reset=txt("Sıfırla",13,PURPLE,true);reset.setPadding(dp(12),dp(10),0,dp(10));reset.setGravity(Gravity.CENTER);reset.setClickable(true);reset.setFocusable(true);
        reset.setOnClickListener(v->{style=0;strength=85;line=65;strengthBar.setProgress(strength);lineBar.setProgress(line);comparing=false;syncEffects();requestRender(0);});
        effectHead.addView(reset);content.addView(effectHead,lp(-1,-2));gap(content,5);
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);strip.setClipToPadding(false);
        cardRow=row();cardRow.setGravity(Gravity.CENTER_VERTICAL);
        for(int i=0;i<6;i++){
            final int index=i;
            LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(5),dp(5),dp(5),dp(7));
            Thumb thumb=new Thumb(i);card.addView(thumb,lp(-1,65));gap(card,6);
            TextView label=txt(ImageEngine.NAMES[i],11,INK,true);label.setGravity(Gravity.CENTER);label.setMaxLines(2);card.addView(label,lp(-1,29));
            LinearLayout.LayoutParams p=lp(92,-2);p.setMarginEnd(dp(7));cardRow.addView(card,p);
            card.setClickable(true);card.setFocusable(true);card.setContentDescription(ImageEngine.NAMES[i]+" efekti");
            card.setOnClickListener(v->{if(exporting)return;style=index;syncEffects();requestRender(0);});
            effectCards[i]=card;effectLabels[i]=label;
        }
        strip.addView(cardRow,new HorizontalScrollView.LayoutParams(-2,-2));content.addView(strip,lp(-1,-2));description=txt(NOTES[style],12,MUTED,false);gap(content,7);content.addView(description);gap(content,16);

        controls=vertical();controls.setPadding(dp(14),dp(14),dp(14),dp(9));controls.setBackground(bg(WHITE,17,BORDER));
        controls.addView(txt("İnce ayar",17,INK,true));gap(controls,13);
        strengthValue=txt(strength+"%",14,PURPLE,true);strengthBar=adjustment("Efekt gücü",strengthValue,strength,true);
        gap(controls,7);
        lineValue=txt(line+"%",14,PURPLE,true);lineBar=adjustment("Çizgi belirginliği",lineValue,line,false);
        content.addView(controls,lp(-1,-2));gap(content,11);
        TextView privacy=txt("Fotoğraflar cihazınızda işlenir. İnternet gerekmez.",11,MUTED,false);privacy.setGravity(Gravity.CENTER);content.addView(privacy,lp(-1,-2));

        footer=row();footer.setBackgroundColor(WHITE);footer.setPadding(dp(16),dp(11),dp(16),dp(11));footer.setElevation(dp(3));
        share=button("Paylaş",WHITE,PURPLE,BORDER);footer.addView(share,lp(106,48));share.setOnClickListener(v->export(true));
        save=button("Galeriye kaydet",PURPLE,WHITE,0);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,dp(48),1);sp.setMarginStart(dp(10));footer.addView(save,sp);save.setOnClickListener(v->export(false));
        root.addView(footer,lp(-1,-2));syncEffects();update();
    }
    private SeekBar adjustment(String name,TextView value,int initial,boolean isStrength){
        LinearLayout r=row();r.addView(txt(name,14,INK,true));spacer(r);r.addView(value);controls.addView(r,lp(-1,-2));
        SeekBar seek=new SeekBar(this);seek.setMax(100);seek.setProgress(initial);seek.setProgressTintList(ColorStateList.valueOf(PURPLE));seek.setThumbTintList(ColorStateList.valueOf(PURPLE));seek.setProgressBackgroundTintList(ColorStateList.valueOf(LIGHT));seek.setContentDescription(name);seek.setPadding(dp(4),0,dp(4),0);
        controls.addView(seek,lp(-1,38));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){if(isStrength)strength=p;else line=p;value.setText(p+"%");if(user)requestRender(130);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){requestRender(0);}
        });return seek;
    }
    private void setPreviewHeight(){
        if(preview==null)return;android.content.res.Configuration c=getResources().getConfiguration();
        int height=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?240:Math.max(238,Math.min(345,c.screenHeightDp*40/100));
        ViewGroup.LayoutParams p=preview.getLayoutParams();if(p!=null){p.height=dp(height);preview.setLayoutParams(p);}
    }
    private void syncEffects(){
        for(int i=0;i<6;i++){effectCards[i].setBackground(bg(i==style?LIGHT:WHITE,14,i==style?PURPLE:BORDER));effectLabels[i].setTextColor(i==style?PURPLE:INK);effectCards[i].setSelected(i==style);}
        description.setText(NOTES[style]);
    }
    private void enabled(View v,boolean yes){v.setEnabled(yes);v.setAlpha(yes?1:.43f);}
    private void update(){
        if(dead)return;boolean available=result!=null&&!loading&&!processing&&!exporting;
        enabled(save,available);enabled(share,available);enabled(compare,result!=null&&!loading&&!exporting);
        enabled(gallery,!loading&&!exporting);enabled(reset,!exporting);enabled(strengthBar,!exporting);enabled(lineBar,!exporting);
        compare.setText(comparing?"Karşılaştırmayı kapat":"Karşılaştır");
        progress.setVisibility((loading||processing||exporting)?View.VISIBLE:View.GONE);
        if(loading)status.setText("Fotoğraf açılıyor…");else if(exporting)status.setText("Yüksek çözünürlük hazırlanıyor…");else if(processing)status.setText("Efekt uygulanıyor…");
        else if(source!=null)status.setText(comparing?"Ayırıcıyı sürükleyin":ImageEngine.NAMES[style]+" • Önizleme");else status.setText("Fotoğraf seçilmedi");
        preview.invalidate();
    }
    private void pick(){
        if(exporting||loading)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){toast("Fotoğraf seçici bulunamadı.");}
    }
    @Override protected void onActivityResult(int request,int resultCode,Intent data){
        super.onActivityResult(request,resultCode,data);
        if(request==50&&resultCode==RESULT_OK&&data!=null&&legacyImage!=null){
            final File f=legacyImage;final Uri dest=data.getData();worker.execute(()->{try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(dest)){MediaIO.copy(in,out);runOnUiThread(()->toast("Görsel kaydedildi."));}catch(Exception e){runOnUiThread(()->toast("Kaydedilemedi."));}});return;
        }
        if(request==PICK&&resultCode==RESULT_OK&&data!=null&&data.getData()!=null){
            Uri u=data.getData();try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            if(photo!=null&&!photo.equals(u))try{getContentResolver().releasePersistableUriPermission(photo,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            load(u);
        }
    }
    private Bitmap decode(Uri u,int limit) throws IOException {return MediaIO.decode(this,u,limit);}
    private ImageEngine.Face[] detect(Bitmap in){
        Bitmap small=null,faceImg=null;
        try{
            float ratio=Math.min(1,600f/Math.max(in.getWidth(),in.getHeight()));int w=Math.max(2,Math.round(in.getWidth()*ratio)/2*2),h=Math.max(2,Math.round(in.getHeight()*ratio));
            small=Bitmap.createScaledBitmap(in,w,h,true);faceImg=small.copy(Bitmap.Config.RGB_565,false);
            FaceDetector detector=new FaceDetector(w,h,5);FaceDetector.Face[] found=new FaceDetector.Face[5];int count=detector.findFaces(faceImg,found);
            java.util.ArrayList<ImageEngine.Face> list=new java.util.ArrayList<>();
            for(int i=0;i<count;i++){if(found[i]==null||found[i].confidence()<.35f)continue;PointF pt=new PointF();found[i].getMidPoint(pt);
                list.add(new ImageEngine.Face(pt.x/w,pt.y/h,found[i].eyesDistance()/w));}
            return list.toArray(new ImageEngine.Face[0]);
        }catch(Exception|OutOfMemoryError e){return new ImageEngine.Face[0];}
        finally{if(faceImg!=null&&faceImg!=in&&faceImg!=small)faceImg.recycle();if(small!=null&&small!=in)small.recycle();}
    }
    private int[] pixels(Bitmap b){int[] a=new int[b.getWidth()*b.getHeight()];b.getPixels(a,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());return a;}
    private void load(Uri u){
        int token=generation.incrementAndGet();if(pending!=null)pending.cancel(false);
        photo=u;loading=true;processing=false;source=null;result=null;originalPixels=null;faces=new ImageEngine.Face[0];comparing=false;preview.setContentDescription("Fotoğraf önizlemesi");update();
        worker.execute(()->{
            try{
                Bitmap b=decode(u,PREVIEW_LIMIT);int[] a=pixels(b);ImageEngine.Face[] detected=detect(b);
                runOnUiThread(()->{if(dead||token!=generation.get()){b.recycle();return;}source=b;originalPixels=a;faces=detected;loading=false;requestRender(0);});
            }catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=generation.get())return;photo=null;loading=false;source=null;result=null;originalPixels=null;update();toast("Fotoğraf açılamadı. Başka bir görsel seçin.");});}
        });
    }
    private void requestRender(long delay){
        if(loading||source==null||originalPixels==null||exporting||dead)return;
        int token=generation.incrementAndGet();if(pending!=null)pending.cancel(false);
        final int w=source.getWidth(),h=source.getHeight(),selected=style,a=strength,b=line; final int[] input=originalPixels; final ImageEngine.Face[] f=faces;
        processing=true;update();
        pending=worker.schedule(()->{
            if(token!=generation.get())return;
            try{
                int[] filtered=ImageEngine.apply(input,w,h,selected,a/100f,b/100f,f);Bitmap bitmap=Bitmap.createBitmap(filtered,w,h,Bitmap.Config.ARGB_8888);
                runOnUiThread(()->{if(dead||generation.get()!=token){bitmap.recycle();return;}Bitmap old=result;result=bitmap;processing=false;update();if(old!=null&&old!=source)old.recycle();});
            }catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=generation.get())return;processing=false;result=null;update();toast("Efekt uygulanamadı.");});}
        },delay,TimeUnit.MILLISECONDS);
    }
    private void export(boolean doShare){
        if(photo==null||result==null||loading||processing||exporting)return;
        exporting=true;update();
        final Uri u=photo;final int mode=style,a=strength,b=line;final ImageEngine.Face[] detected=faces;
        worker.execute(()->{
            Bitmap decoded=null,output=null;Uri saved=null;
            try{
                decoded=decode(u,EXPORT_LIMIT);int w=decoded.getWidth(),h=decoded.getHeight();int[] src=pixels(decoded);decoded.recycle();decoded=null;
                int[] filtered=ImageEngine.apply(src,w,h,mode,a/100f,b/100f,detected);output=Bitmap.createBitmap(filtered,w,h,Bitmap.Config.ARGB_8888);
                File temp=new File(MediaFileProvider.folder(this),"ResimEfekt_"+System.currentTimeMillis()+".png");
                try(OutputStream out=new FileOutputStream(temp)){if(!output.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("write");}
                saved=MediaIO.publish(this,temp,false);final Uri done=saved;
                if(Build.VERSION.SDK_INT>=29)temp.delete();
                runOnUiThread(()->{if(dead)return;exporting=false;update();
                    if(doShare){try{MediaIO.share(this,done,"image/png");}catch(Exception e){toast("Paylaşılacak uygulama bulunamadı.");}}
                    else if(Build.VERSION.SDK_INT<29){legacyImage=temp;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,temp.getName());startActivityForResult(i,50);}
                    else toast("Galeriye kaydedildi: "+w+" × "+h);
                });
            }catch(Exception|OutOfMemoryError e){if(saved!=null)try{getContentResolver().delete(saved,null,null);}catch(Exception ignored){}
                runOnUiThread(()->{if(dead)return;exporting=false;update();toast("Görsel kaydedilemedi. Yeterli boş alan olduğundan emin olun.");});
            }finally{if(decoded!=null)decoded.recycle();if(output!=null)output.recycle();}
        });
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}

    private class Preview extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG); final RectF image=new RectF();
        Preview(){super(MainActivity.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);setClickable(true);setFocusable(true);}
        private void text(Canvas c,String s,float x,float y,float size,int color,boolean bold){p.setColor(color);p.setTextSize(dp(size));p.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight();if(w==0||h==0)return;
            Path path=new Path();path.addRoundRect(new RectF(0,0,w,h),dp(14),dp(14),Path.Direction.CW);c.save();c.clipPath(path);c.drawColor(0xffede8f5);
            if(source==null){
                p.setColor(0xffe2d9f6);c.drawCircle(w*.5f,h*.35f,dp(57),p);
                Drawable icon=getResources().getDrawable(R.drawable.app_icon,getTheme());int sz=dp(82),left=(int)(w/2-sz/2),top=(int)(h*.35f-sz/2);icon.setBounds(left,top,left+sz,top+sz);icon.draw(c);
                text(c,"Fotoğrafını dönüştür",w/2,h*.62f,20,INK,true);
                text(c,"Galeriden bir fotoğraf seç",w/2,h*.62f+dp(24),13,MUTED,false);
                p.setColor(PURPLE);RectF b=new RectF(w/2-dp(72),h*.62f+dp(37),w/2+dp(72),h*.62f+dp(75));c.drawRoundRect(b,dp(12),dp(12),p);
                text(c,"Fotoğraf seç",w/2,b.centerY()+dp(5),14,WHITE,true);
            }else{
                Bitmap b=result==null?source:result;float scale=Math.min(w/b.getWidth(),h/b.getHeight());float iw=b.getWidth()*scale,ih=b.getHeight()*scale;image.set((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2);
                c.drawColor(0xff252330);p.setColor(WHITE);c.drawBitmap(b,null,image,p);
                if(comparing&&result!=null){
                    float x=image.left+image.width()*split;c.save();c.clipRect(image.left,image.top,x,image.bottom);c.drawBitmap(source,null,image,p);c.restore();
                    p.setColor(WHITE);p.setStrokeWidth(dp(2));c.drawLine(x,image.top,x,image.bottom,p);c.drawCircle(x,image.centerY(),dp(16),p);
                    p.setColor(PURPLE);p.setStrokeWidth(dp(2));float cy=image.centerY();c.drawLine(x-dp(8),cy,x-dp(3),cy-dp(5),p);c.drawLine(x-dp(8),cy,x-dp(3),cy+dp(5),p);c.drawLine(x+dp(8),cy,x+dp(3),cy-dp(5),p);c.drawLine(x+dp(8),cy,x+dp(3),cy+dp(5),p);
                    pill(c,"ORİJİNAL",image.left+dp(5),image.top+dp(7));pill(c,"EFEKT",Math.max(image.left+dp(5),image.right-dp(55)),image.top+dp(7));
                }else if(result!=null)pill(c,"SONUÇ",dp(9),dp(9));
            }
            c.restore();
        }
        private void pill(Canvas c,String label,float x,float y){p.setTextSize(dp(10));p.setTypeface(Typeface.create("sans-serif-medium",0));float width=p.measureText(label)+dp(14);p.setColor(0xbb252330);c.drawRoundRect(new RectF(x,y,x+width,y+dp(23)),dp(8),dp(8),p);text(c,label,x+width/2,y+dp(15),10,WHITE,true);}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(source==null){if(e.getAction()==MotionEvent.ACTION_UP)performClick();return true;}
            if(comparing&&result!=null&&image.width()>0){
                if(e.getAction()==MotionEvent.ACTION_DOWN||e.getAction()==MotionEvent.ACTION_MOVE){getParent().requestDisallowInterceptTouchEvent(true);split=Math.max(.02f,Math.min(.98f,(e.getX()-image.left)/image.width()));invalidate();return true;}
                if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){getParent().requestDisallowInterceptTouchEvent(false);return true;}
            }return false;
        }
        @Override public boolean performClick(){super.performClick();if(source==null)pick();return true;}
    }
    private class Thumb extends View {
        final int mode;final Paint p=new Paint(3);Thumb(int mode){super(MainActivity.this);this.mode=mode;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight();c.save();Path path=new Path();path.addRoundRect(new RectF(0,0,w,h),dp(10),dp(10),Path.Direction.CW);c.clipPath(path);
            c.drawColor(THUMB[mode]);c.scale(w/82f,h/65f);
            p.setStyle(Paint.Style.FILL);p.setColor(mode==2||mode==3?0xffeeeeee:mode==5?0xfff2dfad:0xfff9d995);c.drawCircle(43,32,24,p);
            p.setColor(mode==2?0xffa8a8a8:mode==3?0xff202020:0xff383048);c.drawOval(23,9,63,51,p);
            p.setColor(mode==2||mode==3?0xfff3f3f3:mode==4?0xffffa64b:0xfffae3b8);c.drawOval(28,17,58,48,p);
            p.setColor(mode==2?0xff555555:0xff383048);p.setStrokeWidth(mode==3?2.6f:1.7f);p.setStyle(Paint.Style.STROKE);c.drawArc(31,26,39,33,190,160,false,p);c.drawArc(47,26,55,33,190,160,false,p);c.drawArc(36,33,51,43,15,148,false,p);p.setStyle(Paint.Style.FILL);
            p.setColor(mode==2||mode==3?0xffdddddd:mode==4?0xff6360c4:0xff7c60c9);c.drawRoundRect(new RectF(18,48,67,77),16,16,p);
            if(mode==2||mode==3){p.setColor(0x44555555);p.setStrokeWidth(1);for(int x=-50;x<100;x+=8)c.drawLine(x,65,x+65,0,p);}
            c.restore();
        }
    }
}
