package ru.almador.charlietranslate;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.translate.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
 static final int BG=0xff151618,CARD=0xff1f2022,LINE=0xff343639,FG=0xfff0f1ec,DIM=0xffb3b6b9,ACC=0xffcbf470,INK=0xff171c0d;
 static final int AUTO=0,OTHER=1,ME=2, MIC_PERMISSION=71;
 static final String[] LABEL={"Китай (путунхуа)","Китай (кантонский)","Таиланд (тайский)","США (английский)"};
 static final String[] LANG={"zh","yue","th","en"};
 static final String[] TTS={"zh-CN","yue-HK","th-TH","en-US"};
 static final String[] MODES={"Авто","Собеседник","Мой ответ"};
 static final DownloadConditions DOWNLOAD=new DownloadConditions.Builder().build();
 final AtomicInteger jobs=new AtomicInteger();
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Handler ui=new Handler(Looper.getMainLooper());
 final Map<String,Translator> translators=new HashMap<>();
 final Map<String,CompletableFuture<Boolean>> voices=new ConcurrentHashMap<>();
 final ArrayList<Msg> messages=new ArrayList<>();
 volatile boolean visible,resumed,recording,ttsReady;
 AudioManager audio; SpeechEngine engine; TextToSpeech tts; SharedPreferences prefs;
 LinearLayout root,rows; ScrollView chat; TextView status,clearButton; MicButton mic;
 final Set<String> readyModels=new HashSet<>();
 final Set<String> loadingModels=new HashSet<>();
 FrameLayout shell,shade;
 LinearLayout packRows;
 boolean packScanOk;
 String packNotice="";
 int language,mode,sessionMode=AUTO; boolean settings,preparing; String info="Нажми микрофон, чтобы начать";
 record Msg(String source,String translation,boolean incoming,boolean toHeadset,int lang,boolean uncertain) {
  Msg(String source,String translation,boolean incoming,boolean toHeadset,int lang){this(source,translation,incoming,toHeadset,lang,false);}
  boolean textOnly(){return translation.isBlank();}
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);cleanStaleSpeechFiles();prefs=getPreferences(0);language=prefs.getInt("lang",0);mode=prefs.getInt("mode",AUTO);
  audio=getSystemService(AudioManager.class);engine=new SpeechEngine(getAssets());
  setVolumeControlStream(AudioManager.STREAM_MUSIC);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().setDecorFitsSystemWindows(false);
  tts=new TextToSpeech(this,result->ui.post(()->ttsReady=result==TextToSpeech.SUCCESS));
  tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
   public void onStart(String k){}
   public void onDone(String k){done(k,true);}
   public void onError(String k){done(k,false);}
   public void onStop(String k,boolean interrupted){done(k,false);}
   private void done(String k,boolean ok){CompletableFuture<Boolean> f=voices.remove(k);if(f!=null)f.complete(ok);}
  });
  AudioDeviceCallback watcher=new AudioDeviceCallback(){
   @Override public void onAudioDevicesAdded(AudioDeviceInfo[] q){if(settings&&!recording&&shade==null)render();}
   @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] q){if(settings&&!recording&&shade==null)render();}
  };
  deviceWatcher=watcher;audio.registerAudioDeviceCallback(watcher,ui);render();
 }
 // Remove only app-generated speech caches left by an interrupted session.
 void cleanStaleSpeechFiles(){
  File[] files=getCacheDir().listFiles((dir,name)->name.startsWith("spoken-")&&name.endsWith(".wav"));
  if(files!=null)for(File f:files)if(f.isFile())f.delete();
 }
 AudioDeviceCallback deviceWatcher;
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 boolean motion(){return ValueAnimatorCompat.enabled();}
 static final class ValueAnimatorCompat{static boolean enabled(){return android.animation.ValueAnimator.areAnimatorsEnabled();}}
 GradientDrawable bg(int color,float radius,boolean border){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),LINE);return d;
 }
 TextView txt(String text,int sp,int color,boolean bold){
  TextView v=new TextView(this);v.setText(text);v.setTextSize(sp);v.setTextColor(color);if(bold)v.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));return v;
 }
 LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 void line(LinearLayout l,int m){View v=new View(this);v.setBackgroundColor(LINE);add(l,v,1,m);}
 void add(LinearLayout l,View v,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));p.topMargin=dp(top);l.addView(v,p);}
 TextView target(String label, boolean primary){
  TextView t=txt(label,14,primary?INK:FG,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(44));t.setPadding(dp(6),0,dp(6),0);t.setBackground(bg(primary?ACC:CARD,24,!primary));t.setClickable(true);t.setFocusable(true);return t;
 }
 boolean pref(String key,boolean fallback){return prefs.getBoolean(key,fallback);}
 boolean headOut(boolean incoming){return pref(incoming?"outOther":"outMe",incoming);}
 boolean micExt(int m){return pref(m==AUTO?"micAuto":m==OTHER?"micOther":"micMe",false);}
 void indicate(String s){info=s;if(status!=null)status.setText(s);}
 void render(){
  root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(18),0,dp(18),0);
  root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(18)+a.left,dp(9)+a.top,dp(18)+a.right,dp(10)+a.bottom);return i;});
  shade=null;packRows=null;
  shell=new FrameLayout(this);shell.setBackgroundColor(BG);
  shell.addView(root,new FrameLayout.LayoutParams(-1,-1));
  setContentView(shell);root.requestApplyInsets();
  LinearLayout top=horizontal();TextView brand=txt(settings?"‹":"⁙",26,settings?FG:INK,true);brand.setGravity(Gravity.CENTER);brand.setBackground(bg(settings?CARD:ACC,12,settings));top.addView(brand,new LinearLayout.LayoutParams(dp(42),dp(42)));
  if(settings){brand.setContentDescription("Назад");brand.setOnClickListener(v->page(false));}
  TextView title=txt(settings?"Вход и выход":"Переводчик",24,FG,true);title.setPadding(dp(12),0,0,0);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  if(!settings){TextView gear=target("☷",false);gear.setContentDescription("Настройки звука и офлайн");top.addView(gear,new LinearLayout.LayoutParams(dp(46),dp(46)));gear.setOnClickListener(v->page(true));}
  add(root,top,54,0);
  if(settings){settingsUi();return;}
  LinearLayout pair=horizontal();
  TextView ru=target("Россия (русский)",true);pair.addView(ru,new LinearLayout.LayoutParams(0,dp(46),1));ru.setClickable(false);
  TextView mid=txt("↔",22,DIM,false);mid.setGravity(Gravity.CENTER);pair.addView(mid,new LinearLayout.LayoutParams(dp(29),-2));
  TextView lang=target(LABEL[language]+"  ▾",false);lang.setContentDescription("Язык собеседника: "+LABEL[language]);pair.addView(lang,new LinearLayout.LayoutParams(0,dp(46),1.20f));lang.setOnClickListener(v->pickLanguage());
  add(root,pair,48,8);
  LinearLayout conversation=horizontal();
  TextView conversationTitle=txt("Разговор",34,FG,true);conversationTitle.setAccessibilityHeading(true);
  conversation.addView(conversationTitle,new LinearLayout.LayoutParams(0,-2,1));
  clearButton=target("Очистить",false);clearButton.setContentDescription("Очистить разговор");
  clearButton.setPadding(dp(13),0,dp(13),0);
  conversation.addView(clearButton,new LinearLayout.LayoutParams(-2,dp(44)));
  clearButton.setOnClickListener(v->confirmClearConversation());add(root,conversation,-2,14);
  chat=new ScrollView(this);chat.setFillViewport(true);chat.setClipToPadding(false);rows=vertical();rows.setPadding(0,dp(8),0,dp(10));chat.addView(rows);root.addView(chat,new LinearLayout.LayoutParams(-1,0,1));
  fillMessages(false);
  LinearLayout controls=horizontal();TextView modeBtn=target(MODES[mode]+"  ▾",false);controls.addView(modeBtn,new LinearLayout.LayoutParams(0,dp(43),1));
  modeBtn.setContentDescription("Кто говорит: "+MODES[mode]);modeBtn.setOnClickListener(v->chooseMode());
  TextView type=target("Клавиатура",false);LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,dp(43),1);x.leftMargin=dp(8);controls.addView(type,x);type.setOnClickListener(v->typeText());
  add(root,controls,45,2);
  if(LANG[language].equals("en")&&mode==AUTO){
   TextView peerMic=target("Слушать английский → русский",false);
   peerMic.setContentDescription("Слушать собеседника по-английски и переводить на русский");
   peerMic.setOnClickListener(v->togglePeer());
   add(root,peerMic,42,3);
  }
  mic=new MicButton();mic.setContentDescription(recording?"Остановить запись":"Начать запись и перевод с Google");mic.setOnClickListener(v->toggle());
  LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(dp(106),dp(100));mp.gravity=Gravity.CENTER;mp.topMargin=dp(4);root.addView(mic,mp);
  status=txt(info,14,DIM,false);status.setGravity(Gravity.CENTER);status.setMinHeight(dp(24));status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(root,status,-2,0);
 }
 void page(boolean set){cancel("Нажми микрофон, чтобы начать");settings=set;render();if(motion()){root.setAlpha(.7f);root.setTranslationY(dp(8));root.animate().alpha(1).translationY(0).setDuration(210).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}}
 void fillMessages(boolean update){
  if(rows==null||settings)return;
  rows.removeAllViews();
  clearButton.setVisibility(messages.isEmpty()?View.GONE:View.VISIBLE);
  if(messages.isEmpty()){
   chat.scrollTo(0,0);
   rows.setGravity(Gravity.CENTER);TextView empty=txt("Нажми микрофон, чтобы начать",17,DIM,false);empty.setGravity(Gravity.CENTER);add(rows,empty,-2,0);return;
  }
  rows.setGravity(Gravity.TOP);
  for(int i=0;i<messages.size();i++){
   Msg m=messages.get(i);LinearLayout card=vertical();card.setPadding(dp(15),dp(12),dp(15),dp(13));card.setBackground(bg(CARD,20,true));
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);if(m.incoming)p.rightMargin=dp(23);else p.leftMargin=dp(23);rows.addView(card,p);
   TextView title=txt(m.uncertain?"Язык не определён · Без звука":(m.incoming?"Собеседник":"Я")+"  ·  "+(m.textOnly()?"Без перевода":m.toHeadset?"В наушники":"В динамик"),12,DIM,true);add(card,title,-2,0);
   TextView result=txt(m.textOnly()?m.source:m.translation,24,FG,true);result.setTextIsSelectable(true);add(card,result,-2,5);
   if(!m.textOnly()){
    TextView source=txt(m.source,15,DIM,false);source.setTextIsSelectable(true);add(card,source,-2,4);
    // Official Google Translate attribution, next to each machine-translated result.
    ImageView attribution=new ImageView(this);attribution.setImageResource(R.drawable.google_translate_attribution);
    attribution.setContentDescription("Powered by Google Translate");attribution.setScaleType(ImageView.ScaleType.FIT_CENTER);
    LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(dp(193),dp(34));badge.topMargin=dp(7);card.addView(attribution,badge);
   }
   if(update&&i==messages.size()-1&&motion()){card.setAlpha(0f);card.setTranslationY(dp(8));card.animate().alpha(1).translationY(0).setDuration(210).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
  }
  ScrollView currentChat=chat;
  currentChat.post(()->{if(chat==currentChat&&!messages.isEmpty())currentChat.fullScroll(View.FOCUS_DOWN);});
 }
 void confirmClearConversation(){
  if(settings||messages.isEmpty()||shade!=null)return;
  LinearLayout panel=sheet("Очистить разговор?");
  add(panel,txt("Все фразы и переводы в этом разговоре будут удалены. Настройки и офлайн-пакеты останутся.",15,FG,false),-2,3);
  TextView back=target("Отмена",false);add(panel,back,48,13);back.setOnClickListener(v->closeSheet());
  TextView clear=target("Очистить разговор",true);add(panel,clear,48,8);
  clear.setOnClickListener(v->{
   closeSheet();
   // Invalidate queued recognition/translation before clearing the visible history.
   cancel("Нажми микрофон, чтобы начать");messages.clear();fillMessages(false);
  });
 }
 LinearLayout sheet(String name){
  closeSheet(); final FrameLayout under=new FrameLayout(this);shade=under;
  under.setBackgroundColor(0xa6000000);under.setOnClickListener(v->closeSheet());
  // Keep the content and focus inside this overlay, not on the screen behind it.
  root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  shell.addView(under,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout panel=vertical();panel.setClickable(true);panel.setBackground(bg(CARD,26,true));
  panel.setPadding(dp(16),dp(10),dp(16),dp(15));
  FrameLayout.LayoutParams sheetParams=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
  sheetParams.leftMargin=dp(12);sheetParams.rightMargin=dp(12);sheetParams.bottomMargin=dp(12);
  under.addView(panel,sheetParams);
  under.setOnApplyWindowInsetsListener((v,inset)->{
   android.graphics.Insets a=inset.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   android.graphics.Insets ime=inset.getInsets(WindowInsets.Type.ime());
   sheetParams.leftMargin=dp(12)+a.left;sheetParams.rightMargin=dp(12)+a.right;
   sheetParams.bottomMargin=dp(9)+Math.max(a.bottom,ime.bottom);
   panel.setLayoutParams(sheetParams);return inset;
  });
  under.requestApplyInsets();
  View handle=new View(this);handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  handle.setBackground(bg(LINE,3,false));
  LinearLayout.LayoutParams h=new LinearLayout.LayoutParams(dp(35),dp(4));h.gravity=Gravity.CENTER;panel.addView(handle,h);
  LinearLayout top=horizontal();TextView title=txt(name,23,FG,true);title.setAccessibilityHeading(true);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  TextView dismiss=target("×",false);dismiss.setTextSize(23);dismiss.setContentDescription("Закрыть");top.addView(dismiss,new LinearLayout.LayoutParams(dp(44),dp(44)));
  dismiss.setOnClickListener(v->closeSheet());add(panel,top,48,9);
  panel.setAccessibilityPaneTitle(name);
  if(motion()){panel.setTranslationY(dp(22));panel.setAlpha(.65f);panel.animate().translationY(0).alpha(1).setDuration(210).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
  return panel;
 }
 void closeSheet(){
  if(shade==null)return;
  View f=getCurrentFocus();
  if(f instanceof EditText&&getSystemService(android.view.inputmethod.InputMethodManager.class)!=null)
   getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(f.getWindowToken(),0);
  shell.removeView(shade);shade=null;packRows=null;root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
 }
 void selectSheet(String title,String[] options,int current,java.util.function.IntConsumer onPick){
  LinearLayout panel=sheet(title);
  for(int j=0;j<options.length;j++){
   final int i=j;boolean picked=i==current;LinearLayout row=horizontal();
   row.setPadding(dp(13),0,dp(13),0);row.setBackground(bg(picked?0xff303922:BG,15,true));
   TextView label=txt(options[i],17,picked?ACC:FG,true);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
   if(picked){TextView check=txt("✓",22,ACC,true);row.addView(check);}
   row.setClickable(true);row.setFocusable(true);row.setSelected(picked);
   row.setContentDescription(options[i]+(picked?", выбрано":""));
   row.setOnClickListener(v->{closeSheet();onPick.accept(i);});
   add(panel,row,52,7);
  }
 }
 void pickLanguage(){
  if(recording||preparing)cancel("Запись остановлена");
  selectSheet("Язык собеседника",LABEL,language,w->{
   cancel("Нажми микрофон, чтобы начать");language=w;prefs.edit().putInt("lang",w).apply();render();
  });
 }
 void chooseMode(){
  boolean was=recording; if(recording||preparing)cancel("Запись остановлена");
  selectSheet("Кто говорит",MODES,mode,w->{
   cancel("Нажми микрофон, чтобы начать");mode=w;prefs.edit().putInt("mode",w).apply();render();if(was)toggle();
  });
 }
 void settingsUi(){
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout l=vertical();sc.addView(l);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  status=txt(info,14,DIM,false);TextView bt=txt(AudioOut.headphones(audio)==null?"Наушники не подключены":"Наушники подключены",16,DIM,false);add(l,bt,-2,13);
  add(l,settingsCard("Авто","micAuto",null),-2,12);
  add(l,settingsCard("Собеседник","micOther","outOther"),-2,10);
  add(l,settingsCard("Мой ответ","micMe","outMe"),-2,10);
  TextView tone=target("Проверить звук",false);add(l,tone,48,12);tone.setOnClickListener(v->selectSheet("Проверить звук",new String[]{"Наушники","Динамик"},-1,p->testTone(p==0)));
  TextView dl=target("Скачать языки для офлайна",true);add(l,dl,48,9);dl.setOnClickListener(v->showPacks());
  add(l,status,-2,10);
  add(l,txt("Распознавание на телефоне. Текст переводит Google Translate через ML Kit. Голоса нужно скачать в настройках Android.",12,DIM,false),-2,10);
  add(l,txt("Машинный перевод может ошибаться. Google не гарантирует точность, надёжность, пригодность и отсутствие нарушений прав. Не используйте приложение как единственный источник при медицинских, юридических и других важных разговорах.",12,DIM,false),-2,8);
 }
 LinearLayout settingsCard(String name,String mk,String ok){
  LinearLayout b=vertical();b.setPadding(dp(14),dp(12),dp(14),dp(9));b.setBackground(bg(CARD,18,true));add(b,txt(name,20,FG,true),-2,0);
  add(b,routeRow("Микрофон",pref(mk,false)?"Гарнитура":"Телефон",mk,new String[]{"Телефон","Гарнитура"},false),46,4);
  if(ok!=null){line(b,0);boolean def=ok.equals("outOther");add(b,routeRow("Звук",pref(ok,def)?"Наушники":"Динамик",ok,new String[]{"Динамик","Наушники"},def),46,0);}
  return b;
 }
 View routeRow(String a,String b,String key,String[] options,boolean fallback){
  LinearLayout row=horizontal();row.addView(txt(a,16,FG,false),new LinearLayout.LayoutParams(0,-2,1));row.addView(txt(b+"  ›",15,DIM,false));row.setClickable(true);row.setFocusable(true);
  row.setOnClickListener(v->selectSheet(a,options,pref(key,fallback)?1:0,i->{prefs.edit().putBoolean(key,i==1).apply();render();}));return row;
 }
 boolean live(int id){return resumed&&jobs.get()==id;}
 void cancel(String reason){jobs.incrementAndGet();recording=false;preparing=false;if(tts!=null)tts.stop();for(var v:voices.values())v.complete(false);voices.clear();if(mic!=null){mic.level(0);mic.setContentDescription("Начать запись");mic.invalidate();}indicate(reason);}
 void toggle(){
  if(recording||preparing){cancel("Запись остановлена");return;}
  requestSession(mode);
 }
 void togglePeer(){
  if(recording||preparing){
   boolean alreadyPeer=sessionMode==OTHER;
   cancel("Запись остановлена");
   if(alreadyPeer)return;
  }
  requestSession(OTHER);
 }
 void requestSession(int who){
  sessionMode=who;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);return;}
  final int id=jobs.incrementAndGet(),lang=language;
  final boolean external=micExt(who),inHead=headOut(true),outHead=headOut(false);
  preparing=true;indicate("Готовлю офлайн-модели…");
  worker.execute(()->runSession(id,lang,who,external,inHead,outHead));
 }
 @Override public void onRequestPermissionsResult(int code,@NonNull String[] p,@NonNull int[] g){super.onRequestPermissionsResult(code,p,g);if(code==MIC_PERMISSION){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED&&resumed&&!settings)requestSession(sessionMode);else indicate("Разреши микрофон или набери фразу.");}}
 void post(int id,Runnable r){ui.post(()->{if(live(id))r.run();});}
 synchronized Translator translator(boolean incoming,int lang){
  String peer=OfflinePack.peerModel(LANG[lang]),from=incoming?peer:"ru",to=incoming?"ru":peer,key=from+"-"+to;
  return translators.computeIfAbsent(key,k->Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()));
 }
 void prepareTranslator(boolean incoming,int lang)throws Exception{Tasks.await(translator(incoming,lang).downloadModelIfNeeded(DOWNLOAD),90,TimeUnit.SECONDS);}
 void showPacks(){
  packScanOk=false;packNotice="";
  LinearLayout panel=sheet("Офлайн-пакеты");
  ScrollView sc=new ScrollView(this);sc.setFillViewport(false);
  packRows=vertical();packRows.setPadding(dp(2),dp(4),dp(2),dp(8));sc.addView(packRows);
  int maxHeight=Math.max(140,Math.min(432,getResources().getConfiguration().screenHeightDp-110));add(panel,sc,maxHeight,0);
  fillPacks();refreshPacks();
 }
 void refreshPacks(){
  RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class)
   .addOnSuccessListener(set->{
    readyModels.clear();for(TranslateRemoteModel m:set)readyModels.add(m.getLanguage());
    packScanOk=true;fillPacks();
   }).addOnFailureListener(e->{packScanOk=false;packNotice="Не удалось проверить сохранённые пакеты. Нужный язык всё равно можно выбрать.";fillPacks();});
 }
 void fillPacks(){
  if(packRows==null||isFinishing()||isDestroyed())return;
  packRows.removeAllViews();
  add(packRows,txt("Выбери нужный язык. Русский добавится автоматически. У путунхуа и кантонского общий пакет перевода текста.",14,FG,false),-2,0);
  for(int i=0;i<LANG.length;i++){
   final int n=i;String peer=OfflinePack.peerModel(LANG[i]);
   boolean ready=packScanOk&&OfflinePack.ready(readyModels,LANG[i]);
   boolean loading=loadingModels.contains(peer);
   LinearLayout row=horizontal();
   TextView label=txt(LABEL[n],15,FG,true);label.setPadding(0,0,dp(8),0);
   row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
   TextView action=target(ready?"Скачан":loading?"Скачиваю…":"Скачать",!ready&&!loading);
   action.setMinWidth(dp(98));action.setEnabled(!ready&&!loading);row.addView(action,new LinearLayout.LayoutParams(-2,dp(43)));
   action.setContentDescription(LABEL[n]+": "+(ready?"скачан":loading?"скачивается":"скачать"));
   action.setOnClickListener(v->downloadPack(n));
   add(packRows,row,56,4);
   line(packRows,0);
  }
  add(packRows,txt("Здесь скачивается перевод текста. Распознавание уже встроено, офлайн-голоса устанавливаются отдельно в Android.",13,FG,false),-2,12);
  if(!packNotice.isEmpty())add(packRows,txt(packNotice,13,ACC,true),-2,9);
 }
 void downloadPack(int lang){
  String key=OfflinePack.peerModel(LANG[lang]);
  if(!loadingModels.add(key))return;
  packNotice="";fillPacks();indicate("Скачиваю: "+LABEL[lang]);
  translator(false,lang).downloadModelIfNeeded(DOWNLOAD).addOnCompleteListener(result->{
   loadingModels.remove(key);
   if(isDestroyed()||isFinishing())return;
   if(result.isSuccessful()){
    packNotice="Скачан: "+LABEL[lang];indicate(packNotice);
    refreshPacks();
   }else{
    packNotice="Не скачалось: "+LABEL[lang]+". Проверь интернет и повтори.";
    indicate(packNotice);
   }
   fillPacks();
  });
 }
 void runSession(int id,int lang,int who,boolean external,boolean inHead,boolean outHead){
  String code=who==AUTO?"":who==OTHER?LANG[lang]:"ru";
  try{
   if(!live(id))return;
   if(who!=ME)prepareTranslator(true,lang);if(who!=OTHER)prepareTranslator(false,lang);
   if(!live(id))return;
   engine.ready(code);
   post(id,()->{preparing=false;recording=true;mic.setContentDescription("Остановить запись");mic.invalidate();indicate("Слушаю · "+MODES[who]);});
   while(live(id)){
    float[] piece=MicCapture.next(audio,external,()->live(id),n->post(id,()->mic.level(n)));
    if(piece==null||!live(id))return;
    long start=SystemClock.elapsedRealtime();
    post(id,()->{mic.level(0);indicate("Перевожу…");});
    SpeechEngine.Piece recognized=engine.decode(piece,code);String phrase=clean(recognized.text());
    int speaker=who==AUTO?Speaker.confirm(phrase,recognized.language(),LANG[lang]):who;
    if(who==AUTO&&speaker==0&&Speaker.looksEnglish(phrase,LANG[lang])){
     String english=clean(engine.decode(piece,"en").text());
     if(Speaker.agreesInEnglish(phrase,english,LANG[lang])){phrase=english;speaker=OTHER;}
    }
    if(who==AUTO&&speaker!=OTHER&&Speaker.language(recognized.language()).equals("ru")){
     String cand=clean(engine.decode(piece,"ru").text());
     if(Speaker.guess(cand,LANG[lang])==ME){phrase=cand;speaker=ME;}
    }
    if(speaker==OTHER&&who==AUTO&&lang==1&&!phrase.isBlank()){
     String cand=clean(engine.decode(piece,"yue").text());if(!cand.isBlank())phrase=cand;
    }
    if(!live(id))return;
    if(speaker==0||phrase.isBlank()){
     if(!phrase.isBlank()){Msg textOnly=new Msg(phrase,"",true,true,lang,true);post(id,()->{show(textOnly);indicate(LANG[lang].equals("en")?"Не определил язык. Для английского есть отдельная кнопка.":"Не определил язык. Можно выбрать говорящего вручную.");});}
     else post(id,()->indicate("Не расслышал. Повтори фразу."));
     continue;
    }
    boolean isIncoming=speaker==OTHER,toHeadset=isIncoming?inHead:outHead;
    Msg msg;
    try{
     msg=translate(phrase,isIncoming,toHeadset,lang);
     if(msg.textOnly())throw new IOException("Empty translation");
    }catch(InterruptedException e){Thread.currentThread().interrupt();return;}
    catch(Exception e){
     if(!live(id))return;
     Msg sourceOnly=new Msg(phrase,"",isIncoming,toHeadset,lang);
     post(id,()->{show(sourceOnly);indicate("Фразу распознал, но не перевёл. Проверь офлайн-пакеты.");});
     continue;
    }
    if(!live(id))return;
    long elapsed=SystemClock.elapsedRealtime()-start;
    post(id,()->{show(msg);indicate("Озвучиваю…");});
    boolean spoken=voice(msg,id);
    if(!live(id))return;
    post(id,()->indicate(spoken?"Слушаю · "+MODES[who]+" · "+String.format(Locale.forLanguageTag("ru"),"%.1f с до текста",elapsed/1000.0):"Слушаю · Не удалось озвучить, перевод на экране"));
   }
  }catch(IOException e){post(id,()->cancel(e.getMessage()));}
  catch(Exception|LinkageError e){post(id,()->cancel("Режим разговора не запустился. Проверь языковые пакеты и разрешение микрофона."));}
 }
 static String clean(String p){return VoiceTranscript.confirmedText(p);}
 Msg translate(String phrase,boolean incoming,boolean toHeadset,int lang)throws Exception{
  String raw=incoming&&lang==1?Speaker.normalizeYue(phrase):phrase;
  String result=Tasks.await(translator(incoming,lang).translate(raw),12,TimeUnit.SECONDS);
  if(!incoming&&lang==1)result=android.icu.text.Transliterator.getInstance("Simplified-Traditional").transliterate(result);
  return new Msg(phrase,result,incoming,toHeadset,lang);
 }
 void show(Msg m){messages.add(m);if(messages.size()>60)messages.remove(0);fillMessages(true);}
 Voice getVoice(Msg m){
  if(!ttsReady||tts==null)return null;
  Locale loc=Locale.forLanguageTag(m.incoming?"ru-RU":TTS[m.lang]);Set<Voice> v=tts.getVoices();if(v==null)return null;Voice best=null;
  for(Voice candidate:v){
   Locale p=candidate.getLocale();boolean ok=p.getLanguage().equals(loc.getLanguage());
   if(!m.incoming&&m.lang==1)ok=ok||p.getLanguage().equals("zh")&&p.getCountry().equals("HK");
   if(ok&&!candidate.isNetworkConnectionRequired()&&(best==null||p.equals(loc)&&!best.getLocale().equals(loc)||p.equals(best.getLocale())&&candidate.getQuality()>best.getQuality()))best=candidate;
  }return best;
 }
 boolean voice(Msg msg,int id){
  if(!live(id)||msg.textOnly()||msg.toHeadset&&AudioOut.headphones(audio)==null)return false;
  File f=null;String key=UUID.randomUUID().toString();
  try{
   f=File.createTempFile("spoken-",".wav",getCacheDir());File dest=f;CompletableFuture<Boolean> completion=new CompletableFuture<>();voices.put(key,completion);
   ui.post(()->{
    try{if(live(id)){Voice v=getVoice(msg);if(v!=null&&tts.setVoice(v)==TextToSpeech.SUCCESS&&tts.synthesizeToFile(msg.translation,new Bundle(),dest,key)==TextToSpeech.SUCCESS)return;}}
    catch(RuntimeException ignored){}
    completion.complete(false);
   });
   return completion.get(9,TimeUnit.SECONDS)&&live(id)&&AudioOut.play(audio,f,msg.toHeadset,()->live(id));
  }catch(Exception e){return false;}finally{voices.remove(key);if(f!=null)f.delete();}
 }
 void typeText(){
  if(recording||preparing)cancel("Запись остановлена");
  LinearLayout panel=sheet("Ввести фразу");
  int[] which={mode==OTHER?OTHER:ME};
  LinearLayout switcher=horizontal();
  TextView me=target("Мой ответ",which[0]==ME),they=target("Собеседник",which[0]==OTHER);
  switcher.addView(me,new LinearLayout.LayoutParams(0,dp(45),1));
  LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(0,dp(45),1);gap.leftMargin=dp(8);switcher.addView(they,gap);
  Runnable draw=()->{
   me.setBackground(bg(which[0]==ME?ACC:BG,20,which[0]!=ME));me.setTextColor(which[0]==ME?INK:FG);me.setSelected(which[0]==ME);
   they.setBackground(bg(which[0]==OTHER?ACC:BG,20,which[0]!=OTHER));they.setTextColor(which[0]==OTHER?INK:FG);they.setSelected(which[0]==OTHER);
  };
  me.setOnClickListener(v->{which[0]=ME;draw.run();});they.setOnClickListener(v->{which[0]=OTHER;draw.run();});draw.run();add(panel,switcher,45,7);
  EditText field=new EditText(this);
  field.setHint("Напиши фразу");field.setTextSize(18);field.setTextColor(FG);field.setHintTextColor(DIM);field.setHighlightColor(0xff51722a);
  field.setBackground(bg(BG,15,true));field.setPadding(dp(14),dp(11),dp(14),dp(10));field.setGravity(Gravity.TOP|Gravity.START);
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  field.setMaxLines(3);field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(500)});
  GradientDrawable caret=new GradientDrawable();caret.setColor(ACC);caret.setSize(dp(2),dp(20));field.setTextCursorDrawable(caret);
  add(panel,field,91,9);
  TextView go=target("Перевести с Google",true);go.setEnabled(false);go.setAlpha(.5f);add(panel,go,50,12);
  field.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence t,int a,int b,int c){}
   public void onTextChanged(CharSequence t,int a,int b,int c){boolean ready=!t.toString().isBlank();go.setEnabled(ready);go.setAlpha(ready?1f:.5f);}
   public void afterTextChanged(android.text.Editable e){}
  });
  go.setOnClickListener(v->{String value=field.getText().toString().strip();if(value.isBlank())return;closeSheet();typeRun(value,which[0]==OTHER);});
  field.requestFocus();
  field.post(()->{if(field.isAttachedToWindow())getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
 }
 void typeRun(String phrase,boolean inc){
  if(phrase.isBlank())return;if(phrase.length()>500){indicate("Введи не больше 500 символов.");return;}
  int id=jobs.incrementAndGet(),lang=language;boolean out=headOut(inc);indicate("Перевожу…");
  worker.execute(()->{try{if(!live(id))return;prepareTranslator(inc,lang);if(!live(id))return;Msg m=translate(phrase,inc,out,lang);post(id,()->show(m));boolean ok=voice(m,id);post(id,()->indicate(ok?"Перевод озвучен":"Перевод на экране"));}catch(Exception e){post(id,()->indicate("Проверь, загружен ли языковой пакет."));}});
 }
 void testTone(boolean headset){
  int id=jobs.incrementAndGet();indicate("Проверяю выход…");
  worker.execute(()->{File f=null;boolean ok=false;try{if(!live(id))return;f=File.createTempFile("test-tone-",".wav",getCacheDir());Wave.writeTest(f);ok=AudioOut.play(audio,f,headset,()->live(id));}catch(Exception ignored){}finally{if(f!=null)f.delete();}
    final boolean done=ok;post(id,()->indicate(done?(headset?"Сигнал направлен в наушники.":"Сигнал направлен в динамик."):"Выбранный аудиовыход не подтверждён."));});
 }
 @Override protected void onResume(){super.onResume();resumed=true;}
 @Override protected void onPause(){resumed=false;cancel("Нажми микрофон, чтобы начать");super.onPause();}
 @Override public void onBackPressed(){if(shade!=null)closeSheet();else if(settings)page(false);else super.onBackPressed();}
 @Override protected void onDestroy(){audio.unregisterAudioDeviceCallback(deviceWatcher);cancel("");if(tts!=null)tts.shutdown();worker.execute(()->{engine.close();synchronized(this){for(Translator t:translators.values())t.close();}});worker.shutdown();super.onDestroy();}
 class MicButton extends View{
  final Paint p=new Paint(3);float actual,smoothed;int frame;
  MicButton(){super(MainActivity.this);setClickable(true);setFocusable(true);}
  void level(float n){actual=Math.min(1f,(float)Math.sqrt(n*6));invalidate();}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f,r=dp(32);
   smoothed=motion()?.56f*smoothed+.44f*actual:0;frame++;
   if(recording&&smoothed>.04){
    p.setColor(ACC);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(dp(1.7f));
    for(int i=0;i<28;i++){double an=i*Math.PI/14.;float b=r+dp(5),end=b+dp(2+8*smoothed*(.55f+.45f*(float)Math.sin(i*1.83+frame*.13)));
     c.drawLine(x+b*(float)Math.cos(an),y+b*(float)Math.sin(an),x+end*(float)Math.cos(an),y+end*(float)Math.sin(an),p);}
    if(Math.abs(actual-smoothed)>.015f)postInvalidateOnAnimation();
   }
   p.setColor(isPressed()?0xffb4da61:ACC);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,r,p);p.setColor(INK);
   if(recording)c.drawRoundRect(x-dp(8),y-dp(8),x+dp(8),y+dp(8),dp(2),dp(2),p);
   else{c.drawRoundRect(x-dp(4),y-dp(13),x+dp(4),y+dp(3),dp(4),dp(4),p);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setStrokeCap(Paint.Cap.ROUND);
    c.drawArc(x-dp(8),y-dp(8),x+dp(8),y+dp(9),0,180,false,p);c.drawLine(x,y+dp(9),x,y+dp(13),p);c.drawLine(x-dp(4),y+dp(13),x+dp(4),y+dp(13),p);p.setStyle(Paint.Style.FILL);}
  }
 }
}
