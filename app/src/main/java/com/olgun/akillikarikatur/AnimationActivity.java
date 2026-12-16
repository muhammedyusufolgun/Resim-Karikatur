package com.olgun.akillikarikatur;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class AnimationActivity extends Activity {
    final int BG=StudioUi.BG,INK=StudioUi.INK,MUTED=StudioUi.MUTED,ACC=StudioUi.ACC,WHITE=StudioUi.WHITE,LIGHT=StudioUi.LIGHT,BORDER=StudioUi.BORDER;
    static final int PICK=31,CAMERA=32,SAVE=33,PICK_MUSIC=34,PICK_EFFECT=35,PICK_OVERLAY=36;
    LinearLayout root,options,manualTools,dual,editorWrap,moveGrid,envGrid,body,previewFrame,headBar,importBar,footerBar,navBar,entryControls,methodsBar,outputBar,exportRow;
    LinearLayout titles;TextView subtitle,removePhotoIcon,spec;
    ScrollView settingsScroll;
    LinearLayout movementSection,visualSection,audioSection,sectionTabs;
    TextView musicPick,fxPick,overlayPick,musicName,fxName,overlayName,musicRemove,fxRemove,overlayRemove;
    final TextView[] tabs=new TextView[3];int activeTab=0,mediaBusy=0;float volume=.85f;int opacity=128;
    short[] customMusic,customEffect;Bitmap customOverlay;Uri musicUri,effectUri,overlayUri;
    String musicTitle="",effectTitle="",overlayTitle="";
    TextView gallery,camera,generate,play,share,save,previewButton,clear,status,modeHelp,cancel,regionInfo,audioButton,remove,full;
    final TextView[] methodButtons=new TextView[2],compositionButtons=new TextView[3],shapeButtons=new TextView[3];
    final TextView[] movesButtons=new TextView[MotionPlan.MOTIONS.length],weatherButtons=new TextView[MotionPlan.WEATHER.length];
    Spinner sound,orientation; ProgressBar progress; LiveView live,dialogLive; EditorView editor,dialogEditor;
    Uri sourceUri,videoUri,captureUri;File videoFile;Bitmap photo;Scene scene;boolean loading,exporting,playing=true,dead,previewBusy,audioEnabled;
    int method=0,composition=0,shape=0,selectedRegion=-1,exportToken=0;
    final ArrayList<Scene.Region> regions=new ArrayList<>();final ArrayList<Integer> moves=new ArrayList<>(),weather=new ArrayList<>();
    final ExecutorService worker=Executors.newSingleThreadExecutor(),audioWorker=Executors.newSingleThreadExecutor();
    final ScheduledExecutorService previewWorker=Executors.newSingleThreadScheduledExecutor();Future<?> task;ScheduledFuture<?> pending;
    final AtomicInteger previewGeneration=new AtomicInteger(),audioGeneration=new AtomicInteger(),loadGeneration=new AtomicInteger();
    final Handler handler=new Handler(Looper.getMainLooper());long playStart;AudioTrack audioTrack;
    Bundle restoring;
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(WHITE);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);restoring=state;
        if(state!=null){activeTab=state.getInt("tab");volume=state.getFloat("volume",.85f);opacity=state.getInt("opacity",128);method=state.getInt("method",0)==1?1:0;composition=state.getInt("composition",0);shape=state.getInt("shape");selectedRegion=state.getInt("selected",-1);int[] ms=state.getIntArray("moves"),ws=state.getIntArray("weather");if(ms!=null)for(int m:ms)moves.add(m);if(ws!=null)for(int m:ws)weather.add(m);}
        createUi();
        if(state!=null){String s=state.getString("source"),cap=state.getString("capture");if(cap!=null)captureUri=Uri.parse(cap);if(s!=null)load(Uri.parse(s));}
        else if(getIntent().getData()!=null)load(getIntent().getData());
        if(state!=null){String m=state.getString("musicUri"),e=state.getString("effectUri"),o=state.getString("overlayUri");if(m!=null)importMedia(PICK_MUSIC,Uri.parse(m),false);if(e!=null)importMedia(PICK_EFFECT,Uri.parse(e),false);if(o!=null)importMedia(PICK_OVERLAY,Uri.parse(o),false);}
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("tab",activeTab);b.putFloat("volume",volume);b.putInt("opacity",opacity);if(musicUri!=null)b.putString("musicUri",musicUri.toString());if(effectUri!=null)b.putString("effectUri",effectUri.toString());if(overlayUri!=null)b.putString("overlayUri",overlayUri.toString());if(sourceUri!=null)b.putString("source",sourceUri.toString());if(captureUri!=null)b.putString("capture",captureUri.toString());b.putInt("method",method);b.putInt("composition",composition);b.putInt("shape",shape);b.putInt("selected",selectedRegion);b.putIntArray("moves",MotionPlan.array(moves));b.putIntArray("weather",MotionPlan.array(weather));b.putInt("sound",sound.getSelectedItemPosition());b.putInt("orientation",orientation.getSelectedItemPosition());ArrayList<Bundle> list=new ArrayList<>();for(Scene.Region r:regions){Bundle item=new Bundle();item.putFloatArray("box",new float[]{r.box.left,r.box.top,r.box.right,r.box.bottom});item.putFloatArray("path",r.polygon);item.putIntArray("moves",r.moves);item.putBoolean("square",r.square);list.add(item);}b.putParcelableArrayList("regions",list);}
    @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);layoutBody();invalidateViews();}
    @Override protected void onPause(){super.onPause();audioEnabled=false;stopAudio();if(audioButton!=null)sync();}
    @Override protected void onDestroy(){dead=true;loadGeneration.incrementAndGet();previewGeneration.incrementAndGet();audioGeneration.incrementAndGet();handler.removeCallbacksAndMessages(null);worker.shutdownNow();previewWorker.shutdownNow();audioWorker.shutdownNow();stopAudio();if(scene!=null){scene.release();scene=null;}super.onDestroy();}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    LinearLayout.LayoutParams size(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    GradientDrawable bg(int fill,int border,int r){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(r));if(border!=0)d.setStroke(dp(1),border);return d;}
    TextView text(String s,int font,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(font);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));t.setIncludeFontPadding(false);return t;}
    TextView button(String s,boolean primary){TextView t=text(s,14,primary?WHITE:INK,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(6),dp(4),dp(6),dp(4));t.setMaxLines(2);t.setBackground(StudioUi.ripple(this,primary?ACC:WHITE,primary?0:BORDER,12));t.setClickable(true);t.setFocusable(true);return t;}
    void selectStyle(TextView b,boolean selected){StudioUi.selected(b,selected);}
    void addWeighted(LinearLayout r,View v,int margin,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);p.setMarginStart(dp(margin));r.addView(v,p);}
    void gap(LinearLayout v,int h){v.addView(new View(this),size(-1,h));}
    void label(LinearLayout p,String s){p.addView(text(s,13,INK,true));}
    Spinner spinner(LinearLayout p,String title,String[] values){label(p,title);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);s.setAdapter(a);s.setBackground(bg(LIGHT,0,10));s.setPadding(dp(10),0,dp(8),0);p.addView(s,size(-1,44));gap(p,7);return s;}
    void createUi(){
        root=col();root.setBackgroundColor(BG);setContentView(root);
        if(Build.VERSION.SDK_INT>=30){root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(in.left,in.top,in.right,in.bottom);return i;});root.requestApplyInsets();}
        headBar=row();headBar.setPadding(dp(14),dp(8),dp(14),dp(8));
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.app_icon);headBar.addView(icon,size(42,42));icon.setOnClickListener(v->clearPhoto());
        titles=col();titles.setGravity(Gravity.CENTER_VERTICAL);titles.setPadding(dp(9),0,dp(5),0);titles.addView(text("Resim Efekt",20,INK,true));subtitle=text("Canlandırma · 10 sn",11,MUTED,false);titles.addView(subtitle);titles.setBackground(StudioUi.ripple(this,BG,0,10));titles.setFocusable(true);titles.setClickable(true);titles.setOnClickListener(v->clearPhoto());headBar.addView(titles,new LinearLayout.LayoutParams(0,dp(48),1));
        removePhotoIcon=button("×",false);removePhotoIcon.setTextSize(24);removePhotoIcon.setContentDescription("Eklenen fotoğrafı kaldır");headBar.addView(removePhotoIcon,size(38,40));removePhotoIcon.setOnClickListener(v->clearPhoto());root.addView(headBar);
        navBar=row();navBar.setPadding(dp(14),0,dp(14),dp(8));TextView still=button("Fotoğraf efektleri",false),animate=button("Canlandırma",true);addWeighted(navBar,still,0,44);addWeighted(navBar,animate,7,44);selectStyle(still,false);selectStyle(animate,true);still.setOnClickListener(v->returnToPhotos());root.addView(navBar);
        entryControls=col();root.addView(entryControls);
        LinearLayout imports=row();importBar=imports;imports.setPadding(dp(14),0,dp(14),dp(6));gallery=button("+ Fotoğraf",false);camera=button("Kamera",false);gallery.setTextSize(12);camera.setTextSize(12);addWeighted(imports,gallery,0,44);addWeighted(imports,camera,5,44);entryControls.addView(imports,size(-1,-2));gallery.setOnClickListener(v->pick());camera.setOnClickListener(v->capture());
        LinearLayout methods=row();methodsBar=methods;methods.setPadding(dp(14),0,dp(14),dp(6));String[] methodNames={"Otomatik","Manuel"};for(int i=0;i<methodButtons.length;i++){final int m=i;methodButtons[i]=button(methodNames[i],i==method);methodButtons[i].setTextSize(12);addWeighted(methods,methodButtons[i],i==0?0:5,44);methodButtons[i].setOnClickListener(v->{if(exporting)return;method=m;activeTab=0;if(method==1&&selectedRegion>=0&&selectedRegion<regions.size())loadRegionMoves();sync();schedule(0);});}entryControls.addView(methods,size(-1,-2));
        LinearLayout frame=col();previewFrame=frame;frame.setPadding(dp(7),dp(7),dp(7),dp(7));frame.setBackground(bg(WHITE,BORDER,18));
        dual=row();dual.setGravity(Gravity.TOP);editorWrap=col();TextView edLabel=text("Alan seçimi",11,MUTED,true);edLabel.setGravity(Gravity.CENTER);editorWrap.addView(edLabel,size(-1,20));editor=new EditorView();editorWrap.addView(editor,new LinearLayout.LayoutParams(-1,0,1));LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,-1,1);ep.setMarginEnd(dp(5));dual.addView(editorWrap,ep);
        LinearLayout liveWrap=col();TextView lvLabel=text("Canlı önizleme",11,MUTED,true);lvLabel.setGravity(Gravity.CENTER);liveWrap.addView(lvLabel,size(-1,20));live=new LiveView();liveWrap.addView(live,new LinearLayout.LayoutParams(-1,0,1));dual.addView(liveWrap,new LinearLayout.LayoutParams(0,-1,1));frame.addView(dual,size(-1,210));
        LinearLayout prevrow=row();previewButton=button("Ⅱ Duraklat",false);full=button("Alan seç / düzenle",false);addWeighted(prevrow,previewButton,0,42);addWeighted(prevrow,full,6,42);gap(frame,5);frame.addView(prevrow);gap(frame,6);previewButton.setOnClickListener(v->{if(photo==null)return;playing=!playing;playStart=SystemClock.uptimeMillis();if(playing&&audioEnabled)startAudio();else stopAudio();sync();invalidateViews();});full.setOnClickListener(v->showEditor());
        body=col();body.addView(frame);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));body.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)resize();});

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);LinearLayout content=col();content.setPadding(dp(14),0,dp(14),dp(14));scroll.addView(content);settingsScroll=scroll;body.addView(scroll);
        options=col();options.setPadding(dp(11),dp(10),dp(11),dp(8));options.setBackground(bg(WHITE,BORDER,16));content.addView(options);
        sectionTabs=row();String[] tabNames={"Hareket","Ses","Görsel efekt"};for(int j=0;j<3;j++){final int k=j;tabs[j]=button(tabNames[j],j==activeTab);addWeighted(sectionTabs,tabs[j],j==0?0:6,42);tabs[j].setOnClickListener(v->{activeTab=k;settingsScroll.scrollTo(0,0);sync();});}frame.addView(sectionTabs);gap(options,2);
        movementSection=col();options.addView(movementSection);visualSection=col();options.addView(visualSection);audioSection=col();options.addView(audioSection);
        modeHelp=text("",12,MUTED,false);movementSection.addView(modeHelp,size(-1,-2));gap(movementSection,7);
        manualTools=col();movementSection.addView(manualTools);
        LinearLayout shapes=row();String[] names={"Dikdörtgen","Kare","Serbest çiz"};for(int i=0;i<3;i++){final int value=i;shapeButtons[i]=button(names[i],shape==i);shapeButtons[i].setTextSize(12);addWeighted(shapes,shapeButtons[i],i==0?0:5,38);shapeButtons[i].setOnClickListener(v->{shape=value;sync();});}manualTools.addView(shapes);gap(manualTools,6);
        regionInfo=text("",12,INK,true);manualTools.addView(regionInfo);gap(manualTools,5);
        LinearLayout deletes=row();remove=button("Seçiliyi sil",false);clear=button("Tüm alanları sil",false);addWeighted(deletes,remove,0,36);addWeighted(deletes,clear,6,36);manualTools.addView(deletes);remove.setOnClickListener(v->removeSelected());clear.setOnClickListener(v->{regions.clear();selectedRegion=-1;sync();schedule(0);invalidateViews();});gap(manualTools,8);
        label(movementSection,"Uygulama sırası");LinearLayout comps=row();String[] compNames={"Tekli","Sıralı","Toplu"};for(int i=0;i<3;i++){final int m=i;compositionButtons[i]=button(compNames[i],composition==i);addWeighted(comps,compositionButtons[i],i==0?0:5,37);compositionButtons[i].setOnClickListener(v->{composition=m;if(m==0){trim(moves);trim(weather);if(method==1&&selectedRegion>=0)updateRegionMoves();}sync();schedule(0);});}movementSection.addView(comps);gap(movementSection,7);
        label(movementSection,"Hareketler");moveGrid=col();movementSection.addView(moveGrid);makeChips(moveGrid,MotionPlan.MOTIONS,movesButtons,true);gap(movementSection,8);
        label(visualSection,"Ortam efektleri");envGrid=col();visualSection.addView(envGrid);makeChips(envGrid,MotionPlan.WEATHER,weatherButtons,false);gap(visualSection,8);
        label(visualSection,"Dışarıdan görsel efekt");overlayName=text("Dosya seçilmedi",12,MUTED,false);visualSection.addView(overlayName);
        LinearLayout visualRow=row();overlayPick=button("+ Görsel seç",true);overlayRemove=button("Kaldır",false);addWeighted(visualRow,overlayPick,0,42);addWeighted(visualRow,overlayRemove,6,42);visualSection.addView(visualRow);
        overlayPick.setOnClickListener(v->pickMedia(PICK_OVERLAY));overlayRemove.setOnClickListener(v->{customOverlay=null;overlayUri=null;overlayTitle="";sync();schedule(0);});
        label(visualSection,"Görsel saydamlığı");SeekBar alpha=new SeekBar(this);alpha.setMax(255);alpha.setProgress(opacity);visualSection.addView(alpha,size(-1,36));alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){opacity=n;if(scene!=null)scene.setOverlay(customOverlay,opacity);invalidateViews();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){schedule(0);}});
        visualSection.addView(text("PNG saydam katman, JPG veya diğer desteklenen sabit resimler.",11,MUTED,false));
        sound=spinner(audioSection,"Hazır ses",new String[]{"Yok","Müzik","Ses efekti","Müzik + ses efekti"});sound.setSelection(0);
        label(audioSection,"Dışarıdan müzik");musicName=text("Dosya seçilmedi",12,MUTED,false);audioSection.addView(musicName);
        LinearLayout musicRow=row();musicPick=button("+ Müzik seç",true);musicRemove=button("Kaldır",false);addWeighted(musicRow,musicPick,0,42);addWeighted(musicRow,musicRemove,6,42);audioSection.addView(musicRow);gap(audioSection,7);
        musicPick.setOnClickListener(v->pickMedia(PICK_MUSIC));musicRemove.setOnClickListener(v->{customMusic=null;musicUri=null;musicTitle="";sync();if(audioEnabled)startAudio();});
        label(audioSection,"Dışarıdan ses efekti");fxName=text("Dosya seçilmedi",12,MUTED,false);audioSection.addView(fxName);
        LinearLayout fxRow=row();fxPick=button("+ Ses efekti seç",true);fxRemove=button("Kaldır",false);addWeighted(fxRow,fxPick,0,42);addWeighted(fxRow,fxRemove,6,42);audioSection.addView(fxRow);
        fxPick.setOnClickListener(v->pickMedia(PICK_EFFECT));fxRemove.setOnClickListener(v->{customEffect=null;effectUri=null;effectTitle="";sync();if(audioEnabled)startAudio();});
        label(audioSection,"Eklenen seslerin seviyesi");SeekBar gain=new SeekBar(this);gain.setMax(100);gain.setProgress(Math.round(volume*100));audioSection.addView(gain,size(-1,38));gain.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){volume=n/100f;}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){if(audioEnabled)startAudio();}});
        audioButton=button("Sesi önizle",false);audioSection.addView(audioButton,size(-1,42));audioButton.setOnClickListener(v->{audioEnabled=!audioEnabled;if(audioEnabled){playing=true;playStart=SystemClock.uptimeMillis();startAudio();}else stopAudio();sync();invalidateViews();});gap(audioSection,7);
        audioSection.addView(text("Müzik kısa ise tekrarlanır; ses efekti başta bir kez oynar. Video 10 saniyedir.",11,MUTED,false));
        orientation=spinner(visualSection,"Video yönü",new String[]{"Yatay 1280 × 720","Dikey 720 × 1280"});gap(visualSection,5);
        status=text("Bir çizim veya fotoğraf seçin.",11,MUTED,false);status.setSingleLine(true);status.setEllipsize(android.text.TextUtils.TruncateAt.END);frame.addView(status,size(-1,18));progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(ACC));progress.setVisibility(View.GONE);frame.addView(progress,size(-1,5));cancel=button("Oluşturmayı iptal et",false);cancel.setVisibility(View.GONE);frame.addView(cancel,size(-1,38));cancel.setOnClickListener(v->cancelExport());
        LinearLayout footer=col();footerBar=footer;footer.setPadding(dp(14),dp(7),dp(14),dp(7));footer.setBackgroundColor(WHITE);exportRow=row();footer.addView(exportRow,size(-1,-2));spec=text("720p · 10 sn · 30 FPS · MP4",11,MUTED,true);spec.setGravity(Gravity.CENTER);exportRow.addView(spec,new LinearLayout.LayoutParams(0,dp(44),1));generate=button("MP4 oluştur",true);LinearLayout.LayoutParams g=new LinearLayout.LayoutParams(0,dp(46),1.25f);g.setMarginStart(dp(6));exportRow.addView(generate,g);generate.setOnClickListener(v->createVideo());
        LinearLayout out=row();outputBar=out;play=button("Videoyu izle",false);share=button("Paylaş",false);save=button("Kaydet",false);addWeighted(out,play,0,42);addWeighted(out,share,6,42);addWeighted(out,save,6,42);footer.addView(out);root.addView(footer);play.setOnClickListener(v->playFile());share.setOnClickListener(v->{try{MediaIO.share(this,videoUri,"video/mp4");}catch(Exception e){toast("Paylaşma uygulaması bulunamadı.");}});save.setOnClickListener(v->saveFile());
        android.widget.AdapterView.OnItemSelectedListener listener=new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int index,long id){if(p==sound&&audioEnabled)startAudio();schedule(0);}public void onNothingSelected(AdapterView<?> p){}};
        sound.setOnItemSelectedListener(listener);orientation.setOnItemSelectedListener(listener);
        if(restoring!=null){sound.setSelection(restoring.getInt("sound",0));orientation.setSelection(restoring.getInt("orientation",0));}
        layoutBody();sync();
    }
    void makeChips(LinearLayout grid,String[] names,TextView[] buttons,boolean isMove){for(int i=0;i<names.length;i+=3){LinearLayout r=row();for(int j=0;j<3;j++){int k=i+j;if(k>=names.length){addWeighted(r,new View(this),j==0?0:5,39);continue;}if(isMove){int[] order={0,16,1,8,9,10,17,18,19,20,21,2,4,13,14,6,3,5,11,7,12,15};k=order[k];}final int id=k;TextView t=button(names[k],false);t.setTextSize(12.5f);buttons[k]=t;addWeighted(r,t,j==0?0:5,44);t.setOnClickListener(v->{if(exporting)return;ArrayList<Integer> values=isMove?moves:weather;if(id==0){values.clear();}else if(values.contains(id)){values.remove(Integer.valueOf(id));}else{if(composition==0||isMove&&id==15)values.clear();if(isMove)values.remove(Integer.valueOf(15));values.add(id);}if(isMove&&method!=0&&selectedRegion>=0)updateRegionMoves();sync();schedule(0);});}grid.addView(r);gap(grid,5);}}
    void trim(ArrayList<Integer> list){if(list.size()>1){Integer last=list.get(list.size()-1);list.clear();list.add(last);}}
    void loadRegionMoves(){if(selectedRegion<0||selectedRegion>=regions.size())return;moves.clear();for(int m:regions.get(selectedRegion).moves)moves.add(m);}
    void updateRegionMoves(){if(selectedRegion>=0&&selectedRegion<regions.size())regions.set(selectedRegion,regions.get(selectedRegion).withMoves(MotionPlan.array(moves)));}
    void removeSelected(){if(exporting||selectedRegion<0||selectedRegion>=regions.size())return;regions.remove(selectedRegion);selectedRegion=Math.min(selectedRegion,regions.size()-1);loadRegionMoves();sync();schedule(0);invalidateViews();}
    void selectRegion(int i){selectedRegion=i;loadRegionMoves();sync();schedule(0);invalidateViews();}
    void addRegion(Scene.Region r){if(regions.size()>=8){toast("En fazla 8 alan seçilebilir.");return;}regions.add(r);selectRegion(regions.size()-1);schedule(0);}
    void layoutBody(){
        if(body==null||previewFrame==null||settingsScroll==null||footerBar==null)return;
        boolean wide=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(wide&&navBar.getParent()!=headBar){((ViewGroup)navBar.getParent()).removeView(navBar);navBar.setPadding(dp(8),0,0,0);headBar.addView(navBar,new LinearLayout.LayoutParams(0,-2,1.5f));}
        else if(!wide&&navBar.getParent()!=root){((ViewGroup)navBar.getParent()).removeView(navBar);navBar.setPadding(dp(14),0,dp(14),dp(8));root.addView(navBar,1,size(-1,-2));}
        subtitle.setVisibility(wide?View.GONE:View.VISIBLE);
        entryControls.setOrientation(LinearLayout.HORIZONTAL);importBar.setPadding(dp(14),0,dp(3),dp(6));methodsBar.setPadding(dp(3),0,dp(14),dp(6));importBar.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));methodsBar.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        footerBar.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);footerBar.setGravity(Gravity.CENTER_VERTICAL);
        exportRow.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-2,2):size(-1,-2));LinearLayout.LayoutParams out=wide?new LinearLayout.LayoutParams(0,dp(44),1.8f):size(-1,-2);out.setMargins(wide?dp(7):0,wide?0:dp(5),0,0);outputBar.setLayoutParams(out);
        LinearLayout.LayoutParams p=wide?new LinearLayout.LayoutParams(0,-1,1):size(-1,-2);p.setMargins(dp(12),0,wide?dp(4):dp(12),dp(6));previewFrame.setLayoutParams(p);settingsScroll.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));resize();
    }
    void resize(){if(dual==null)return;Configuration c=getResources().getConfiguration();boolean wide=c.orientation==Configuration.ORIENTATION_LANDSCAPE;LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)dual.getLayoutParams();int bodyDp=body==null||body.getHeight()==0?c.screenHeightDp-285:Math.round(body.getHeight()/getResources().getDisplayMetrics().density);
        int height=wide?0:dp(Math.max(82,Math.min(240,Math.min(c.screenHeightDp*26/100,bodyDp-235))));float weight=wide?1:0;
        if(p.height!=height||p.weight!=weight){p.height=height;p.weight=weight;dual.setLayoutParams(p);}
    }
    void enabled(View v,boolean e){if(v==null)return;v.setEnabled(e);v.setAlpha(e?1:.42f);}
    void sync(){if(dead||generate==null)return;boolean ready=photo!=null&&!loading&&!exporting;boolean mediaReady=!exporting&&mediaBusy==0;enabled(gallery,!loading&&!exporting);enabled(camera,!loading&&!exporting);enabled(generate,ready&&mediaReady&&scene!=null&&!previewBusy&&(method!=1||!regions.isEmpty()));enabled(previewButton,ready);enabled(full,ready&&method!=0);enabled(clear,ready&&!regions.isEmpty());enabled(remove,ready&&selectedRegion>=0&&selectedRegion<regions.size());enabled(play,videoUri!=null&&!exporting);enabled(share,videoUri!=null&&!exporting);enabled(save,videoUri!=null&&!exporting);enabled(sound,!exporting);enabled(orientation,!exporting);enabled(audioButton,ready);
        for(int i=0;i<methodButtons.length;i++){selectStyle(methodButtons[i],method==i);enabled(methodButtons[i],!exporting);}for(int i=0;i<3;i++){selectStyle(compositionButtons[i],composition==i);selectStyle(shapeButtons[i],shape==i);enabled(compositionButtons[i],!exporting);enabled(shapeButtons[i],ready);}
        for(int i=0;i<movesButtons.length;i++){selectStyle(movesButtons[i],i==0?moves.isEmpty():moves.contains(i));movesButtons[i].setText(composition==1&&moves.contains(i)?(moves.indexOf(i)+1)+". "+MotionPlan.MOTIONS[i]:MotionPlan.MOTIONS[i]);enabled(movesButtons[i],!exporting);}
        for(int i=0;i<weatherButtons.length;i++){selectStyle(weatherButtons[i],i==0?weather.isEmpty():weather.contains(i));weatherButtons[i].setText(composition==1&&weather.contains(i)?(weather.indexOf(i)+1)+". "+MotionPlan.WEATHER[i]:MotionPlan.WEATHER[i]);enabled(weatherButtons[i],!exporting);}
        manualTools.setVisibility(method!=0?View.VISIBLE:View.GONE);editorWrap.setVisibility(method==1?View.VISIBLE:View.GONE);full.setVisibility(method!=0?View.VISIBLE:View.GONE);
        movementSection.setVisibility(activeTab==0?View.VISIBLE:View.GONE);audioSection.setVisibility(activeTab==1?View.VISIBLE:View.GONE);visualSection.setVisibility(activeTab==2?View.VISIBLE:View.GONE);
        for(int i=0;i<3;i++)selectStyle(tabs[i],activeTab==i);
        enabled(musicPick,mediaReady);enabled(fxPick,mediaReady);enabled(overlayPick,mediaReady);enabled(musicRemove,mediaReady&&customMusic!=null);enabled(fxRemove,mediaReady&&customEffect!=null);enabled(overlayRemove,mediaReady&&customOverlay!=null);
        musicName.setText(musicTitle.isEmpty()?"Dosya seçilmedi":musicTitle);fxName.setText(effectTitle.isEmpty()?"Dosya seçilmedi":effectTitle);overlayName.setText(overlayTitle.isEmpty()?"Dosya seçilmedi":overlayTitle);
        modeHelp.setText(method==0?"Bir hareket seçin. Çizimdeki şekiller otomatik algılanır.":"Bir alan çizip aşağıdan hareket seçin.");removePhotoIcon.setVisibility(sourceUri!=null||loading?View.VISIBLE:View.GONE);enabled(removePhotoIcon,!exporting&&(sourceUri!=null||loading));titles.setContentDescription(sourceUri!=null?"Resim Efekt. Eklenen fotoğrafı kaldır.":"Resim Efekt");
        regionInfo.setText(regions.size()+" alan • "+(selectedRegion>=0&&selectedRegion<regions.size()?"Alan "+(selectedRegion+1)+" seçili: "+MotionPlan.describe(regions.get(selectedRegion).moves,MotionPlan.MOTIONS):"Resimde alan çiz"));
        previewButton.setText(playing?"Ⅱ Duraklat":"▶ Önizle");audioButton.setText(audioEnabled?"Sesi durdur":"Sesi önizle");progress.setVisibility(exporting?View.VISIBLE:View.GONE);cancel.setVisibility(exporting?View.VISIBLE:View.GONE);
    }
    void invalidateViews(){if(live!=null)live.invalidate();if(editor!=null)editor.invalidate();if(dialogEditor!=null)dialogEditor.invalidate();if(dialogLive!=null)dialogLive.invalidate();}
    void schedule(long delay){
        if(photo==null||loading||exporting||dead)return;int token=previewGeneration.incrementAndGet();if(pending!=null)pending.cancel(false);
        final Bitmap input=photo;final ArrayList<Scene.Region> selected=method==1?new ArrayList<>(regions):null;
        int[] m=MotionPlan.array(moves),env=MotionPlan.array(weather);final int comp=composition,kind=method;final Bitmap layer=customOverlay;final int alpha=opacity;
        previewBusy=true;status.setText("Önizleme güncelleniyor…");sync();
        pending=previewWorker.schedule(()->{if(token!=previewGeneration.get()||dead)return;try{Scene newScene=new Scene(input,selected,m,env,comp,kind!=1);newScene.setOverlay(layer,alpha);runOnUiThread(()->{if(dead||token!=previewGeneration.get()){newScene.release();return;}Scene old=scene;scene=newScene;previewBusy=false;playing=true;playStart=SystemClock.uptimeMillis();status.setText(kind==1&&regions.isEmpty()?"Önce bir alan çizin.":newScene.regions.size()>0?newScene.regions.size()+" hareket bölgesi • Canlı önizleme":"Tam resim hareketi • Canlı önizleme");if(old!=null)old.release();if(audioEnabled)startAudio();sync();invalidateViews();});}catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=previewGeneration.get())return;previewBusy=false;if(scene!=null){scene.release();scene=null;}status.setText("Önizleme hazırlanamadı.");sync();invalidateViews();});}},delay,TimeUnit.MILLISECONDS);
    }
    void startAudio(){
        stopAudio();if(!audioEnabled||!playing||photo==null||sound==null||(sound.getSelectedItemPosition()==0&&customMusic==null&&customEffect==null)||dead)return;
        final int g=audioGeneration.get(),choice=sound.getSelectedItemPosition();final short[] music=customMusic,effect=customEffect;final float gain=volume;audioWorker.execute(()->{AudioTrack t=null;try{short[] pcm=new short[VideoEncoder.SAMPLE_RATE*VideoEncoder.SECONDS];for(int i=0;i<pcm.length;i++){if((i&8191)==0&&g!=audioGeneration.get())return;pcm[i]=AudioMix.mix(VideoEncoder.pcm(i,choice),music,effect,i,gain);}
            t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(VideoEncoder.SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(pcm.length*2).setTransferMode(AudioTrack.MODE_STATIC).build();t.write(pcm,0,pcm.length);t.setLoopPoints(0,pcm.length,-1);final AudioTrack track=t;runOnUiThread(()->{if(dead||g!=audioGeneration.get()||!audioEnabled||!playing){track.release();return;}audioTrack=track;playStart=SystemClock.uptimeMillis();track.play();invalidateViews();});t=null;
        }catch(Exception e){if(t!=null)t.release();}});
    }
    void stopAudio(){audioGeneration.incrementAndGet();AudioTrack t=audioTrack;audioTrack=null;if(t!=null)try{t.stop();t.release();}catch(Exception ignored){}}
    void showEditor(){if(photo==null||exporting)return;LinearLayout box=col();box.setPadding(dp(10),dp(8),dp(10),dp(8));LinearLayout r=row();String[] labels={"Dikdörtgen","Kare","Serbest çiz"};TextView[] opts=new TextView[3];for(int i=0;i<3;i++){final int s=i;opts[i]=button(labels[i],shape==i);addWeighted(r,opts[i],i==0?0:5,39);opts[i].setOnClickListener(v->{shape=s;for(int a=0;a<3;a++)selectStyle(opts[a],shape==a);sync();});}box.addView(r);gap(box,6);dialogEditor=new EditorView();int h=getResources().getConfiguration().screenHeightDp;box.addView(dialogEditor,size(-1,Math.max(200,Math.min(460,(int)(h*.49)))));gap(box,5);dialogLive=new LiveView();box.addView(dialogLive,size(-1,Math.max(90,Math.min(160,h/5))));TextView del=button("Seçili alanı sil",false);box.addView(del,size(-1,37));del.setOnClickListener(v->removeSelected());AlertDialog d=new AlertDialog.Builder(this).setTitle("Alan çiz ve düzenle").setView(box).setPositiveButton("Tamam",(x,y)->{}).create();d.setOnDismissListener(x->{dialogEditor=null;dialogLive=null;sync();schedule(0);});d.show();d.getWindow().setLayout(-1,-2);}
    String displayName(Uri uri){try(android.database.Cursor q=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(q!=null&&q.moveToFirst()&&q.getString(0)!=null)return q.getString(0);}catch(Exception ignored){}return "Eklenen dosya";}
    void pickMedia(int request){
        if(exporting||mediaBusy>0)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(request==PICK_OVERLAY?"image/*":"audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,request);}catch(Exception e){toast("Dosya seçici açılamadı.");}
    }
    void importMedia(int request,Uri uri,boolean playAfter){
        mediaBusy++;sync();status.setText("Dosya hazırlanıyor…");worker.execute(()->{
            try{final String title=displayName(uri);final short[] pcm=request==PICK_OVERLAY?null:AudioImport.load(this,uri);final Bitmap image=request==PICK_OVERLAY?MediaIO.decode(this,uri,1400):null;
                runOnUiThread(()->{if(dead)return;mediaBusy--;if(request==PICK_MUSIC){customMusic=pcm;musicUri=uri;musicTitle=title;}else if(request==PICK_EFFECT){customEffect=pcm;effectUri=uri;effectTitle=title;}else{customOverlay=image;overlayUri=uri;overlayTitle=title;}
                    if(request!=PICK_OVERLAY&&playAfter&&photo!=null){audioEnabled=true;playing=true;startAudio();}sync();schedule(0);toast(title+" eklendi.");});
            }catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead)return;mediaBusy--;sync();status.setText("Dosya açılamadı.");toast("Dosya eklenemedi: "+(e.getMessage()==null?"Biçimi veya dosyayı kontrol edin.":e.getMessage()));});}
        });
    }
    void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){toast("Fotoğraf seçici açılamadı.");}}
    void capture(){try{File f=new File(MediaFileProvider.folder(this),"capture_"+System.currentTimeMillis()+".jpg");f.createNewFile();captureUri=MediaFileProvider.uri(f);Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);i.putExtra(MediaStore.EXTRA_OUTPUT,captureUri);i.setClipData(ClipData.newUri(getContentResolver(),"Kamera",captureUri));i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,CAMERA);}catch(Exception e){toast("Kamera açılamadı.");}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK)return;if((req==PICK_MUSIC||req==PICK_EFFECT||req==PICK_OVERLAY)&&data!=null&&data.getData()!=null){Uri u=data.getData();try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}importMedia(req,u,true);return;}if(req==PICK&&data!=null&&data.getData()!=null){Uri u=data.getData();try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}load(u);}else if(req==CAMERA&&captureUri!=null)load(captureUri);else if(req==SAVE&&data!=null&&data.getData()!=null&&videoFile!=null){Uri dest=data.getData();File f=videoFile;worker.execute(()->{try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(dest)){MediaIO.copy(in,out);runOnUiThread(()->toast("Video kaydedildi."));}catch(Exception e){runOnUiThread(()->toast("Video kaydedilemedi."));}});}}
    void returnToPhotos(){if(exporting)new AlertDialog.Builder(this).setMessage("Video oluşturuluyor. İşlem iptal edilsin mi?").setNegativeButton("Devam et",null).setPositiveButton("İptal",(d,w)->finish()).show();else finish();}
    void clearPhoto(){
        if(exporting){toast("Video oluşturma işleminin bitmesini bekleyin.");return;}
        if(sourceUri==null&&photo==null&&!loading)return;
        loadGeneration.incrementAndGet();previewGeneration.incrementAndGet();if(pending!=null)pending.cancel(false);loading=false;previewBusy=false;playing=false;audioEnabled=false;stopAudio();
        sourceUri=null;captureUri=null;photo=null;if(scene!=null){scene.release();scene=null;}regions.clear();moves.clear();weather.clear();selectedRegion=-1;videoUri=null;videoFile=null;restoring=null;method=0;composition=0;activeTab=0;
        status.setText("Bir çizim veya fotoğraf seçin.");sync();invalidateViews();toast("Fotoğraf kaldırıldı.");
    }
    void load(Uri u){
        if(loading||exporting)return;final int token=loadGeneration.incrementAndGet();loading=true;playing=false;stopAudio();previewGeneration.incrementAndGet();sourceUri=u;videoUri=null;videoFile=null;status.setText("Fotoğraf açılıyor…");sync();
        worker.execute(()->{try{Bitmap b=MediaIO.decode(this,u,1400);runOnUiThread(()->{if(dead||token!=loadGeneration.get()){b.recycle();return;}if(scene!=null){scene.release();scene=null;}photo=b;regions.clear();selectedRegion=-1;loading=false;
            if(restoring!=null){ArrayList<Bundle> a=restoring.getParcelableArrayList("regions");if(a!=null)for(Bundle q:a){float[] box=q.getFloatArray("box");if(box!=null&&box.length==4)regions.add(new Scene.Region(new RectF(box[0],box[1],box[2],box[3]),q.getIntArray("moves"),q.getFloatArray("path"),q.getBoolean("square")));}selectedRegion=Math.min(restoring.getInt("selected",-1),regions.size()-1);restoring=null;}
            else{orientation.setSelection(b.getHeight()>b.getWidth()?1:0);moves.clear();}sync();schedule(0);invalidateViews();});}catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(dead||token!=loadGeneration.get())return;loading=false;sourceUri=null;photo=null;if(scene!=null){scene.release();scene=null;}previewBusy=false;status.setText("Fotoğraf açılamadı.");sync();invalidateViews();});}});
    }
    void createVideo(){
        if(photo==null||scene==null||exporting||loading||previewBusy||mediaBusy>0)return;if(method==1&&regions.isEmpty()){toast("Önce hareket edecek alanı işaretleyin.");return;}
        final Bitmap input=photo;final int kind=method,comp=composition;final ArrayList<Scene.Region> selected=kind==1?new ArrayList<>(regions):null;
        final int[] m=MotionPlan.array(moves),env=MotionPlan.array(weather);final int audio=sound.getSelectedItemPosition();final boolean vertical=orientation.getSelectedItemPosition()==1;final short[] music=customMusic,effect=customEffect;final float gain=volume;final Bitmap layer=customOverlay;final int alpha=opacity;
        final int token=++exportToken;exporting=true;playing=false;audioEnabled=false;stopAudio();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);progress.setProgress(0);status.setText("Video hazırlanıyor…");sync();invalidateViews();
        task=worker.submit(()->{File f=new File(MediaFileProvider.folder(this),"ResimEfekt_"+System.currentTimeMillis()+".mp4");Scene snapshot=null;
            try{snapshot=new Scene(input,selected,m,env,comp,kind!=1);snapshot.setOverlay(layer,alpha);VideoEncoder.create(snapshot,f,vertical,audio,music,effect,gain,p->runOnUiThread(()->{if(!dead&&exporting&&token==exportToken){progress.setProgress(p);status.setText("Video oluşturuluyor: %"+p);}}));if(Thread.currentThread().isInterrupted())throw new CancellationException();
                Uri u=MediaIO.publish(this,f,true);runOnUiThread(()->{if(dead||token!=exportToken)return;videoFile=f;videoUri=u;finishExport("10 saniyelik sesli MP4 hazır • "+String.format(Locale.US,"%.1f",f.length()/1048576f)+" MB");toast(Build.VERSION.SDK_INT>=29?"Video galeriye kaydedildi.":"Video hazır. Kaydet ile dosya konumunu seçin.");});
            }catch(CancellationException e){f.delete();runOnUiThread(()->{if(token==exportToken)finishExport("İşlem iptal edildi.");});}catch(Exception|OutOfMemoryError e){f.delete();runOnUiThread(()->{if(token==exportToken)finishExport("Video oluşturulamadı. "+(e.getMessage()==null?"Kodlayıcısını veya boş alanı kontrol edin.":e.getMessage()));});}finally{if(snapshot!=null)snapshot.release();}
        });
    }
    void finishExport(String message){if(dead)return;exporting=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);status.setText(message);sync();}
    void cancelExport(){exportToken++;if(task!=null)task.cancel(true);finishExport("İşlem iptal edildi.");}
    void playFile(){if(videoUri==null)return;audioEnabled=false;stopAudio();VideoView v=new VideoView(this);LinearLayout layout=col();layout.setBackgroundColor(0xff16161d);layout.addView(v,size(-1,Math.min(450,getResources().getConfiguration().screenHeightDp*60/100)));AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Video önizleme").setView(layout).setPositiveButton("Kapat",(d,w)->v.stopPlayback()).create();dlg.setOnDismissListener(d->v.stopPlayback());dlg.show();MediaController c=new MediaController(this);c.setAnchorView(v);v.setMediaController(c);v.setVideoURI(videoUri);v.setOnPreparedListener(mp->{mp.setLooping(false);v.start();});v.setOnErrorListener((mp,w,e)->{toast("Cihaz video oynatıcısı dosyayı açamadı.");return true;});}
    void saveFile(){if(videoFile==null)return;if(Build.VERSION.SDK_INT>=29){toast("Video galeride Movies/ResimEfekt klasöründe kayıtlı.");return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("video/mp4");i.putExtra(Intent.EXTRA_TITLE,videoFile.getName());startActivityForResult(i,SAVE);}
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    class LiveView extends View{
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);LiveView(){super(AnimationActivity.this);setContentDescription("Canlı canlandırma önizlemesi");StudioUi.preview(this,false);setOnClickListener(v->{if(photo==null&&!loading&&!exporting)pick();});}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();c.drawColor(StudioUi.CANVAS);if(photo==null){StudioUi.empty(c,p,AnimationActivity.this,w,h,"Fotoğraf seç");return;}
            if(scene==null){drawFit(c,photo,w,h,p);return;}boolean vertical=orientation.getSelectedItemPosition()==1;int sw=vertical?720:1280,sh=vertical?1280:720;float fit=Math.min(w/sw,h/sh);float time=playing?((SystemClock.uptimeMillis()-playStart)%(VideoEncoder.SECONDS*1000L))/1000f:0;
            c.save();c.translate((w-sw*fit)/2,(h-sh*fit)/2);c.scale(fit,fit);c.clipRect(0,0,sw,sh);scene.render(c,sw,sh,time);c.restore();if(playing&&isShown())postInvalidateOnAnimation();
        }
    }
    static RectF fit(Bitmap b,float w,float h){float scale=Math.min(w/b.getWidth(),h/b.getHeight()),iw=b.getWidth()*scale,ih=b.getHeight()*scale;return new RectF((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2);}
    static void drawFit(Canvas c,Bitmap b,float w,float h,Paint p){p.setColor(Color.WHITE);p.setAlpha(255);c.drawBitmap(b,null,fit(b,w,h),p);}
    class EditorView extends View {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);RectF image=new RectF(),startBox;PointF down,now;ArrayList<PointF> points=new ArrayList<>();int gesture=0,corner=-1,active=-1;float pinchDistance;boolean pinching;
        EditorView(){super(AnimationActivity.this);setContentDescription("Manuel alan: çizin, sürükleyin veya boyutlandırın");setFocusable(true);StudioUi.preview(this,false);}
        RectF screen(RectF b){return new RectF(image.left+b.left*image.width(),image.top+b.top*image.height(),image.left+b.right*image.width(),image.top+b.bottom*image.height());}
        RectF norm(RectF b){return new RectF((b.left-image.left)/image.width(),(b.top-image.top)/image.height(),(b.right-image.left)/image.width(),(b.bottom-image.top)/image.height());}
        @Override protected void onDraw(Canvas c){super.onDraw(c);c.drawColor(StudioUi.CANVAS);if(photo==null){StudioUi.empty(c,p,AnimationActivity.this,getWidth(),getHeight(),"Fotoğraf seç");return;}image.set(fit(photo,getWidth(),getHeight()));p.setColor(WHITE);p.setAlpha(255);c.drawBitmap(photo,null,image,p);
            for(int i=0;i<regions.size();i++){Scene.Region reg=regions.get(i);RectF b=screen(reg.box);Path path=reg.path(b);boolean selected=i==selectedRegion;p.setStyle(Paint.Style.FILL);p.setColor(selected?0x504856cf:0x323de2fa);c.drawPath(path,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(selected?2.4f:1.5f));p.setColor(selected?0xffabc1ff:0xff55d5fa);c.drawPath(path,p);if(selected){p.setPathEffect(new DashPathEffect(new float[]{dp(4),dp(3)},0));c.drawRect(b,p);p.setPathEffect(null);for(int n=0;n<4;n++){float x=n%2==0?b.left:b.right,y=n<2?b.top:b.bottom;p.setStyle(Paint.Style.FILL);p.setColor(WHITE);c.drawCircle(x,y,dp(6),p);p.setStyle(Paint.Style.STROKE);p.setColor(ACC);c.drawCircle(x,y,dp(6),p);}}p.setStyle(Paint.Style.FILL);p.setColor(0xdd232330);c.drawCircle(b.left+dp(9),b.top+dp(9),dp(9),p);p.setColor(WHITE);p.setTextSize(dp(11));p.setTextAlign(Paint.Align.CENTER);c.drawText(String.valueOf(i+1),b.left+dp(9),b.top+dp(13),p);}
            if(gesture==1&&down!=null&&now!=null){p.setColor(0xffa5b4fc);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));if(shape==2&&points.size()>1){Path path=new Path();path.moveTo(points.get(0).x,points.get(0).y);for(int i=1;i<points.size();i++)path.lineTo(points.get(i).x,points.get(i).y);path.lineTo(now.x,now.y);c.drawPath(path,p);}else c.drawRect(draftRect(),p);p.setStyle(Paint.Style.FILL);}
        }
        RectF draftRect(){float x=now.x,y=now.y;if(shape==1){float sx=x>=down.x?1:-1,sy=y>=down.y?1:-1;float limitX=sx>0?image.right-down.x:down.x-image.left,limitY=sy>0?image.bottom-down.y:down.y-image.top;float d=Math.min(Math.max(Math.abs(x-down.x),Math.abs(y-down.y)),Math.min(limitX,limitY));x=down.x+sx*d;y=down.y+sy*d;}return new RectF(Math.min(down.x,x),Math.min(down.y,y),Math.max(down.x,x),Math.max(down.y,y));}
        int nearCorner(RectF b,float x,float y){for(int i=0;i<4;i++){float cx=i%2==0?b.left:b.right,cy=i<2?b.top:b.bottom;if(Math.hypot(cx-x,cy-y)<dp(17))return i;}return -1;}
        RectF clampBox(RectF r){float w=Math.min(1,r.width()),h=Math.min(1,r.height());float x=Math.max(0,Math.min(1-w,r.left)),y=Math.max(0,Math.min(1-h,r.top));return new RectF(x,y,x+w,y+h);}
        void changeBox(RectF b){if(active<0||active>=regions.size())return;regions.set(active,regions.get(active).withBox(clampBox(b)));invalidateViews();schedule(130);}
        void resizeCorner(float x,float y){if(startBox==null)return;RectF b=screen(startBox);float ax=corner%2==0?b.right:b.left,ay=corner<2?b.bottom:b.top;float sx=corner%2==0?-1:1,sy=corner<2?-1:1;float dx=Math.max(dp(12),(x-ax)*sx),dy=Math.max(dp(12),(y-ay)*sy);float maxX=sx<0?ax-image.left:image.right-ax,maxY=sy<0?ay-image.top:image.bottom-ay;if(regions.get(active).square){float z=Math.min(Math.min(maxX,maxY),Math.max(dx,dy));dx=z;dy=z;}else{dx=Math.min(maxX,dx);dy=Math.min(maxY,dy);}float ex=ax+sx*dx,ey=ay+sy*dy;changeBox(norm(new RectF(Math.min(ax,ex),Math.min(ay,ey),Math.max(ax,ex),Math.max(ay,ey))));}
        @Override public boolean onTouchEvent(MotionEvent e){if(photo==null||exporting)return false;int action=e.getActionMasked();float x=Math.max(image.left,Math.min(image.right,e.getX())),y=Math.max(image.top,Math.min(image.bottom,e.getY()));
            if(action==MotionEvent.ACTION_DOWN){if(!image.contains(e.getX(),e.getY())&&selectedRegion<0)return false;getParent().requestDisallowInterceptTouchEvent(true);down=new PointF(x,y);now=new PointF(x,y);points.clear();points.add(new PointF(x,y));pinching=false;corner=-1;active=-1;
                if(selectedRegion>=0&&selectedRegion<regions.size()){corner=nearCorner(screen(regions.get(selectedRegion).box),e.getX(),e.getY());if(corner>=0)active=selectedRegion;}
                if(active<0){float nx=(x-image.left)/image.width(),ny=(y-image.top)/image.height();for(int i=regions.size()-1;i>=0;i--)if(regions.get(i).contains(nx,ny)){active=i;break;}}
                if(active>=0){selectRegion(active);gesture=corner>=0?3:2;startBox=new RectF(regions.get(active).box);}else{gesture=1;startBox=null;}invalidate();return true;
            }
            if(action==MotionEvent.ACTION_POINTER_DOWN&&e.getPointerCount()>=2&&selectedRegion>=0){active=selectedRegion;startBox=new RectF(regions.get(active).box);pinchDistance=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));pinching=true;gesture=4;return true;}
            if(action==MotionEvent.ACTION_MOVE&&gesture!=0){
                if(pinching&&e.getPointerCount()>=2&&pinchDistance>0){float dist=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1)),factor=Math.max(.15f,dist/pinchDistance);factor=Math.min(factor,Math.min(1/startBox.width(),1/startBox.height()));factor=Math.max(factor,Math.max(.025f/startBox.width(),.025f/startBox.height()));float bw=startBox.width()*factor,bh=startBox.height()*factor;changeBox(new RectF(startBox.centerX()-bw/2,startBox.centerY()-bh/2,startBox.centerX()+bw/2,startBox.centerY()+bh/2));}
                else if(gesture==2){RectF b=new RectF(startBox);b.offset((x-down.x)/image.width(),(y-down.y)/image.height());changeBox(b);}
                else if(gesture==3)resizeCorner(x,y);
                else if(gesture==1){now.set(x,y);if(shape==2&&points.size()<240){PointF q=points.get(points.size()-1);if(Math.hypot(x-q.x,y-q.y)>dp(2))points.add(new PointF(x,y));}invalidate();}
                return true;
            }
            if(action==MotionEvent.ACTION_POINTER_UP&&pinching){pinching=false;gesture=5;return true;}
            if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)&&gesture!=0){if(action==MotionEvent.ACTION_UP&&gesture==1&&down!=null){
                    now.set(x,y);RectF d=draftRect();float[] polygon=null;if(shape==2){points.add(new PointF(x,y));d=new RectF(points.get(0).x,points.get(0).y,points.get(0).x,points.get(0).y);for(PointF q:points){d.left=Math.min(d.left,q.x);d.top=Math.min(d.top,q.y);d.right=Math.max(d.right,q.x);d.bottom=Math.max(d.bottom,q.y);}if(points.size()>=3&&d.width()>dp(9)&&d.height()>dp(9)){polygon=new float[points.size()*2];for(int i=0;i<points.size();i++){polygon[i*2]=(points.get(i).x-d.left)/d.width();polygon[i*2+1]=(points.get(i).y-d.top)/d.height();}}}
                    if(d.width()>dp(10)&&d.height()>dp(10)&&(shape!=2||polygon!=null))addRegion(new Scene.Region(norm(d),MotionPlan.array(moves),polygon,shape==1));else if(Math.hypot(x-down.x,y-down.y)<dp(5)){selectedRegion=-1;sync();}
                }
                gesture=0;down=null;now=null;points.clear();pinching=false;getParent().requestDisallowInterceptTouchEvent(false);schedule(0);invalidateViews();return true;
            }return gesture!=0;
        }
    }
}
