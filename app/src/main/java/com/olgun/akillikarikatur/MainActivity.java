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
import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final int BG=StudioUi.BG, WHITE=StudioUi.WHITE, INK=StudioUi.INK, MUTED=StudioUi.MUTED, PURPLE=StudioUi.ACC, LIGHT=StudioUi.LIGHT, BORDER=StudioUi.BORDER;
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
    private int style=-1,stackMode=0;
    private static final float EFFECT_STRENGTH=.85f, LINE_STRENGTH=.65f;
    private Bitmap[] thumbnails=new Bitmap[7];
    private final Thumb[] thumbViews=new Thumb[7];
    private final ArrayList<ImageEngine.Step> steps=new ArrayList<>();
    private boolean loading=false,processing=false,exporting=false,comparing=false,dead=false;
    private float split=.5f;
    private LinearLayout root,header,nav,footer,body,previewContainer,effectGrid;
    private ScrollView settingsScroll;
    private TextView[] modes=new TextView[3];
    private TextView animateButton,photoTab,removePhotoIcon,subtitle;
    private LinearLayout titles;
    private Preview preview;
    private TextView gallery,compare,save,share,status,reset,description;
    private TextView[] effectLabels=new TextView[7];
    private LinearLayout[] effectCards=new LinearLayout[7];
    private ProgressBar progress;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        if(state!=null){
            style=state.getInt("style",-1);stackMode=state.getInt("stackMode",0);int[] ids=state.getIntArray("stepIds");
            if(ids!=null)for(int id:ids)if(id>=0&&id<6)steps.add(fixedStep(id));
            if(steps.isEmpty())style=-1;else if(stepIndex(style)<0)style=steps.get(steps.size()-1).style;
            split=state.getFloat("split",.5f);comparing=state.getBoolean("compare",false);
        }
        createUi();
        if(state!=null&&state.getString("photo")!=null)load(Uri.parse(state.getString("photo")));
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);layoutEditor();preview.invalidate();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);if(photo!=null)b.putString("photo",photo.toString());b.putInt("style",style);b.putInt("stackMode",stackMode);int[] ids=new int[steps.size()];for(int i=0;i<ids.length;i++)ids[i]=steps.get(i).style;b.putIntArray("stepIds",ids);b.putFloat("split",split);b.putBoolean("compare",comparing);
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
        TextView t=txt(s,13,color,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(4),dp(8),dp(4));t.setMaxLines(2);
        t.setBackground(StudioUi.ripple(this,fill,border,12));t.setClickable(true);t.setFocusable(true);return t;
    }
    private void createUi(){
        root=vertical();root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
        }
        setContentView(root);root.requestApplyInsets();
        header=row();header.setPadding(dp(14),dp(8),dp(14),dp(8));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.app_icon);header.addView(logo,lp(42,42));logo.setOnClickListener(v->clearPhoto());
        titles=vertical();titles.setGravity(Gravity.CENTER_VERTICAL);titles.setPadding(dp(9),0,dp(6),0);
        TextView title=txt("Resim Efekt",20,INK,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(title);subtitle=txt("Fotoğraf stüdyosu",11,MUTED,false);titles.addView(subtitle);titles.setClickable(true);titles.setFocusable(true);titles.setBackground(StudioUi.ripple(this,BG,0,10));titles.setOnClickListener(v->clearPhoto());
        header.addView(titles,new LinearLayout.LayoutParams(0,dp(48),1));
        removePhotoIcon=button("×",LIGHT,PURPLE,0);removePhotoIcon.setTextSize(24);removePhotoIcon.setContentDescription("Eklenen fotoğrafı kaldır");header.addView(removePhotoIcon,lp(38,40));removePhotoIcon.setOnClickListener(v->clearPhoto());
        gallery=button("+ Fotoğraf",PURPLE,WHITE,0);gallery.setContentDescription("Galeriden yeni fotoğraf seç");LinearLayout.LayoutParams gl=lp(-2,44);gl.setMarginStart(dp(6));header.addView(gallery,gl);gallery.setOnClickListener(v->pick());
        root.addView(header,lp(-1,-2));
        nav=row();nav.setPadding(dp(14),0,dp(14),dp(8));photoTab=button("Fotoğraf efektleri",PURPLE,WHITE,0);photoTab.setSelected(true);nav.addView(photoTab,new LinearLayout.LayoutParams(0,dp(44),1));
        photoTab.setOnClickListener(v->{StudioUi.selected(photoTab,true);StudioUi.selected(animateButton,false);});
        TextView video=button("Canlandırma",WHITE,INK,BORDER);animateButton=video;LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,dp(44),1);vp.setMarginStart(dp(7));nav.addView(video,vp);
        video.setOnClickListener(v->openAnimation());root.addView(nav,lp(-1,-2));
        ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);
        LinearLayout content=vertical();content.setPadding(dp(16),0,dp(16),dp(20));sc.addView(content,new ScrollView.LayoutParams(-1,-2));settingsScroll=sc;

        LinearLayout previewCard=vertical();previewCard.setPadding(dp(8),dp(8),dp(8),dp(10));previewCard.setBackground(bg(WHITE,18,BORDER));
        preview=new Preview();preview.setContentDescription("Fotoğraf önizlemesi. Fotoğraf seçmek için dokunun.");previewCard.addView(preview,lp(-1,290));setPreviewHeight();
        gap(previewCard,9);
        LinearLayout bar=row();bar.setPadding(dp(4),0,dp(4),0);
        status=txt("Fotoğraf seçilmedi",12,MUTED,false);status.setMaxLines(2);bar.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        compare=button("Karşılaştır",LIGHT,PURPLE,0);compare.setTextSize(12);compare.setPadding(dp(10),0,dp(10),0);bar.addView(compare,lp(-2,34));
        compare.setOnClickListener(v->{if(result==null)return;comparing=!comparing;split=.5f;preview.invalidate();update();});
        previewCard.addView(bar,lp(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setIndeterminateTintList(ColorStateList.valueOf(PURPLE));progress.setVisibility(View.GONE);previewCard.addView(progress,lp(-1,4));
        previewContainer=previewCard;body=vertical();body.addView(previewCard);body.addView(sc);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));layoutEditor();gap(content,8);

        LinearLayout effectHead=row();effectHead.addView(txt("Efektler",19,INK,true));spacer(effectHead);
        reset=txt("Sıfırla",13,PURPLE,true);reset.setPadding(dp(12),dp(10),0,dp(10));reset.setGravity(Gravity.CENTER);reset.setClickable(true);reset.setFocusable(true);
        reset.setOnClickListener(v->{clearEffects();});
        effectHead.addView(reset);content.addView(effectHead,lp(-1,-2));gap(content,5);
        LinearLayout modeRow=row();String[] modeNames={"Tek","Sıralı","Toplu"};for(int j=0;j<3;j++){final int m=j;TextView t=button(modeNames[j],WHITE,PURPLE,BORDER);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(38),1);if(j>0)p.setMarginStart(dp(6));modeRow.addView(t,p);modes[j]=t;t.setOnClickListener(v->{if(exporting)return;stackMode=m;if(m==0&&steps.size()>1){ImageEngine.Step last=steps.get(steps.size()-1);steps.clear();steps.add(last);style=last.style;}syncEffects();requestRender(0);});}content.addView(modeRow,lp(-1,-2));gap(content,8);
        effectGrid=vertical();content.addView(effectGrid,lp(-1,-2));
        LinearLayout cardRow=null;
        for(int i=0;i<8;i++){
            if(i%4==0){cardRow=row();effectGrid.addView(cardRow,lp(-1,-2));}
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);if(i%4>0)p.setMarginStart(dp(6));p.bottomMargin=dp(6);
            if(i==7){cardRow.addView(new View(this),p);continue;}
            final int index=i-1;
            LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(4),dp(4),dp(4),dp(3));
            Thumb thumb=new Thumb(index);thumbViews[i]=thumb;card.addView(thumb,lp(-1,57));gap(card,3);
            TextView label=txt(index<0?"Yok":ImageEngine.NAMES[index],11,INK,true);label.setGravity(Gravity.CENTER);label.setMaxLines(2);card.addView(label,lp(-1,30));
            cardRow.addView(card,p);card.setClickable(true);card.setFocusable(true);card.setContentDescription(index<0?"Yok: Orijinal fotoğraf":ImageEngine.NAMES[index]+" efekti");
            card.setOnClickListener(v->{if(!exporting)selectEffect(index);});effectCards[i]=card;effectLabels[i]=label;
        }
        description=txt("",12,MUTED,false);content.addView(description);gap(content,4);
        footer=row();footer.setBackgroundColor(WHITE);footer.setPadding(dp(16),dp(11),dp(16),dp(11));footer.setElevation(dp(3));
        share=button("Paylaş",WHITE,PURPLE,BORDER);footer.addView(share,lp(106,48));share.setOnClickListener(v->export(true));
        save=button("Galeriye kaydet",PURPLE,WHITE,0);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,dp(48),1);sp.setMarginStart(dp(10));footer.addView(save,sp);save.setOnClickListener(v->export(false));
        root.addView(footer,lp(-1,-2));syncEffects();update();
    }
    private void layoutEditor(){if(body==null||previewContainer==null||settingsScroll==null)return;boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(nav!=null&&header!=null){if(wide&&nav.getParent()!=header){((ViewGroup)nav.getParent()).removeView(nav);nav.setPadding(dp(8),0,0,0);header.addView(nav,new LinearLayout.LayoutParams(0,-2,1.8f));}else if(!wide&&nav.getParent()!=root){((ViewGroup)nav.getParent()).removeView(nav);nav.setPadding(dp(14),0,dp(14),dp(8));root.addView(nav,1,lp(-1,-2));}subtitle.setVisibility(wide?View.GONE:View.VISIBLE);}

        LinearLayout.LayoutParams a=wide?new LinearLayout.LayoutParams(0,-1,1):lp(-1,-2);a.setMargins(dp(12),0,wide?dp(4):dp(12),dp(6));previewContainer.setLayoutParams(a);settingsScroll.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));setPreviewHeight();}
    private void setPreviewHeight(){
        if(preview==null)return;android.content.res.Configuration c=getResources().getConfiguration();
        int height=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?Math.max(105,c.screenHeightDp/3):Math.max(175,Math.min(340,c.screenHeightDp*38/100));
        ViewGroup.LayoutParams p=preview.getLayoutParams();if(p!=null){p.height=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?0:dp(height);if(p instanceof LinearLayout.LayoutParams)((LinearLayout.LayoutParams)p).weight=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?1:0;preview.setLayoutParams(p);}
    }
    private int stepIndex(int id){for(int i=0;i<steps.size();i++)if(steps.get(i).style==id)return i;return -1;}
    private static ImageEngine.Step fixedStep(int id){return new ImageEngine.Step(id,EFFECT_STRENGTH,LINE_STRENGTH);}
    private void clearEffects(){steps.clear();style=-1;comparing=false;syncEffects();requestRender(0);}
    private void clearPhoto(){
        if(exporting){toast("Devam eden kaydetme işleminin bitmesini bekleyin.");return;}
        if(photo==null&&source==null&&!loading)return;
        generation.incrementAndGet();if(pending!=null)pending.cancel(false);loading=false;processing=false;
        Bitmap oldSource=source,oldResult=result;photo=null;source=null;result=null;originalPixels=null;faces=new ImageEngine.Face[0];steps.clear();style=-1;stackMode=0;comparing=false;split=.5f;
        recycleThumbs(thumbnails);thumbnails=new Bitmap[7];
        if(oldResult!=null&&oldResult!=oldSource&&!oldResult.isRecycled())oldResult.recycle();if(oldSource!=null&&!oldSource.isRecycled())oldSource.recycle();
        syncEffects();update();toast("Fotoğraf kaldırıldı.");
    }
    private void selectEffect(int index){
        if(index<0){clearEffects();return;}
        int i=stepIndex(index);
        if(stackMode==0){if(i<0){steps.clear();steps.add(fixedStep(index));}style=index;}
        else if(i>=0){steps.remove(i);style=steps.isEmpty()?-1:steps.get(steps.size()-1).style;}
        else{ImageEngine.Step st=fixedStep(index);steps.add(st);style=index;}
        comparing=false;syncEffects();requestRender(0);
    }
    private void syncEffects(){
        for(int i=0;i<7;i++){int id=i-1,n=stepIndex(id);boolean selected=id<0?steps.isEmpty():n>=0;
            effectCards[i].setBackground(StudioUi.ripple(this,selected?LIGHT:WHITE,selected?PURPLE:BORDER,13));effectLabels[i].setTextColor(selected?PURPLE:INK);
            String name=id<0?"Yok":ImageEngine.NAMES[id];effectLabels[i].setText(selected?(stackMode==1&&n>=0?(n+1)+". ":"✓ ")+name:name);effectCards[i].setSelected(selected);thumbViews[i].invalidate();}
        for(int i=0;i<3;i++)StudioUi.selected(modes[i],i==stackMode);
        description.setText(steps.isEmpty()?"Orijinal görüntü":stackMode==0?NOTES[style]:stackMode==1?steps.size()+" efekt, seçim sırasıyla uygulanır.":steps.size()+" efekt, birlikte uygulanır.");
    }
    private void openAnimation(){
        if(exporting||loading||processing)return;Intent i=new Intent(this,AnimationActivity.class);
        if(photo==null){startActivity(i);return;}
        if(steps.isEmpty()||result==null){i.setData(photo);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);return;}
        final Bitmap image=result;exporting=true;update();worker.execute(()->{try{File f=new File(MediaFileProvider.folder(this),"anim_"+System.currentTimeMillis()+".png");try(OutputStream out=new FileOutputStream(f)){if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("write");}Uri u=MediaFileProvider.uri(f);runOnUiThread(()->{if(dead)return;exporting=false;update();i.setData(u);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);});}catch(Exception e){runOnUiThread(()->{exporting=false;update();toast("Canlandırma resmi hazırlanamadı.");});}});
    }
    private void enabled(View v,boolean yes){v.setEnabled(yes);v.setAlpha(yes?1:.43f);}
    private void update(){
        if(dead)return;boolean available=result!=null&&!loading&&!processing&&!exporting;
        enabled(save,available);enabled(share,available);enabled(compare,result!=null&&!loading&&!exporting);
        enabled(gallery,!loading&&!exporting);enabled(animateButton,!loading&&!exporting&&!processing);enabled(reset,!exporting);enabled(removePhotoIcon,!exporting&&(photo!=null||loading));removePhotoIcon.setVisibility(photo!=null||loading?View.VISIBLE:View.GONE);titles.setContentDescription(photo!=null?"Resim Efekt. Eklenen fotoğrafı kaldır.":"Resim Efekt");
        compare.setText(comparing?"Karşılaştırmayı kapat":"Karşılaştır");
        progress.setVisibility((loading||processing||exporting)?View.VISIBLE:View.GONE);
        if(loading)status.setText("Fotoğraf açılıyor…");else if(exporting)status.setText("Yüksek çözünürlük hazırlanıyor…");else if(processing)status.setText("Efekt uygulanıyor…");
        else if(source!=null)status.setText(comparing?"Ayırıcıyı sürükleyin":(steps.isEmpty()?"Orijinal":steps.size()>1?steps.size()+" efekt":ImageEngine.NAMES[style])+" • Önizleme");else status.setText("Fotoğraf seçilmedi");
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
            steps.clear();style=-1;comparing=false;syncEffects();load(u);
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
    private Bitmap[] createThumbs(Bitmap source,ImageEngine.Face[] detected){
        Bitmap[] output=new Bitmap[7];Bitmap small=null;
        try{float r=Math.min(1f,150f/Math.max(source.getWidth(),source.getHeight()));int w=Math.max(1,Math.round(source.getWidth()*r)),h=Math.max(1,Math.round(source.getHeight()*r));
            small=Bitmap.createScaledBitmap(source,w,h,true);int[] px=pixels(small);
            output[0]=Bitmap.createBitmap(px,w,h,Bitmap.Config.ARGB_8888);
            for(int j=0;j<6;j++)output[j+1]=Bitmap.createBitmap(ImageEngine.apply(px,w,h,j,EFFECT_STRENGTH,LINE_STRENGTH,detected),w,h,Bitmap.Config.ARGB_8888);
        }catch(Exception|OutOfMemoryError e){recycleThumbs(output);return new Bitmap[7];}finally{if(small!=null&&small!=source)small.recycle();}
        return output;
    }
    private void recycleThumbs(Bitmap[] images){for(Bitmap b:images)if(b!=null&&!b.isRecycled())b.recycle();}
    private void load(Uri u){
        int token=generation.incrementAndGet();if(pending!=null)pending.cancel(false);
        photo=u;loading=true;processing=false;Bitmap oldSource=source,oldResult=result;source=null;result=null;recycleThumbs(thumbnails);thumbnails=new Bitmap[7];if(oldResult!=null&&oldResult!=oldSource)oldResult.recycle();if(oldSource!=null)oldSource.recycle();for(Thumb t:thumbViews)t.invalidate();originalPixels=null;faces=new ImageEngine.Face[0];comparing=false;preview.setContentDescription("Fotoğraf önizlemesi");update();
        worker.execute(()->{
            try{
                Bitmap b=decode(u,PREVIEW_LIMIT);int[] a=pixels(b);ImageEngine.Face[] detected=detect(b);Bitmap[] thumbs=createThumbs(b,detected);
                runOnUiThread(()->{if(dead||token!=generation.get()){b.recycle();recycleThumbs(thumbs);return;}source=b;originalPixels=a;faces=detected;thumbnails=thumbs;for(Thumb t:thumbViews)t.invalidate();loading=false;requestRender(0);});
            }catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=generation.get())return;photo=null;loading=false;source=null;result=null;originalPixels=null;update();toast("Fotoğraf açılamadı. Başka bir görsel seçin.");});}
        });
    }
    private void requestRender(long delay){
        if(loading||source==null||originalPixels==null||exporting||dead)return;
        int token=generation.incrementAndGet();if(pending!=null)pending.cancel(false);
        if(steps.isEmpty()){Bitmap old=result;result=source;processing=false;update();if(old!=null&&old!=source)old.recycle();return;}
        final int w=source.getWidth(),h=source.getHeight(),mode=stackMode;final ImageEngine.Step[] selected=steps.toArray(new ImageEngine.Step[0]); final int[] input=originalPixels; final ImageEngine.Face[] f=faces;
        processing=true;update();
        pending=worker.schedule(()->{
            if(token!=generation.get())return;
            try{
                int[] filtered=ImageEngine.applyStack(input,w,h,selected,mode,f);Bitmap bitmap=Bitmap.createBitmap(filtered,w,h,Bitmap.Config.ARGB_8888);
                runOnUiThread(()->{if(dead||generation.get()!=token){bitmap.recycle();return;}Bitmap old=result;result=bitmap;processing=false;update();if(old!=null&&old!=source)old.recycle();});
            }catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=generation.get())return;processing=false;result=null;update();toast("Efekt uygulanamadı.");});}
        },delay,TimeUnit.MILLISECONDS);
    }
    private void export(boolean doShare){
        if(photo==null||result==null||loading||processing||exporting)return;
        exporting=true;update();
        final Uri u=photo;final int mode=stackMode;final ImageEngine.Step[] selected=steps.toArray(new ImageEngine.Step[0]);final ImageEngine.Face[] detected=faces;
        worker.execute(()->{
            Bitmap decoded=null,output=null;Uri saved=null;
            try{
                decoded=decode(u,EXPORT_LIMIT);int w=decoded.getWidth(),h=decoded.getHeight();int[] src=pixels(decoded);decoded.recycle();decoded=null;
                int[] filtered=ImageEngine.applyStack(src,w,h,selected,mode,detected);output=Bitmap.createBitmap(filtered,w,h,Bitmap.Config.ARGB_8888);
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
            Path path=new Path();path.addRoundRect(new RectF(0,0,w,h),dp(14),dp(14),Path.Direction.CW);c.save();c.clipPath(path);c.drawColor(LIGHT);
            if(source==null){
                StudioUi.empty(c,p,MainActivity.this,w,h,"Fotoğraf seçmek için dokunun");
            }else{
                Bitmap b=result==null?source:result;float scale=Math.min(w/b.getWidth(),h/b.getHeight());float iw=b.getWidth()*scale,ih=b.getHeight()*scale;image.set((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2);
                c.drawColor(StudioUi.CANVAS);p.setColor(WHITE);c.drawBitmap(b,null,image,p);
                if(comparing&&result!=null){
                    float x=image.left+image.width()*split;c.save();c.clipRect(image.left,image.top,x,image.bottom);c.drawBitmap(source,null,image,p);c.restore();
                    p.setColor(WHITE);p.setStrokeWidth(dp(2));c.drawLine(x,image.top,x,image.bottom,p);c.drawCircle(x,image.centerY(),dp(16),p);
                    p.setColor(PURPLE);p.setStrokeWidth(dp(2));float cy=image.centerY();c.drawLine(x-dp(8),cy,x-dp(3),cy-dp(5),p);c.drawLine(x-dp(8),cy,x-dp(3),cy+dp(5),p);c.drawLine(x+dp(8),cy,x+dp(3),cy-dp(5),p);c.drawLine(x+dp(8),cy,x+dp(3),cy+dp(5),p);
                    pill(c,"ORİJİNAL",image.left+dp(5),image.top+dp(7));pill(c,"EFEKT",Math.max(image.left+dp(5),image.right-dp(55)),image.top+dp(7));
                }else if(result!=null)pill(c,steps.isEmpty()?"ORİJİNAL":"SONUÇ",dp(9),dp(9));
            }
            c.restore();
        }
        private void pill(Canvas c,String label,float x,float y){p.setTextSize(dp(10));p.setTypeface(Typeface.create("sans-serif-medium",0));float width=p.measureText(label)+dp(14);p.setColor(0xbb182438);c.drawRoundRect(new RectF(x,y,x+width,y+dp(23)),dp(8),dp(8),p);text(c,label,x+width/2,y+dp(15),10,WHITE,true);}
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
            Bitmap custom=thumbnails[mode+1];if(custom!=null&&!custom.isRecycled()){p.setColor(WHITE);p.setFilterBitmap(true);float z=Math.max(w/custom.getWidth(),h/custom.getHeight());float bw=custom.getWidth()*z,bh=custom.getHeight()*z;c.drawBitmap(custom,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),p);c.restore();return;}
            if(mode<0){c.drawColor(0xffe9eef6);p.setColor(0xff739bc3);c.drawRoundRect(new RectF(w*.12f,h*.14f,w*.88f,h*.86f),dp(5),dp(5),p);p.setColor(0xffffd178);c.drawCircle(w*.71f,h*.32f,w*.08f,p);p.setColor(0xff327a68);Path m=new Path();m.moveTo(w*.12f,h*.78f);m.lineTo(w*.39f,h*.40f);m.lineTo(w*.58f,h*.62f);m.lineTo(w*.75f,h*.44f);m.lineTo(w*.88f,h*.78f);m.close();c.drawPath(m,p);c.restore();return;}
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
