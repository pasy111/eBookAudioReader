package pl.malcerz.ebookaudioreader;
import static pl.malcerz.ebookaudioreader.UiLanguage.tr;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.button.MaterialButton;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class MainActivity extends AppCompatActivity implements ReaderView.Listener, SettingsCallbacks, LibraryCallbacks {
    private static final int OPEN=42, AUDIO_FOLDER=43, LIMIT=BookImporter.MAX_FILE, PHOTO=44, PHOTO_PICK=45;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private ReaderView reader;
    private LinearLayout root, toolbar,coverPanel;
    private ImageView coverImage;
    private TextView coverTitle;
    private boolean coverSuppressed,coverVisible;
    private android.graphics.Bitmap shownCover;
    private TextView progressLabel,pageLabel;
    private ImageView playIcon,ttsIcon;
    private LinearLayout fontGroup;
    private View settingsPanel;
    private int settingsTab=SettingsScreenHost.TAB_READING;
    private int restoreSettings=-1;
    private final java.util.List<ImageView> toolbarImages=new java.util.ArrayList<>();
    private int barColor,barInk,groupColor,ttsColor,ttsInk;
    private AudiobookService audio;
    private final android.os.Handler ttsUi=new android.os.Handler(android.os.Looper.getMainLooper());
    private int spokenOffset=-1;
    private final Runnable ttsTick=new Runnable(){public void run(){refreshTts();ttsUi.postDelayed(this,150);}};
    private boolean audioBound;
    private String audioBookKey;
    private java.util.concurrent.atomic.AtomicBoolean syncStop;
    private AlertDialog syncDialog;
    private final android.content.ServiceConnection audioConnection=new android.content.ServiceConnection(){
        public void onServiceConnected(android.content.ComponentName name,android.os.IBinder binder){
            audio=((AudiobookService.LocalBinder)binder).service();
            if(audioBookKey!=null)audio.selectBook(audioBookKey);
            audio.setListener(MainActivity.this::updateAudioUi);
        }
        public void onServiceDisconnected(android.content.ComponentName name){audio=null;updateAudioUi();}
    };
    private String lastSearch="";
    private int searchOffset=-1;
    private boolean controlsVisible;
    private int active;
    private boolean simulate, loading;
    private boolean showingGuide;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        restoreSettings=state==null?-1:state.getInt("settingsTab",-1);
        DynamicColors.applyToActivityIfAvailable(this);
        prefs=getSharedPreferences("reader",MODE_PRIVATE);
        active=Math.max(0,Math.min(2,prefs.getInt("active",0)));
        simulate=prefs.getBoolean("simulate",false);
        WindowManager.LayoutParams params=getWindow().getAttributes();
        params.layoutInDisplayCutoutMode=Build.VERSION.SDK_INT>=30
            ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(params);
        if(Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        reader=new ReaderView(this,this);
        controlsVisible=state!=null && state.getBoolean("controlsVisible",false);
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MaterialColors.getColor(this,com.google.android.material.R.attr.colorSurface,0xffeeeeee));
        root.addView(reader,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,0,1f));
        coverPanel=new LinearLayout(this);coverPanel.setOrientation(LinearLayout.VERTICAL);coverPanel.setGravity(android.view.Gravity.CENTER);
        int cp=Math.round(reader.dp(16));coverPanel.setPadding(cp,cp,cp,cp);
        coverImage=new ImageView(this);coverImage.setScaleType(ImageView.ScaleType.FIT_CENTER);coverImage.setAdjustViewBounds(true);
        coverImage.setContentDescription(tr("Okładka audiobooka","Audiobook cover"));
        coverPanel.addView(coverImage,new LinearLayout.LayoutParams(-1,0,1f));
        coverTitle=new TextView(this);coverTitle.setGravity(android.view.Gravity.CENTER);coverTitle.setTextSize(15);
        coverTitle.setMaxLines(2);coverPanel.addView(coverTitle,new LinearLayout.LayoutParams(-1,-2));
        TextView backToText=new TextView(this);backToText.setText(tr("Dotknij okładki, aby wrócić do tekstu","Tap the cover to return to the text"));
        backToText.setGravity(android.view.Gravity.CENTER);backToText.setTextSize(12);backToText.setTextColor(0xff999999);
        coverPanel.addView(backToText,new LinearLayout.LayoutParams(-1,-2));
        coverPanel.setOnClickListener(v->{coverSuppressed=true;applyScreenMode();});
        coverPanel.setVisibility(View.GONE);
        root.addView(coverPanel,new LinearLayout.LayoutParams(-1,0,1f));
        toolbar=new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        toolbar.setPadding(Math.round(reader.dp(4)),0,Math.round(reader.dp(4)),0);
        toolbar.setElevation(0);
        pageLabel=toolbarText("…",tr("Numer strony","Page number"),1.45f);
        ttsIcon=toolbarIcon(R.drawable.ic_tts_play,tr("Czytaj na głos (TTS)","Read aloud (TTS)"),this::toggleTts,this::ttsMenu);
        toolbarIcon(R.drawable.ic_open,tr("Biblioteka książek","Book library"),this::libraryDialog,this::openBook);
        toolbarIcon(R.drawable.ic_photo,tr("Synchronizacja z czytnikiem (zdjęcie strony / to miejsce na czytniku)","Sync with the e-reader (page photo / this place on the e-reader)"),this::photoMenu,this::takePagePhoto);
        toolbarIcon(R.drawable.ic_profile,tr("Zmień profil","Switch profile"),this::chooseProfile,this::editProfile);
        toolbarIcon(R.drawable.ic_settings,tr("Ustawienia","Settings"),()->openSettings(SettingsScreenHost.TAB_READING),null);
        toolbarIcon(R.drawable.ic_search,tr("Szukaj w tekście","Search text"),this::searchDialog,null);
        toolbarIcon(R.drawable.ic_audio_menu,tr("Menu audiobooka","Audiobook menu"),this::audioMenu,null);
        playIcon=toolbarIcon(R.drawable.ic_audio_play,tr("Odtwarzaj audiobook","Play audiobook"),this::toggleAudio,null);
        progressLabel=toolbarText("0,0%",tr("Procent czytania","Reading percentage"),1.25f);
        root.addView(toolbar,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,Math.round(reader.dp(48))));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            applyInsets(insets);
            root.post(this::updatePageReference);
            return insets;
        });
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(true);
        root.addOnLayoutChangeListener((v,l,t,rr,b,ol,ot,orr,ob)->updatePageReference());
        setContentView(root);
        reader.setProfile(Profile.load(prefs,active));
        reader.setSimulate(simulate);
        reader.setPocketLayout(prefs.getFloat("pocket.chars",PocketBookPages.DEFAULT_CHARS_PER_LINE),prefs.getFloat("pocket.lines",PocketBookPages.DEFAULT_LINES_PER_PAGE));
        String current=prefs.getString("current","");
        boolean legacy=new File(getFilesDir(),Library.TEXT).isFile();
        if(legacy||Library.exists(this,current)) {reader.setBook("",0);loadBook(legacy?null:current);}
        else {showingGuide=true;controlsVisible=true;reader.setBook(UserGuide.load(this),0);setAudioBook("guide");}
        applyScreenMode();
        audioBound=bindService(new Intent(this,AudiobookService.class),audioConnection,BIND_AUTO_CREATE);
        if(!loading)restoreSettingsIfNeeded();
    }
    private void selectable(View v){
        android.util.TypedValue value=new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground,value,true);
        if(value.resourceId!=0)v.setBackgroundResource(value.resourceId);
        v.setClickable(true);v.setFocusable(true);
    }
    private TextView toolbarText(String text,String description,float weight){
        TextView label=new TextView(this);label.setText(text);label.setTextColor(MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnSurface,0xff222222));
        label.setGravity(android.view.Gravity.CENTER);label.setSingleLine(true);label.setIncludeFontPadding(false);
        label.setAutoSizeTextTypeUniformWithConfiguration(8,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        label.setContentDescription(description);selectable(label);
        label.setOnClickListener(v->positionDialog());label.setOnLongClickListener(v->{moreMenu();return true;});
        toolbar.addView(label,new LinearLayout.LayoutParams(0,-1,weight));return label;
    }
    private ImageView toolbarIcon(int res,String description,Runnable action,Runnable longAction){
        return addToolbarIcon(toolbar,res,description,action,longAction);
    }
    private ImageView addToolbarIcon(LinearLayout parent,int res,String description,Runnable action,Runnable longAction){
        ImageView image=new ImageView(this);image.setImageResource(res);
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);image.setPadding(0,0,0,0);
        image.setContentDescription(description);image.setTooltipText(description);selectable(image);
        image.setOnClickListener(v->action.run());
        if(longAction!=null)image.setOnLongClickListener(v->{longAction.run();return true;});
        parent.addView(image,new LinearLayout.LayoutParams(0,-1,1f));toolbarImages.add(image);return image;
    }
    private void updateProgress(){
        if(progressLabel==null||pageLabel==null||reader==null)return;
        String value=String.format(UiLanguage.locale(),"%.1f%%",reader.progressPercent());
        String page=reader.pageLabel();
        pageLabel.setText(page);pageLabel.setContentDescription(tr("Strona ","Page ")+page);
        progressLabel.setText(value);progressLabel.setContentDescription(tr("Postęp ","Progress ")+value);
    }
    private void setAudioBook(String key){
        if(audioBookKey!=null&&!audioBookKey.equals(key))ReaderTts.stop(this);
        audioBookKey=key;if(audio!=null)audio.selectBook(key);
    }
    private boolean updateCoverUi(){
        if(coverPanel==null)return false;
        boolean playing=audio!=null&&audio.playing();
        if(!playing)coverSuppressed=false;
        android.graphics.Bitmap art=playing?audio.cover():null;
        boolean show=playing&&art!=null&&!coverSuppressed&&settingsPanel==null&&libraryPanel==null;
        boolean changed=coverVisible!=show;
        if(show&&changed)controlsVisible=true;
        coverVisible=show;
        if(shownCover!=art){shownCover=art;coverImage.setImageBitmap(art);}
        if(show){coverPanel.setBackgroundColor(barColor);coverTitle.setTextColor(barInk);coverTitle.setText(audio.currentTitle());}
        coverPanel.setVisibility(show?View.VISIBLE:View.GONE);
        reader.setVisibility(!show&&settingsPanel==null&&libraryPanel==null?View.VISIBLE:View.GONE);
        return changed;
    }
    private void updateTransport(){
        if(playIcon!=null){
            boolean playing=audio!=null&&audio.playing();
            playIcon.setImageResource(playing?R.drawable.ic_audio_pause:R.drawable.ic_audio_play);
            playIcon.setContentDescription(playing?tr("Wstrzymaj audiobook","Pause audiobook"):tr("Odtwarzaj audiobook","Play audiobook"));
        }
        if(ttsIcon!=null){
            boolean speaking=ReaderTts.busy(this);
            ttsIcon.setImageResource(speaking?R.drawable.ic_tts_stop:R.drawable.ic_tts_play);
            ttsIcon.setContentDescription(speaking?tr("Zatrzymaj TTS","Stop TTS"):tr("Czytaj na głos (TTS); przytrzymaj, aby otworzyć ustawienia","Read aloud (TTS); hold to open settings"));
        }
    }
    private void updateAudioUi(){
        updateTransport();
        if(updateCoverUi())applyScreenMode();
    }
    private void stopTts(){
        boolean wasBook=ReaderTts.isBook(this,audioBookKey)&&ReaderTts.busy(this);
        ReaderTts.stop(this);
        if(wasBook&&spokenOffset>=0)reader.jumpToSync(spokenOffset);
        updateTransport();
    }
    private void toggleTts(){
        if(loading||syncStop!=null)return;
        if(ReaderTts.busy(this)){stopTts();return;}
        if(audio!=null)audio.pause();
        spokenOffset=-1;
        ReaderTts.start(this,reader.syncText(),reader.getAnchor(),audioBookKey==null?"demo":audioBookKey);
        updateTransport();
    }
    private void toggleAudio(){
        if(audio==null||loading||audioBookKey==null||syncStop!=null)return;
        if(audio.tracks().isEmpty()){audioMenu();return;}
        if(!audio.playing()&&ReaderTts.busy(this))stopTts();
        audio.toggle();updateTransport();
    }
    private void refreshTts(){
        if(reader==null)return;
        if(!loading&&ReaderTts.isBook(this,audioBookKey)&&ReaderTts.busy(this)){
            int a=ReaderTts.wordStart(this),b=ReaderTts.wordEnd(this);
            if(a>=0&&b>a&&a!=spokenOffset){spokenOffset=a;reader.showSpeech(a,b);if(!showingGuide)prefs.edit().putInt("offset",a).remove("visualOffset").apply();}
        }
        String error=ReaderTts.error(this);
        if(error!=null&&(settingsPanel==null||settingsTab!=SettingsScreenHost.TAB_VOICE)){ReaderTts.clearError(this);new MaterialAlertDialogBuilder(this).setTitle(tr("Czytanie na głos","Read aloud")).setMessage(error).setPositiveButton("OK",null).show();}
        updateTransport();
        if(updateCoverUi())applyScreenMode();
    }
    private void ttsMenu(){
        if(loading)return;
        String[] items={tr("Czytaj e-book od bieżącego miejsca","Read e-book from current position"),tr("Wstrzymaj czytanie","Stop reading"),tr("Czytaj własny tekst","Read your own text"),tr("Głosy i ustawienia TTS","Voices and TTS settings")};
        new MaterialAlertDialogBuilder(this).setTitle(tr("Czytanie na głos","Read aloud")).setItems(items,(d,i)->{
            switch(i){
                case 0 -> {if(audio!=null)audio.pause();spokenOffset=-1;ReaderTts.start(this,reader.syncText(),reader.getAnchor(),audioBookKey==null?"demo":audioBookKey);}
                case 1 -> stopTts();
                case 2 -> {android.widget.EditText input=new androidx.appcompat.widget.AppCompatEditText(this);input.setHint(tr("Wpisz lub wklej tekst","Type or paste text"));input.setMinLines(5);input.setGravity(android.view.Gravity.TOP);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    new MaterialAlertDialogBuilder(this).setTitle(tr("Czytaj tekst","Read text")).setView(input).setNegativeButton(tr("Anuluj","Cancel"),null).setPositiveButton(tr("Czytaj","Read"),(a,b)->{String text=input.getText().toString();if(!text.trim().isEmpty()){if(audio!=null)audio.pause();spokenOffset=-1;ReaderTts.startText(this,text);}}).show();}
                case 3 -> openSettings(SettingsScreenHost.TAB_VOICE);
            }
        }).setNegativeButton(tr("Zamknij","Close"),null).show();
    }
    private void chooseAudioFolder(){
        if(loading||audioBookKey==null)return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,AUDIO_FOLDER);
    }
    private static String audioTime(long ms){
        long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,(s/60)%60,s%60);
    }
    private void audioMenu(){openSettings(SettingsScreenHost.TAB_AUDIO);}
    private void sync(boolean toAudio){sync(toAudio,false,-1);}
    private void sync(boolean toAudio,boolean calibration){sync(toAudio,calibration,-1);}
    private void sync(boolean toAudio,boolean calibration,int from){
        if(syncStop!=null||audio==null||audio.tracks().isEmpty()||loading)return;
        String model=getSharedPreferences("whisper",MODE_PRIVATE).getString("model_uri","");
        if(model.isEmpty()){Toast.makeText(this,tr("Wybierz model Whisper","Select Whisper model"),Toast.LENGTH_LONG).show();startActivity(new Intent(this,WhisperSettingsActivity.class));return;}
        ReaderTts.stop(this);audio.pause();
        final String key=audioBookKey,book=reader.syncText();
        final int offset=from>=0?from:reader.getAnchor(),pageEnd=from>=0?Math.min(book.length(),Math.max(reader.visibleEnd(),from+1500)):reader.visibleEnd(),track=audio.index();
        final long time=audio.position();
        final java.util.List<AudiobookService.Track> tracks=new java.util.ArrayList<>(audio.tracks());
        final java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
        syncStop=stop;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(20));panel.setPadding(pad,pad,pad,pad);
        TextView status=new TextView(this);status.setText(tr("Przygotowanie…","Preparing…"));panel.addView(status);
        ProgressBar busy=new ProgressBar(this);panel.addView(busy,new LinearLayout.LayoutParams(-1,Math.round(reader.dp(36))));
        AlertDialog d=new MaterialAlertDialogBuilder(this).setTitle(calibration?tr("Kalibracja audiobooka","Audiobook calibration"):toAudio?tr("Czytanie → słuchanie","Reading → listening"):tr("Słuchanie → czytanie","Listening → reading"))
            .setView(panel).setCancelable(false).setNegativeButton(tr("Anuluj","Cancel"),null).create();
        syncDialog=d;d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(b->{
            WhisperJobs.cancel(stop);status.setText(tr("Anulowanie…","Cancelling…"));b.setEnabled(false);
        }));d.show();
        WhisperJobs.submit(stop,()->{
            BookSync.Result result=null;BookSync.Calibration calibrated=null;String error=null;
            try{
                BookSync.Update update=message->runOnUiThread(()->{if(!isDestroyed()&&syncStop==stop)status.setText(message);});
                if(calibration)calibrated=BookSync.calibrate(getApplicationContext(),key,book,tracks,Uri.parse(model),stop,update);
                else result=BookSync.run(getApplicationContext(),key,book,offset,pageEnd,tracks,track,time,Uri.parse(model),toAudio,stop,update);
            }
            catch(Throwable e){error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
            final BookSync.Result found=result;final BookSync.Calibration calibrationResult=calibrated;final String failure=error;
            runOnUiThread(()->{
                if(isDestroyed()||syncStop!=stop)return;
                syncStop=null;syncDialog=null;d.dismiss();
                if(stop.get())return;
                if(calibrationResult!=null){
                    new MaterialAlertDialogBuilder(this).setTitle(tr("Kalibracja audiobooka","Audiobook calibration")).setMessage(calibrationResult.summary())
                        .setPositiveButton("OK",null).show();return;
                }
                if(found==null){new MaterialAlertDialogBuilder(this).setTitle(tr("Synchronizacja","Synchronization")).setMessage(failure)
                    .setPositiveButton("OK",null).show();return;}
                if(!java.util.Objects.equals(key,audioBookKey)||audio==null||!audio.tracks().equals(tracks))return;
                if(toAudio)audio.jumpToAudio(found.track(),found.ms());else reader.jumpToSync(found.offset());
                controlsVisible=false;applyScreenMode();
                new MaterialAlertDialogBuilder(this).setTitle(tr("Zsynchronizowano","Synchronized"))
                    .setMessage(found.phrase()+"\n\n"+(toAudio?tracks.get(found.track()).name()+" · "+audioTime(found.ms()):tr("Pozycja tekstu: ","Text position: ")+reader.pageLabel()))
                    .setPositiveButton("OK",null).show();
            });
        });
    }
    @Override public void paginationChanged(){updateProgress();}
    private void updatePageReference(){
        if(root==null||reader==null)return;
        android.view.WindowInsets insets=root.getRootWindowInsets();
        java.util.ArrayList<Slots.Hole> holes=new java.util.ArrayList<>();
        android.view.DisplayCutout cutout=insets==null?null:insets.getDisplayCutout();
        int[] loc=new int[2];root.getLocationOnScreen(loc);
        if(cutout!=null)for(android.graphics.Rect rect:cutout.getBoundingRects()){
            boolean round=rect.width()>0&&rect.height()>0
              &&rect.width()<=rect.height()*1.7f&&rect.height()<=rect.width()*1.7f
              &&(rect.left>0&&rect.right<getResources().getDisplayMetrics().widthPixels
                ||rect.top>0&&rect.bottom<getResources().getDisplayMetrics().heightPixels);
            holes.add(new Slots.Hole(rect.left-loc[0],rect.top-loc[1],rect.right-loc[0],rect.bottom-loc[1],round));
        }
        reader.setPageReference(root.getWidth(),root.getHeight(),holes);
    }
    @Override public void fontGrayChanged(int gray){
        prefs.edit().putInt("profile."+active+".gray",gray).apply();
    }
    @Override public void fontSizeChanged(float size){
        Profile p=Profile.load(prefs,active);p.size=size;p.save(prefs,active);updateProgress();
    }
    private void restoreSettingsIfNeeded(){if(restoreSettings>=0){int tab=restoreSettings;restoreSettings=-1;root.post(()->{if(!isDestroyed())openSettings(tab);});}}
    private void openSettings(int tab){
        if(loading||syncStop!=null)return;
        closeLibrary();
        if(settingsPanel!=null)closeSettings();
        controlsVisible=true;settingsTab=tab;
        settingsPanel=SettingsScreenHost.create(this,this,tab);
        root.addView(settingsPanel,new LinearLayout.LayoutParams(-1,0,1));
        reader.setVisibility(View.GONE);coverPanel.setVisibility(View.GONE);toolbar.setVisibility(View.GONE);
        applyScreenMode();
    }
    private void closeSettings(){
        if(settingsPanel==null)return;
        SettingsScreenHost.close(this);
        root.removeView(settingsPanel);settingsPanel=null;
        reader.setVisibility(View.VISIBLE);applyScreenMode();
    }
    // SettingsCallbacks
    @Override public void closeSettingsScreen(){closeSettings();}
    @Override public void showGuideScreen(){closeSettings();showGuide();}
    @Override public void selectLanguage(boolean english){
        if(english==UiLanguage.english())return;
        if(showingGuide)ReaderTts.stop(this);
        UiLanguage.select(this,english);recreate();
    }
    @Override public void settingsTabChanged(int tab){
        settingsTab=tab;
        if(tab==SettingsScreenHost.TAB_VOICE){if(audio!=null)audio.pause();ReaderTts.stop(this);}
    }
    @Override public int activeProfile(){return active;}
    @Override public void selectProfile(int index){
        active=index;prefs.edit().putInt("active",active).apply();reader.setProfile(Profile.load(prefs,active));updateProgress();
    }
    @Override public Profile loadProfile(int index){return Profile.load(prefs,index);}
    @Override public void applyProfile(int index,Profile profile){
        if(profile.name==null||profile.name.trim().isEmpty())profile.name=tr("Profil ","Profile ")+(index+1);
        profile.save(prefs,index);
        if(index==active){reader.setProfile(profile);updateProgress();}
    }
    @Override public boolean cutoutSimulation(){return simulate;}
    @Override public void setCutoutSimulation(boolean on){simulate=on;prefs.edit().putBoolean("simulate",on).apply();reader.setSimulate(on);}
    @Override public AudiobookService audiobook(){return audioBookKey==null?null:audio;}
    @Override public void chooseAudio(){chooseAudioFolder();}
    @Override public String whisperStatus(){return WhisperResident.status();}
    @Override public String whisperModelUri(){return getSharedPreferences("whisper",MODE_PRIVATE).getString("model_uri","");}
    @Override public void useWhisperFile(String path){
        SharedPreferences w=getSharedPreferences("whisper",MODE_PRIVATE);
        String old=w.getString("model_uri",""),uri=Uri.fromFile(new File(path)).toString();
        w.edit().putString("model_uri",uri).putString("model_name",new File(path).getName()).apply();
        if(!old.equals(uri)&&old.startsWith("content:"))try{getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
        WhisperJobs.preload(this);
    }
    @Override public void chooseWhisperModel(){startActivity(new Intent(this,WhisperSettingsActivity.class));}
    @Override public void syncAudio(boolean toAudio){closeSettings();sync(toAudio);}
    @Override public void calibrateAudio(){closeSettings();sync(false,true);}
    @Override public void showAudioCover(){coverSuppressed=false;closeSettings();}
    private void changeFont(int delta) {
        if(loading) return;
        Profile p=Profile.load(prefs,active);
        p.size=Math.max(12,Math.min(40,p.size+delta));
        p.save(prefs,active);
        reader.setProfile(p);
        updateProgress();
    }
    private void positionDialog() {
        if(loading||!reader.hasContent()) return;
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(16));panel.setPadding(pad,pad,pad,pad);
        TextView hint=new TextView(this); hint.setText(tr("Pozycja w książce (0–100%)","Book position (0–100%)"));
        panel.addView(hint);
        EditText input=new androidx.appcompat.widget.AppCompatEditText(this);
        input.setSingleLine(true); input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(String.format(Locale.ROOT,"%.1f",reader.progressPercent()));
        panel.addView(input);
        SeekBar seek=new androidx.appcompat.widget.AppCompatSeekBar(this);seek.setMax(1000);
        seek.setProgress((int)Math.round(reader.progressPercent()*10));
        panel.addView(seek);
        TextView pageHint=new TextView(this);pageHint.setText(reader.pageHint());panel.addView(pageHint);
        EditText pageInput=new androidx.appcompat.widget.AppCompatEditText(this);pageInput.setSingleLine(true);pageInput.setHint(tr("Numer strony","Page number"));
        pageInput.setInputType(reader.hasPublisherPages()?android.text.InputType.TYPE_CLASS_TEXT:android.text.InputType.TYPE_CLASS_NUMBER);
        String current=reader.pageLabel().split("/")[0];if(!current.equals("…")&&!current.equals("—"))pageInput.setText(current);
        panel.addView(pageInput);
        Button pocket=new MaterialButton(this);pocket.setText(tr("Dopasuj do PocketBooka","Match PocketBook"));panel.addView(pocket);
        final boolean[] syncing={false};
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int progress,boolean user) {
                if(!user||syncing[0])return;
                syncing[0]=true;input.setText(String.format(Locale.ROOT,"%.1f",progress/10.0));syncing[0]=false;
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                if(syncing[0])return;
                try { double v=Double.parseDouble(s.toString().replace(',','.')); if(v>=0&&v<=100)seek.setProgress((int)Math.round(v*10)); }catch(NumberFormatException ignored){}
            }
            public void afterTextChanged(android.text.Editable e){}
        });
        AlertDialog d=new MaterialAlertDialogBuilder(this).setTitle(tr("Przejdź do pozycji","Go to position")).setView(panel)
                .setNegativeButton(tr("Anuluj","Cancel"),null).setNeutralButton(tr("Strona","Page"),null).setPositiveButton("%",null).create();
        pocket.setOnClickListener(v->{d.dismiss();pocketCalibration();});
        d.setOnShowListener(v->{
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->{
                if(!reader.jumpPage(pageInput.getText().toString())){pageInput.setError(tr("Brak strony lub indeks jeszcze się oblicza","Page unavailable or index still being calculated"));pageHint.setText(reader.pageHint());return;}
                searchOffset=-1;controlsVisible=false;applyScreenMode();d.dismiss();
            });
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try {
                double percent=Double.parseDouble(input.getText().toString().trim().replace(',','.'));
                if(!Double.isFinite(percent)||percent<0||percent>100)throw new NumberFormatException();
                searchOffset=-1;reader.jumpPercent(percent);
                controlsVisible=false;applyScreenMode();d.dismiss();
            } catch(NumberFormatException ex){input.setError(tr("Podaj liczbę od 0 do 100","Enter a number from 0 to 100"));}
        });});
        d.show();
    }
    /** Fits page numbers to a PocketBook: its page count for this book and, optionally, its page here. */
    private void pocketCalibration(){
        if(loading||!reader.hasContent())return;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(16));panel.setPadding(pad,pad,pad,pad);
        TextView hint=new TextView(this);hint.setText(tr("Otwórz tę samą książkę na PocketBooku z ustawieniami, których używasz. Podaj liczbę wszystkich stron, a dla większej dokładności także numer strony PocketBooka w miejscu, w którym jesteś teraz. Ustawienie obowiązuje dla kolejnych książek.",
            "Open the same book on the PocketBook with the settings you use. Enter its total page count and, for better accuracy, the PocketBook page at the place you are now. The fit is kept for other books."));
        panel.addView(hint);
        EditText total=new androidx.appcompat.widget.AppCompatEditText(this);total.setSingleLine(true);total.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        total.setHint(tr("Liczba stron w PocketBooku","PocketBook page count"));panel.addView(total);
        EditText current=new androidx.appcompat.widget.AppCompatEditText(this);current.setSingleLine(true);current.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        current.setHint(tr("Strona PocketBooka tutaj (opcjonalnie)","PocketBook page here (optional)"));panel.addView(current);
        AlertDialog d=new MaterialAlertDialogBuilder(this).setTitle(tr("Strony jak w PocketBooku","PocketBook pages")).setView(panel)
            .setNegativeButton(tr("Anuluj","Cancel"),null).setNeutralButton(tr("Domyślne","Defaults"),null).setPositiveButton(tr("Dopasuj","Fit"),null).create();
        d.setOnShowListener(v->{
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->{
                prefs.edit().remove("pocket.chars").remove("pocket.lines").apply();
                reader.setPocketLayout(PocketBookPages.DEFAULT_CHARS_PER_LINE,PocketBookPages.DEFAULT_LINES_PER_PAGE);updateProgress();d.dismiss();
            });
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
                int pages,here=0;
                try{pages=Integer.parseInt(total.getText().toString().trim());if(pages<1)throw new NumberFormatException();}
                catch(NumberFormatException e){total.setError(tr("Podaj liczbę stron","Enter the page count"));return;}
                String h=current.getText().toString().trim();
                if(!h.isEmpty())try{here=Integer.parseInt(h);if(here<1||here>pages)throw new NumberFormatException();}
                catch(NumberFormatException e){current.setError(tr("Strona od 1 do ","Page from 1 to ")+pages);return;}
                final int fixedPages=pages,fixedHere=here;
                b.setEnabled(false);
                java.util.function.Supplier<float[]> task=reader.pocketCalibration(fixedPages,fixedHere);
                io.execute(()->{
                    float[] fit=task.get();
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        if(fit==null){b.setEnabled(true);total.setError(tr("Nie da się dopasować tej liczby stron","This page count cannot be matched"));return;}
                        prefs.edit().putFloat("pocket.chars",fit[0]).putFloat("pocket.lines",fit[1]).apply();
                        reader.setPocketLayout(fit[0],fit[1]);updateProgress();d.dismiss();
                        Toast.makeText(this,String.format(UiLanguage.locale(),tr("Dopasowano: %.1f znaku w wierszu, %.1f wiersza na stronę","Fitted: %.1f characters per line, %.1f lines per page"),fit[0],fit[1]),Toast.LENGTH_LONG).show();
                    });
                });
            });
        });
        d.show();
    }
    private void searchDialog() {
        if(loading||reader.length()==0)return;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(16));panel.setPadding(pad,pad,pad,pad);
        EditText input=new androidx.appcompat.widget.AppCompatEditText(this);input.setSingleLine(true);
        input.setHint(tr("Słowo lub fraza","Word or phrase"));input.setText(lastSearch);panel.addView(input);
        TextView result=new TextView(this);panel.addView(result);
        AlertDialog d=new MaterialAlertDialogBuilder(this).setTitle(tr("Szukaj w książce","Search in book")).setView(panel)
                .setNegativeButton(tr("Zamknij","Close"),null).setNeutralButton(tr("Wstecz","Back"),null)
                .setPositiveButton(tr("Dalej","Next"),null).create();
        java.util.function.Consumer<Boolean> find=forward->{
            String query=input.getText().toString().trim();
            if(query.isEmpty()){input.setError(tr("Wpisz szukaną frazę","Enter search phrase"));return;}
            if(!query.equals(lastSearch)){searchOffset=-1;lastSearch=query;}
            int from=searchOffset<0?reader.getAnchor():searchOffset+(forward?1:-1);
            int found=reader.findText(query,from,forward);
            if(found<0){result.setText(tr("Nie znaleziono frazy w książce.","Phrase not found in book."));return;}
            searchOffset=found;
            reader.showMatch(found,query.length());
            // Reflow the reader immediately; the dialog can be reopened for the next match.
            controlsVisible=false;applyScreenMode();d.dismiss();
        };
        d.setOnShowListener(v->{
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->find.accept(true));
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->find.accept(false));
        });
        d.show();
    }
    private void applyInsets(WindowInsets insets) {
        if(root==null) return;
        int left=0,top=0,right=0,bottom=0;
        if(controlsVisible && insets!=null) {
            if(Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets bars=insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                left=bars.left; top=bars.top; right=bars.right; bottom=bars.bottom;
            } else {
                left=insets.getStableInsetLeft(); top=insets.getStableInsetTop();
                right=insets.getStableInsetRight(); bottom=insets.getStableInsetBottom();
                android.view.DisplayCutout c=insets.getDisplayCutout();
                if(c!=null) {
                    left=Math.max(left,c.getSafeInsetLeft());
                    top=Math.max(top,c.getSafeInsetTop());
                    right=Math.max(right,c.getSafeInsetRight());
                    bottom=Math.max(bottom,c.getSafeInsetBottom());
                }
            }
        }
        if(root.getPaddingLeft()!=left||root.getPaddingTop()!=top||
                root.getPaddingRight()!=right||root.getPaddingBottom()!=bottom)
            root.setPadding(left,top,right,bottom);
    }
    private android.graphics.drawable.Drawable rounded(int color,float radius){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color);d.setCornerRadius(reader.dp(radius));return d;
    }
    private void applyReaderChrome(){
        if(root==null||toolbar==null)return;
        Profile p=Profile.load(prefs,active);
        boolean dark=androidx.core.graphics.ColorUtils.calculateLuminance(p.bg)<.30;
        boolean themeDark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int surface=MaterialColors.getColor(this,com.google.android.material.R.attr.colorSurface,0xffeeeeee);
        int onSurface=MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnSurface,0xff222222);
        int container=MaterialColors.getColor(this,com.google.android.material.R.attr.colorSecondaryContainer,0xffdce2f5);
        int primary=MaterialColors.getColor(this,com.google.android.material.R.attr.colorPrimaryContainer,0xffdce2f5);
        int onPrimary=MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnPrimaryContainer,0xff182349);
        if(dark!=themeDark){
            if(Build.VERSION.SDK_INT>=31){
                surface=getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_50);
                onSurface=getColor(dark?android.R.color.system_neutral1_100:android.R.color.system_neutral1_900);
                container=getColor(dark?android.R.color.system_neutral2_800:android.R.color.system_neutral2_100);
                primary=getColor(dark?android.R.color.system_accent1_700:android.R.color.system_accent1_100);
                onPrimary=getColor(dark?android.R.color.system_accent1_100:android.R.color.system_accent1_900);
            }else{
                surface=dark?0xff202124:0xfff3f0f7;onSurface=dark?0xffe6e1e5:0xff25232a;
                container=dark?0xff37343c:0xffe4deea;primary=dark?0xff4b3b71:0xffe9ddff;onPrimary=dark?0xfff2e7ff:0xff24133f;
            }
        }
        barColor=surface;barInk=onSurface;groupColor=container;ttsColor=primary;ttsInk=onPrimary;
        root.setBackgroundColor(barColor);toolbar.setBackgroundColor(barColor);
        if(pageLabel!=null)pageLabel.setTextColor(barInk);if(progressLabel!=null)progressLabel.setTextColor(barInk);
        for(ImageView icon:toolbarImages)icon.setColorFilter(icon==ttsIcon?ttsInk:barInk);
        if(fontGroup!=null)fontGroup.setBackground(rounded(groupColor,18));
        if(ttsIcon!=null){
            android.graphics.drawable.InsetDrawable inset=new android.graphics.drawable.InsetDrawable(rounded(ttsColor,18),Math.round(reader.dp(2)),Math.round(reader.dp(6)),Math.round(reader.dp(2)),Math.round(reader.dp(6)));
            ttsIcon.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33000000),inset,null));
        }
    }
    private void applyScreenMode() {
        if(root==null) return;
        applyReaderChrome();
        updateCoverUi();
        if(settingsPanel!=null||libraryPanel!=null){barColor=MaterialColors.getColor(this,com.google.android.material.R.attr.colorSurface,0xffeeeeee);root.setBackgroundColor(barColor);}
        boolean lightBars=androidx.core.graphics.ColorUtils.calculateLuminance(barColor)>.45;
        toolbar.setVisibility(controlsVisible&&settingsPanel==null&&libraryPanel==null?View.VISIBLE:View.GONE);
        updateProgress();
        if(Build.VERSION.SDK_INT>=30) {
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null) {
                c.setSystemBarsBehavior(controlsVisible
                        ?WindowInsetsController.BEHAVIOR_DEFAULT
                        :WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(controlsVisible) {
                    c.setSystemBarsAppearance(
                        lightBars?(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS):0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    c.show(WindowInsets.Type.systemBars());
                } else c.hide(WindowInsets.Type.systemBars());
            }
        } else {
            int layout=View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            getWindow().getDecorView().setSystemUiVisibility(controlsVisible
                ?layout|(lightBars?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0)
                :layout|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
        applyInsets(root.getRootWindowInsets());
        root.requestApplyInsets();
        root.post(this::updatePageReference);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus && root!=null) applyScreenMode();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("controlsVisible",controlsVisible);
        state.putInt("settingsTab",settingsPanel==null?-1:settingsTab);
        super.onSaveInstanceState(state);
    }
    @Override protected void onResume(){super.onResume();WhisperJobs.preload(this);ttsUi.removeCallbacks(ttsTick);ttsUi.post(ttsTick);}
    @Override protected void onPause(){ttsUi.removeCallbacks(ttsTick);super.onPause();}
    @Override public void onBackPressed() {
        if(settingsPanel!=null){closeSettings();return;}
        if(libraryPanel!=null){closeLibrary();return;}
        if(controlsVisible) { controlsVisible=false; applyScreenMode(); }
        else super.onBackPressed();
    }
    @Override public boolean controlsShown(){return controlsVisible&&settingsPanel==null&&libraryPanel==null;}
    @Override public void position(int offset) {
        if(!showingGuide&&audioBookKey!=null&&!"guide".equals(audioBookKey))
            prefs.edit().putInt("offset."+audioBookKey,offset).putInt("visual."+audioBookKey,reader.visualAnchor()).putFloat("progress."+audioBookKey,(float)reader.progressPercent()).apply();
        updateProgress();
    }
    /** Long press on a word: start reading aloud or the audiobook from that word. */
    @Override public void word(String word,int start,int end) {
        if(loading||syncStop!=null)return;
        reader.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        boolean hasAudio=audio!=null&&!audio.tracks().isEmpty()&&!showingGuide;
        String context=PageFinder.openingWords(reader.syncText(),start,9);
        java.util.ArrayList<SheetAction> read=new java.util.ArrayList<>();
        read.add(new SheetAction("tts",tr("Czytaj na głos od tego miejsca","Read aloud from here"),tr("Lektor Reverb zacznie od tego słowa","The Reverb voice starts at this word"),true,true,()->readFrom(start)));
        if(hasAudio)read.add(new SheetAction("audio",tr("Słuchaj audiobooka od tego miejsca","Play the audiobook from here"),tr("Whisper znajdzie to słowo w nagraniu","Whisper finds this word in the recording"),true,false,()->syncFrom(start)));
        else if(!showingGuide)read.add(new SheetAction("folder",tr("Słuchaj audiobooka od tego miejsca","Play the audiobook from here"),tr("Najpierw wybierz folder z nagraniem","Choose the recording folder first"),true,false,()->openSettings(SettingsScreenHost.TAB_AUDIO)));
        java.util.ArrayList<SheetAction> more=new java.util.ArrayList<>();
        more.add(new SheetAction("copy",tr("Kopiuj słowo","Copy word"),null,true,false,()->{
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("word",word));
            Toast.makeText(this,tr("Skopiowano","Copied"),Toast.LENGTH_SHORT).show();
        }));
        ActionSheet.show(this,word,context.isEmpty()?null:context,null,java.util.Arrays.asList(new SheetGroup(null,read),new SheetGroup(null,more)));
    }
    private File photoFile;
    /** Photo of the same page on another e-reader → the place in this book (and in the audiobook). */
    private void photoMenu(){
        if(loading||syncStop!=null||showingGuide||reader.length()==0){
            Toast.makeText(this,tr("Najpierw otwórz książkę","Open a book first"),Toast.LENGTH_SHORT).show();return;
        }
        java.util.List<SheetAction> toApp=java.util.Arrays.asList(
            new SheetAction("camera",tr("Zrób zdjęcie strony","Take a photo of the page"),tr("Czytnik albo książka papierowa – także cała rozkładówka","E-reader or paper book – a whole spread works too"),true,true,this::takePagePhoto),
            new SheetAction("gallery",tr("Wybierz zdjęcie z galerii","Choose a photo from the gallery"),null,true,false,()->{
                Intent pick=new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(pick,PHOTO_PICK);}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
            }));
        java.util.List<SheetAction> fromApp=java.util.Arrays.asList(
            new SheetAction("ereader",tr("Na czytniku","On the e-reader"),tr("Fraza do wyszukania i numer strony PocketBooka","Phrase to search for and the PocketBook page"),true,false,this::toEReader),
            new SheetAction("paper",tr("W książce papierowej","In the paper book"),tr("Numer strony i początek akapitu","Page number and start of the passage"),true,false,this::toPaper));
        ActionSheet.show(this,tr("Synchronizacja","Sync"),null,tr("Przenieś miejsce czytania między aplikacją, czytnikiem i książką papierową.","Move your reading place between the app, the e-reader and the paper book."),
            java.util.Arrays.asList(new SheetGroup(tr("Do aplikacji","Into the app"),toApp),new SheetGroup(tr("Z aplikacji","From the app"),fromApp)));
    }
    /** Where the app is now, as the PocketBook shows it: its page number and a unique phrase to search for. */
    private void toEReader(){
        if(loading||showingGuide||reader.length()==0)return;
        final String book=reader.syncText();final int at=reader.getAnchor();
        final String page=reader.pageLabel(),percent=String.format(UiLanguage.locale(),"%.1f%%",reader.progressPercent());
        final boolean fitted=audioBookKey!=null&&!prefs.getString("pocket.points."+audioBookKey,"").isEmpty();
        io.execute(()->{
            PageFinder.Phrase phrase=PageFinder.uniquePhrase(book,at);
            runOnUiThread(()->{
                if(isDestroyed())return;
                LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
                int pad=Math.round(reader.dp(20));panel.setPadding(pad,pad/2,pad,0);
                int ink=MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnSurface,0xff222222);
                java.util.function.BiConsumer<String,String> row=(label,value)->{
                    TextView l=new TextView(this);l.setText(label);l.setTextSize(13);l.setAlpha(.7f);l.setTextColor(ink);l.setPadding(0,pad/2,0,0);panel.addView(l);
                    TextView v=new TextView(this);v.setText(value);v.setTextSize(22);v.setTextColor(ink);v.setTextIsSelectable(true);panel.addView(v);
                };
                if(phrase!=null)row.accept(tr("Wpisz w wyszukiwarkę PocketBooka (lupa):","Type into the PocketBook search (magnifier):"),"„"+phrase.text()+"”");
                row.accept(tr("Albo przejdź do strony","Or go to page"),page+(fitted?"":tr("  (przybliżona)","  (approximate)")));
                row.accept(tr("Postęp","Progress"),percent);
                if(!fitted){
                    TextView hint=new TextView(this);hint.setTextSize(13);hint.setAlpha(.7f);hint.setTextColor(ink);hint.setPadding(0,pad/2,0,0);
                    hint.setText(tr("Numer strony stanie się dokładny po 1–3 zdjęciach strony PocketBooka z widocznym numerem na dole (np. 203 / 455).",
                        "The page number becomes exact after 1–3 photos of a PocketBook page showing its number at the bottom (e.g. 203 / 455)."));
                    panel.addView(hint);
                }
                AlertDialog.Builder b=new MaterialAlertDialogBuilder(this).setTitle(tr("To miejsce na czytniku","This place on the e-reader")).setView(panel).setNegativeButton("OK",null);
                if(phrase!=null)b.setPositiveButton(tr("Kopiuj frazę","Copy phrase"),(d,i)->{
                    android.content.ClipboardManager clip=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    clip.setPrimaryClip(android.content.ClipData.newPlainText("phrase",phrase.text()));
                });
                b.show();
            });
        });
    }
    private void takePagePhoto(){
        try{
            File dir=new File(getCacheDir(),"photos");dir.mkdirs();
            photoFile=new File(dir,"page.jpg");photoFile.delete();
            Uri target=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".photos",photoFile);
            Intent camera=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT,target)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
            camera.setClipData(android.content.ClipData.newRawUri("page",target));
            startActivityForResult(camera,PHOTO);
        }catch(Exception e){Toast.makeText(this,tr("Nie można uruchomić aparatu: ","Cannot start the camera: ")+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private void recognizePage(Uri image){
        if(loading||reader.length()==0)return;
        final String book=reader.syncText();final int expected=reader.getAnchor();final String key=audioBookKey;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(20));panel.setPadding(pad,pad,pad,pad);
        TextView status=new TextView(this);status.setText(tr("Rozpoznawanie tekstu na zdjęciu…","Recognizing text in the photo…"));panel.addView(status);
        panel.addView(new ProgressBar(this),new LinearLayout.LayoutParams(-1,Math.round(reader.dp(36))));
        AlertDialog busy=new MaterialAlertDialogBuilder(this).setView(panel).setCancelable(false).create();busy.show();
        io.execute(()->{
            android.graphics.Bitmap bitmap;
            try{bitmap=decodePhoto(image);}
            catch(Exception|OutOfMemoryError e){runOnUiThread(()->{busy.dismiss();photoResult((PageFinder.Match)null,tr("Nie można wczytać zdjęcia: ","Cannot read the photo: ")+e.getMessage());});return;}
            runOnUiThread(()->{if(!isDestroyed())recognizeBitmap(bitmap,busy,status,book,expected,key);});
        });
    }
    /** Photo downscaled to at most 3200 px and turned upright (the OCR needs no more, and 50 MP would not fit in memory). */
    private android.graphics.Bitmap decodePhoto(Uri image)throws IOException{
        android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(image)){android.graphics.BitmapFactory.decodeStream(in,null,bounds);}
        if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException(tr("To nie jest zdjęcie","Not an image"));
        int sample=1;while(Math.max(bounds.outWidth,bounds.outHeight)/sample>3200)sample*=2;
        android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=sample;
        android.graphics.Bitmap bitmap;
        try(InputStream in=getContentResolver().openInputStream(image)){bitmap=android.graphics.BitmapFactory.decodeStream(in,null,options);}
        if(bitmap==null)throw new IOException(tr("To nie jest zdjęcie","Not an image"));
        int degrees=0;
        try(InputStream in=getContentResolver().openInputStream(image)){
            if(in!=null)switch(new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_NORMAL)){
                case android.media.ExifInterface.ORIENTATION_ROTATE_90 -> degrees=90;
                case android.media.ExifInterface.ORIENTATION_ROTATE_180 -> degrees=180;
                case android.media.ExifInterface.ORIENTATION_ROTATE_270 -> degrees=270;
                default -> {}
            }
        }catch(Exception ignored){}
        if(degrees!=0){
            android.graphics.Matrix m=new android.graphics.Matrix();m.postRotate(degrees);
            android.graphics.Bitmap upright=android.graphics.Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),m,true);
            if(upright!=bitmap){bitmap.recycle();bitmap=upright;}
        }
        return bitmap;
    }
    private void recognizeBitmap(android.graphics.Bitmap bitmap,AlertDialog busy,TextView status,String book,int expected,String key){
        com.google.mlkit.vision.common.InputImage input=com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap,0);
        com.google.mlkit.vision.text.TextRecognizer recognizer=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
        final int width=bitmap.getWidth();
        recognizer.process(input).addOnSuccessListener(text->{
            status.setText(tr("Szukanie fragmentu w książce…","Looking for the passage in the book…"));
            String ocr=text.getText();
            // A paper book spread: two pages side by side, read and matched separately.
            java.util.ArrayList<com.google.mlkit.vision.text.Text.Line> lines=new java.util.ArrayList<>();
            for(com.google.mlkit.vision.text.Text.TextBlock block:text.getTextBlocks())
                for(com.google.mlkit.vision.text.Text.Line line:block.getLines())if(line.getBoundingBox()!=null)lines.add(line);
            int[] lefts=new int[lines.size()],rights=new int[lines.size()];
            for(int i=0;i<lines.size();i++){lefts[i]=lines.get(i).getBoundingBox().left;rights[i]=lines.get(i).getBoundingBox().right;}
            int gutter=PageFinder.gutter(width,lefts,rights);
            java.util.ArrayList<String> columns=new java.util.ArrayList<>();
            if(gutter<0)columns.add(ocr);
            else{
                StringBuilder left=new StringBuilder(),right=new StringBuilder();
                for(com.google.mlkit.vision.text.Text.TextBlock block:text.getTextBlocks()){
                    android.graphics.Rect box=block.getBoundingBox();
                    if(box==null)continue;
                    (box.centerX()<gutter?left:right).append(block.getText()).append('\n');
                }
                columns.add(left.toString());columns.add(right.toString());
            }
            io.execute(()->{
                java.util.ArrayList<Found> found=new java.util.ArrayList<>();
                for(String column:columns){
                    PageFinder.Match m=PageFinder.find(book,column,expected);
                    if(m!=null)found.add(new Found(m,PageFinder.paperPage(column)));
                }
                found.sort((a,b)->Integer.compare(a.match().offset(),b.match().offset()));
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    busy.dismiss();recognizer.close();
                    if(!java.util.Objects.equals(key,audioBookKey))return;
                    photoResult(found,ocr.trim().isEmpty()?tr("Na zdjęciu nie rozpoznano tekstu. Zrób ostre zdjęcie całej strony, bez odblasków.","No text was recognized. Take a sharp photo of the whole page, without glare.")
                        :tr("Nie znaleziono tego fragmentu w otwartej książce. Upewnij się, że to ta sama książka i że strona jest ostra.","This passage was not found in the open book. Make sure it is the same book and the page is sharp."));
                });
            });
        }).addOnFailureListener(e->{busy.dismiss();recognizer.close();photoResult((PageFinder.Match)null,tr("Rozpoznawanie tekstu nie powiodło się: ","Text recognition failed: ")+e.getMessage());});
    }
    /** One recognized page: where it is in the book, and the paper page number printed on it (0 if none). */
    private record Found(PageFinder.Match match,int paperPage){}
    private void photoResult(java.util.List<Found> found,String failure){
        if(found==null||found.isEmpty()){photoResult((PageFinder.Match)null,failure);return;}
        for(Found f:found)if(f.paperPage()>0&&f.match().page()==0)learnPaperPage(f.match().offset(),f.paperPage());
        if(found.size()==1){photoResult(found.get(0).match(),failure);return;}
        // Spread: ask which of the two pages to continue from.
        java.util.ArrayList<SheetAction> pages=new java.util.ArrayList<>();
        for(int i=0;i<found.size();i++){
            Found f=found.get(i);
            String label=(i==0?tr("Lewa strona","Left page"):tr("Prawa strona","Right page"))+(f.paperPage()>0?" · "+tr("s. ","p. ")+f.paperPage():"");
            pages.add(new SheetAction(i==0?"left":"right",label,"„"+PageFinder.openingWords(reader.syncText(),f.match().offset(),6)+"”",true,false,()->photoResult(f.match(),failure)));
        }
        ActionSheet.show(this,tr("Na której stronie skończyłeś?","Which page did you stop on?"),null,tr("Na zdjęciu są dwie strony.","The photo shows two pages."),java.util.Arrays.asList(new SheetGroup(null,pages)));
    }
    private void photoResult(PageFinder.Match match,String failure){
        if(match==null){
            ActionSheet.show(this,tr("Nie znaleziono","Not found"),null,failure,java.util.Arrays.asList(new SheetGroup(null,java.util.Arrays.asList(
                new SheetAction("camera",tr("Zrób zdjęcie jeszcze raz","Take the photo again"),tr("Cała strona, ostro, bez odblasków","The whole page, sharp, without glare"),true,true,this::takePagePhoto),
                new SheetAction("retry",tr("Inne opcje synchronizacji","Other sync options"),null,true,false,this::photoMenu)))));
            return;
        }
        reader.jumpToSync(match.offset());position(reader.getAnchor());
        if(match.page()>0)learnPocketPage(match);
        boolean hasAudio=audio!=null&&!audio.tracks().isEmpty();
        java.util.ArrayList<SheetAction> next=new java.util.ArrayList<>();
        if(hasAudio)next.add(new SheetAction("audio",tr("Słuchaj audiobooka stąd","Play the audiobook from here"),tr("Whisper znajdzie ten fragment w nagraniu","Whisper finds this passage in the recording"),true,true,()->syncFrom(match.offset())));
        next.add(new SheetAction("tts",tr("Czytaj na głos stąd","Read aloud from here"),null,true,!hasAudio,()->readFrom(match.offset())));
        next.add(new SheetAction("check",tr("Czytaj dalej w aplikacji","Keep reading in the app"),null,true,false,()->{}));
        String info=tr("Strona ","Page ")+reader.pageLabel()
            +(match.page()>0?tr(" · PocketBook ",", PocketBook ")+match.page()+"/"+match.total()+tr(" (zapisane do dopasowania numerów stron)"," (kept to match page numbers)"):"");
        ActionSheet.show(this,tr("Znaleziono to miejsce","Found this place"),PageFinder.openingWords(reader.syncText(),match.offset(),9),info,java.util.Arrays.asList(new SheetGroup(null,next)));
    }
    /**
     * The PocketBook footer on a photo ("203 / 455") is a calibration point: keeps the last few per book
     * and refits characters per line and lines per page, so the app shows the same page numbers.
     */
    /** Photographed PocketBook pages of [key] pin the page numbers shown for that book. */
    private void applyPocketAnchors(String key){
        java.util.ArrayList<int[]> points=new java.util.ArrayList<>();
        for(String p:prefs.getString("pocket.points."+key,"").split(";")){
            String[] f=p.split(":");
            if(f.length==3)try{points.add(new int[]{Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2])});}catch(NumberFormatException ignored){}
        }
        int[] offsets=new int[points.size()],pages=new int[points.size()];int total=0;
        for(int i=0;i<points.size();i++){offsets[i]=points.get(i)[0];pages[i]=points.get(i)[1];total=points.get(i)[2];}
        reader.setPocketAnchors(offsets,pages,total);updateProgress();
    }
    private void learnPocketPage(PageFinder.Match match){
        String key=audioBookKey;if(key==null)return;
        java.util.ArrayList<int[]> points=new java.util.ArrayList<>();
        for(String p:prefs.getString("pocket.points."+key,"").split(";")){
            String[] f=p.split(":");
            if(f.length!=3)continue;
            try{int[] v={Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2])};if(v[2]==match.total()&&Math.abs(v[0]-match.offset())>20)points.add(v);}
            catch(NumberFormatException ignored){}
        }
        points.add(new int[]{match.offset(),match.page(),match.total()});
        while(points.size()>40)points.remove(0);
        StringBuilder saved=new StringBuilder();
        int[] pages=new int[points.size()],offsets=new int[points.size()];
        for(int i=0;i<points.size();i++){int[] v=points.get(i);offsets[i]=v[0];pages[i]=v[1];saved.append(v[0]).append(':').append(v[1]).append(':').append(v[2]).append(';');}
        prefs.edit().putString("pocket.points."+key,saved.toString()).apply();
        applyPocketAnchors(key);
        java.util.function.Supplier<float[]> task=reader.pocketCalibration(match.total(),pages,offsets);
        io.execute(()->{
            float[] fit=task.get();
            runOnUiThread(()->{
                if(isDestroyed()||fit==null||!key.equals(audioBookKey))return;
                prefs.edit().putFloat("pocket.chars",fit[0]).putFloat("pocket.lines",fit[1]).apply();
                reader.setPocketLayout(fit[0],fit[1]);updateProgress();
            });
        });
    }
    /** Remembers where a printed page starts, to tell later which paper page the app is on. */
    private void learnPaperPage(int offset,int page){
        String key=audioBookKey;if(key==null)return;
        java.util.ArrayList<int[]> points=new java.util.ArrayList<>();
        for(String p:prefs.getString("paper.points."+key,"").split(";")){
            String[] f=p.split(":");
            if(f.length!=2)continue;
            try{int[] v={Integer.parseInt(f[0]),Integer.parseInt(f[1])};if(Math.abs(v[0]-offset)>20&&v[1]!=page)points.add(v);}catch(NumberFormatException ignored){}
        }
        points.add(new int[]{offset,page});
        while(points.size()>30)points.remove(0);
        StringBuilder saved=new StringBuilder();
        for(int[] v:points)saved.append(v[0]).append(':').append(v[1]).append(';');
        prefs.edit().putString("paper.points."+key,saved.toString()).apply();
    }
    /** Which page of the paper book the app is on, from page numbers seen on earlier photos. */
    private void toPaper(){
        if(loading||showingGuide||reader.length()==0||audioBookKey==null)return;
        java.util.ArrayList<int[]> points=new java.util.ArrayList<>();
        for(String p:prefs.getString("paper.points."+audioBookKey,"").split(";")){
            String[] f=p.split(":");
            if(f.length==2)try{points.add(new int[]{Integer.parseInt(f[0]),Integer.parseInt(f[1])});}catch(NumberFormatException ignored){}
        }
        int at=reader.getAnchor();
        int[] offsets=new int[points.size()],pages=new int[points.size()];
        for(int i=0;i<points.size();i++){offsets[i]=points.get(i)[0];pages[i]=points.get(i)[1];}
        int page=PageFinder.estimatePage(offsets,pages,at,1800);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(reader.dp(20));panel.setPadding(pad,pad/2,pad,0);
        int ink=MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnSurface,0xff222222);
        java.util.function.BiConsumer<String,String> row=(label,value)->{
            TextView l=new TextView(this);l.setText(label);l.setTextSize(13);l.setAlpha(.7f);l.setTextColor(ink);l.setPadding(0,pad/2,0,0);panel.addView(l);
            TextView v=new TextView(this);v.setText(value);v.setTextSize(22);v.setTextColor(ink);v.setTextIsSelectable(true);panel.addView(v);
        };
        if(page>0)row.accept(tr("Strona w książce papierowej","Page in the paper book"),(points.size()<2?"≈ ":"")+page);
        row.accept(tr("Szukaj akapitu, który zaczyna się od","Look for the passage starting with"),"„"+PageFinder.openingWords(reader.syncText(),at,8)+"”");
        row.accept(tr("Postęp","Progress"),String.format(UiLanguage.locale(),"%.1f%%",reader.progressPercent()));
        TextView hint=new TextView(this);hint.setTextSize(13);hint.setAlpha(.7f);hint.setTextColor(ink);hint.setPadding(0,pad/2,0,0);
        hint.setText(page<0?tr("Zrób raz zdjęcie strony książki papierowej z widocznym numerem strony (najlepiej całą rozkładówkę), a aplikacja zacznie podawać numer strony.",
                "Take a photo of a paper book page with its page number visible once (best the whole spread), and the app will start showing the page number.")
            :points.size()<2?tr("Numer jest przybliżony. Zdjęcie rozkładówki albo strony z innego miejsca książki zrobi go dokładnym.","The number is approximate. A photo of a spread or of a page elsewhere in the book makes it exact.")
            :tr("Numer wyliczony ze zdjęć stron tej książki.","Number worked out from photos of this book's pages."));
        panel.addView(hint);
        new MaterialAlertDialogBuilder(this).setTitle(tr("To miejsce w książce papierowej","This place in the paper book")).setView(panel).setPositiveButton("OK",null).show();
    }
    private void readFrom(int offset){
        if(audio!=null)audio.pause();
        ReaderTts.stop(this);spokenOffset=-1;
        ReaderTts.start(this,reader.syncText(),offset,audioBookKey==null?"demo":audioBookKey);
        updateTransport();
    }
    /** Finds [offset] in the recording with Whisper and plays from there. */
    private void syncFrom(int offset){sync(true,false,offset);}
    /** Opens a book from the library; [requested] null moves the single book of older versions into it first. */
    private void loadBook(String requested) {
        loading=true;
        io.execute(() -> {
            try {
                String key=requested;
                if(key==null){
                    String old=decode(Files.readAllBytes(new File(getFilesDir(),Library.TEXT).toPath()));
                    key=Library.migrateLegacy(this,prefs,old,BookImages.load(new File(getFilesDir(),Library.IMAGES),old));
                }
                File d=Library.dir(this,key);
                String s=decode(Files.readAllBytes(new File(d,Library.TEXT).toPath()));
                java.util.List<BookPages.Mark> marks=BookPages.load(new File(d,Library.PAGES),s);
                java.util.List<BookImages.Image> images=BookImages.load(new File(d,Library.IMAGES),s);
                java.util.List<Integer> breaks=BookPages.loadBreaks(new File(d,Library.BREAKS),s);
                if(s.isEmpty()&&images.isEmpty())throw new IOException(tr("Książka nie zawiera treści.","Book has no content."));
                final String k=key;
                final int pos=prefs.getInt("offset."+k,0),visual=prefs.getInt("visual."+k,-1);
                runOnUiThread(() -> { if(!isDestroyed()){ showBook(k,s,pos,marks,images,breaks,visual); restoreSettingsIfNeeded(); } });
            } catch(Exception e) { error(e); }
        });
    }
    private void showBook(String key,String s,int pos,java.util.List<BookPages.Mark> marks,java.util.List<BookImages.Image> images,java.util.List<Integer> breaks,int visual){
        searchOffset=-1;lastSearch="";showingGuide=false;
        reader.setBook(s,pos,marks,images,breaks,visual);setAudioBook(key);applyPocketAnchors(key);
        prefs.edit().putString("current",key).putLong("opened."+key,System.currentTimeMillis()).apply();
        loading=false;position(reader.getAnchor());
        if(!prefs.getBoolean("zones.v2",false)){prefs.edit().putBoolean("zones.v2",true).apply();reader.showZoneHint();}
    }
    private View libraryPanel;
    private void libraryDialog(){
        if(loading||syncStop!=null)return;
        if(settingsPanel!=null)closeSettings();
        if(libraryPanel!=null)return;
        controlsVisible=true;
        libraryPanel=LibraryScreenHost.create(this,this);
        root.addView(libraryPanel,new LinearLayout.LayoutParams(-1,0,1));
        reader.setVisibility(View.GONE);coverPanel.setVisibility(View.GONE);toolbar.setVisibility(View.GONE);
        applyScreenMode();
    }
    @Override public void closeLibrary(){
        if(libraryPanel==null)return;
        root.removeView(libraryPanel);libraryPanel=null;
        reader.setVisibility(View.VISIBLE);applyScreenMode();
    }
    @Override public void openFromLibrary(String key){
        closeLibrary();
        if(key.equals(audioBookKey)&&!showingGuide)return;
        ReaderTts.stop(this);if(audio!=null)audio.pause();reader.setBook("",0);loadBook(key);
    }
    @Override public void addBook(){closeLibrary();openBook();}
    @Override public void renameBook(String key,String title){
        try{Library.rename(this,key,title);}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    @Override public void removeBook(String key){
        boolean open=key.equals(audioBookKey);
        if(open){ReaderTts.stop(this);if(audio!=null)audio.pause();}
        Library.delete(this,prefs,key);
        if(open){prefs.edit().remove("current").apply();showingGuide=true;reader.setBook(UserGuide.load(this),0);setAudioBook("guide");updateProgress();}
    }
    @Override public String currentBook(){return showingGuide?null:audioBookKey;}
    private static String decode(byte[] bytes) throws Exception {
        String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        if(s.startsWith("\ufeff")) s=s.substring(1);
        s=s.replace("\r\n","\n").replace('\r','\n');

        return s;
    }
    private void error(Exception e) {
        runOnUiThread(() -> {
            if(!isDestroyed()) {
                loading=false;
                new MaterialAlertDialogBuilder(this).setTitle(tr("Nie można otworzyć pliku","Cannot open file"))
                    .setMessage(e.getMessage()).setPositiveButton("OK",null).show();
            }
        });
    }
    @Override public void menu() {
        if(loading) { Toast.makeText(this,tr("Wczytywanie tekstu","Loading text"),Toast.LENGTH_SHORT).show(); return; }
        controlsVisible=!controlsVisible;
        applyScreenMode();
    }
    private void openBook() {
        if(loading) return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent,OPEN);
    }
    private void showGuide(){
        TextView text=new TextView(this);text.setText(UserGuide.load(this));text.setTextSize(16);int pad=Math.round(reader.dp(16));text.setPadding(pad,pad,pad,pad);
        ScrollView scroll=new ScrollView(this);scroll.addView(text);
        new MaterialAlertDialogBuilder(this).setTitle(UiLanguage.tr("Instrukcja obsługi","User guide")).setView(scroll).setPositiveButton(tr("Zamknij","Close"),null).show();
    }
    private void moreMenu() {
        if(loading) return;
        String[] items={simulate?tr("Wyłącz symulację aparatu","Disable camera cutout simulation"):tr("Włącz symulację aparatu","Enable camera cutout simulation"),
                tr("Instrukcja obsługi","User guide"),tr("Pozycja: ","Position: ")+reader.getAnchor()+" / "+reader.length(),
                tr("Pełny ekran","Full screen")};
        new MaterialAlertDialogBuilder(this).setTitle("eBookAudioReader "+BuildConfig.VERSION_NAME).setItems(items,(d,i)-> {
            switch(i) {
                case 0 -> { simulate=!simulate; prefs.edit().putBoolean("simulate",simulate).apply();
                    reader.setSimulate(simulate); }
                case 1 -> showGuide();
                case 3 -> { controlsVisible=false; applyScreenMode(); }
                default -> {}
            }
        }).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==AUDIO_FOLDER){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&audio!=null){
                try{Uri folder=data.getData();getContentResolver().takePersistableUriPermission(folder,Intent.FLAG_GRANT_READ_URI_PERMISSION);audio.chooseFolder(folder);if(settingsPanel==null)openSettings(SettingsScreenHost.TAB_AUDIO);}
                catch(Exception e){Toast.makeText(this,tr("Nie można otworzyć folderu: ","Cannot open folder: ")+e.getMessage(),Toast.LENGTH_LONG).show();}
            }
            return;
        }
        if(request==PHOTO){if(result==RESULT_OK&&photoFile!=null&&photoFile.length()>0)recognizePage(androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".photos",photoFile));return;}
        if(request==PHOTO_PICK){if(result==RESULT_OK&&data!=null&&data.getData()!=null)recognizePage(data.getData());return;}
        if(request!=OPEN || result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData(); loading=true;
        String name=displayName(uri);
        if(name.isEmpty() && "text/plain".equals(getContentResolver().getType(uri))) name="book.txt";
        final String filename=name;
        io.execute(() -> {
            File source=new File(getCacheDir(),"import.tmp");
            try(InputStream in=getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(source)) {
                if(in==null) throw new IOException(tr("Brak dostępu do pliku.","Cannot access file."));
                byte[] buf=new byte[32768]; int n,total=0;
                while((n=in.read(buf))!=-1) {
                    if(total+n>LIMIT) throw new IOException(tr("Limit pliku: 64 MiB.","File limit: 64 MiB."));
                    total+=n;
                    out.write(buf,0,n);
                }
                out.flush();
                BookPages.Book book=BookImporter.readBook(source,filename);
                String s=book.text();
                String key=Library.key(s,book.images());
                String title=Library.titleFromFile(filename);
                if(Library.exists(this,key)){String old=Library.title(this,key);if(!old.isEmpty())title=old;}
                Library.save(this,key,title,book);
                int resume=prefs.getInt("offset."+key,0);
                runOnUiThread(() -> { if(!isDestroyed()) {
                    showBook(key,s,resume,book.marks(),book.images(),book.breaks(),-1); controlsVisible=false; applyScreenMode();
                }});
            } catch(Exception e) { error(e); }
            finally { source.delete(); }
        });
    }
    private String displayName(Uri uri) {
        try(android.database.Cursor c=getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)) {
            if(c!=null&&c.moveToFirst()&&!c.isNull(0)) return c.getString(0);
        } catch(Exception ignored) {}
        String path=uri.getLastPathSegment();
        return path==null?"":path;
    }
    private void chooseProfile() {
        String[] names=new String[3];
        for(int i=0;i<3;i++) names[i]=Profile.load(prefs,i).name;
        new MaterialAlertDialogBuilder(this).setTitle(tr("Profil","Profile")).setSingleChoiceItems(names,active,(d,i)-> {
            active=i; prefs.edit().putInt("active",active).apply();
            reader.setProfile(Profile.load(prefs,active)); applyScreenMode(); d.dismiss();
        }).setNeutralButton(tr("Edytuj profil","Edit profile"),(d,i)->editProfile()).setNegativeButton(tr("Anuluj","Cancel"),null).show();
    }
    private void editProfile() {openSettings(SettingsScreenHost.TAB_READING);}
    @Override protected void onDestroy() {
        ttsUi.removeCallbacks(ttsTick);
        if(settingsPanel!=null)SettingsScreenHost.close(this);
        if(syncStop!=null)WhisperJobs.cancel(syncStop);
        if(syncDialog!=null)syncDialog.dismiss();
        if(isFinishing()&&!isChangingConfigurations())WhisperJobs.shutdownModel();
        if(audio!=null)audio.setListener(null);
        if(audioBound)unbindService(audioConnection);
        io.shutdown();super.onDestroy();
    }
}
