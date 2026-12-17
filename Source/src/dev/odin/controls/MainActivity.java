package dev.odin.controls;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
 private int BG,SURFACE,CARD,BUTTON,TEXT,MUTED;private boolean lightTheme;private static final int DEFAULT_ACCENT=0xffff8000;
 // Other five Raven defaults in identity order, then the shared future-app cyan.
 private static final int[] COLOR_PRESETS={0xff64c895,0xffFB0B24,0xff0070cc,0xffF2C94C,0xffA875F5,0xff00BCD4};
 private int accent=DEFAULT_ACCENT;
 private String points=CurvePoints.defaults(),fanChoice="Custom curve",ledChoice="Current LEDs",ledEditingName="";private int selectedStock=-1;private boolean editingLight=false;private String lastLED="",lastFan="";
 private String settingsReturnTab="Fan",backupSummary="Setup creates a protected recovery backup automatically.";
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private String fanSensor="cpu-average",fanRamp="off";private int fanRampRate=5;
 private Spinner ledProfilePicker;
 private PerformancePanel performance;
 private LinearLayout root,body,nav,actions,header;
 private ScrollView pageScroll;
 private String shellKey="",renderedTab="";
 private int renderGeneration;
 private final HashMap<String,Integer> pagePositions=new HashMap<>();
 private final HashMap<String,Button> tabButtons=new HashMap<>();private TextView session,lightingStatusView,fanTemperatureView;
 private AlertDialog ledEditor;
 private RingPreview activeRingPreview;
 private String lightingStatus="",fanTemperature="Fan temperature: Reading...";
 private boolean temperaturePending=false,resumed=false;
 private android.content.SharedPreferences prefs;
 private boolean busy=false,checked=false;
 private boolean firmwareRecoveryPending=false,firmwareNoticeShown=false;
 private String sideLights="keep",sideLeft="FF8000",sideRight="FF8000";
 private int selectedLight=0;
 private String lightMask="";
 private final int[] lightBrightness={50,50,50,50};
 private boolean segmentMode;private JSONArray segmentData=new JSONArray();
 private final SegmentSwitches segmentSwitches=new SegmentSwitches();
 private String tab="Fan",report="Hardware has not been checked. Profiles can be edited without a device.",zone="";
 private ArrayList<String> sensors=new ArrayList<>(),sensorNames=new ArrayList<>();
 private int off=45,on=50,full=75,low=50,high=70,manual=55,brightness=50;
 private String left="FF8000",right="FF8000",kind="curve";
 private Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable(){public void run(){syncLEDs();syncFan();refreshFanTemperature();if(performanceVisible())performance.refresh();timer.postDelayed(this,3000);}};
 @Override public void onCreate(Bundle state){
  prefs=getSharedPreferences("profile",0);loadAppearance();super.onCreate(state);getWindow().setDecorFitsSystemWindows(false);getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);getWindow().setStatusBarContrastEnforced(false);getWindow().setNavigationBarContrastEnforced(false);getWindow().getDecorView().setSystemUiVisibility(lightTheme?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);if(!prefs.getBoolean("orangeBrandingV1",false)){android.content.SharedPreferences.Editor update=prefs.edit().putBoolean("orangeBrandingV1",true);if(prefs.getInt("accentColor",DEFAULT_ACCENT)==0xff15a5fc)update.remove("accentColor");update.apply();}accent=prefs.getInt("accentColor",DEFAULT_ACCENT);backupSummary=prefs.getString("recoveryBackupSummary",backupSummary);
  performance=new PerformancePanel(this,prefs,io);
  try{load(new JSONObject(prefs.getString("draft","{}")));}catch(Exception ignored){}
  if(state!=null){tab=state.getString("tab","Fan");settingsReturnTab=state.getString("settingsReturn","Fan");for(String page:new String[]{"Fan","LEDs","Performance","Settings","Device"})pagePositions.put(page,state.getInt("scroll:"+page,0));}routeTilePreferences();checked=false;migrateProfiles();lastLED=prefs.getString("ledObserved",prefs.contains("draft")?DeviceState.ledSignature(this):"");lastFan=DeviceState.get(this,"fan_mode");draw();if(!prefs.getBoolean("setupCompleteV2",false))timer.post(()->{if(!isFinishing()&&!isDestroyed())guidedSetup();});else io.execute(()->{try{readHardware();}catch(Exception ignored){}checkRecoveryFirmware();runOnUiThread(()->{if(!isFinishing()){syncLEDs();if(firmwareRecoveryPending)showFirmwareRecoveryNotice();else openQuickProfile();}});});
 }
 @Override public void onResume(){super.onResume();ZoneSession.ensure(this);SegmentSession.ensureService(this);resumed=true;timer.removeCallbacks(tick);timer.post(tick);getWindow().getDecorView().post(()->{android.view.WindowInsetsController bars=getWindow().getInsetsController();if(bars!=null){int flags=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;bars.setSystemBarsAppearance(lightTheme?flags:0,flags);}});}
 @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(routeTilePreferences())draw();else openQuickProfile();}
 @Override public void onPause(){if(ledEditor!=null&&!busy)ledEditor.dismiss();resumed=false;timer.removeCallbacks(tick);saveDraft();super.onPause();}
 @Override public void onDestroy(){if(activeRingPreview!=null)activeRingPreview.close();if(ledEditor!=null)ledEditor.dismiss();io.shutdown();super.onDestroy();}
 @Override public void onSaveInstanceState(Bundle out){saveDraft();out.putString("tab",tab);out.putString("settingsReturn",settingsReturnTab);rememberPagePosition();for(String page:pagePositions.keySet())out.putInt("scroll:"+page,pagePositions.get(page));super.onSaveInstanceState(out);}
 @Override public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);if(lightTheme!=AppearanceMode.isLight(this)){saveDraft();recreate();}else draw();}
 void checkRecoveryFirmware(){
  String verified=prefs.getString("recoveryVerifiedFirmware","");
  if(verified.isEmpty())try{verified=Root.run(this,"backup-firmware").substring(3).trim();}catch(Exception ignored){}
  firmwareRecoveryPending=!Build.DISPLAY.equals(verified);
 }
 void showFirmwareRecoveryNotice(){
  if(firmwareNoticeShown||isFinishing()||isDestroyed())return;
  firmwareNoticeShown=true;
  dialogBuilder().setTitle("Firmware changed").setMessage("Your device firmware has changed since its recovery backup was checked. Rerun Guided Setup to verify the fan and LED interfaces and your recovery backup.\n\nYour original backup and saved profiles are preserved. An active custom profile will never replace the original recovery settings.").setPositiveButton("Rerun Guided Setup",(d,w)->guidedSetup()).setNegativeButton("Later",(d,w)->openQuickProfile()).show();
 }
 int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+0.5f);}
 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(4),0,dp(6));return t;}
 GradientDrawable box(int color){return box(color,18);}
 GradientDrawable box(int color,int radius){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;}
 LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 LinearLayout card(String title,String detail){LinearLayout c=column();c.setPadding(dp(18),dp(14),dp(18),dp(14));c.setBackground(box(CARD));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(12));body.addView(c,lp);TextView heading=text(title,18,TEXT);heading.setTypeface(null,Typeface.BOLD);c.addView(heading);if(!detail.isEmpty())c.addView(text(detail,12,MUTED));return c;}
 Button control(String label,Runnable action,boolean primary){
  Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?(AppearanceColors.ink(accent)):TEXT);b.setBackground(box(primary?accent:BUTTON,24));b.setStateListAnimator(null);b.setElevation(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(16),dp(9),dp(16),dp(9));b.setOnClickListener(v->{if(!busy)action.run();});return b;
 }
 // Draw a larger color sample inside the existing 42dp preset row.
 Button colorPreset(int color,Runnable action){
  Button preset=new Button(this){final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas canvas){super.onDraw(canvas);paint.setColor(color);float radius=Math.min(dp(16),Math.min(getWidth(),getHeight())/2f-dp(4));canvas.drawCircle(getWidth()/2f,getHeight()/2f,Math.max(0,radius),paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(lightTheme?0xffa9b0bc:0xff59606a);canvas.drawCircle(getWidth()/2f,getHeight()/2f,Math.max(0,radius),paint);paint.setStyle(Paint.Style.FILL);}};
  preset.setText("");preset.setBackgroundColor(Color.TRANSPARENT);preset.setStateListAnimator(null);preset.setElevation(0);preset.setMinHeight(0);preset.setMinimumHeight(0);preset.setMinWidth(0);preset.setMinimumWidth(0);preset.setPadding(0,0,0,0);preset.setOnClickListener(v->{if(!busy)action.run();});return preset;
 }
 void button(LinearLayout parent,String label,Runnable action,boolean primary){
  Button b=control(label,action,primary);if(!primary)b.setBackground(box(BUTTON,24));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(44));lp.setMargins(0,dp(8),0,0);parent.addView(b,lp);
 }
 void action(String label,Runnable run,boolean primary){Button b=control(label,run,primary);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);if(actions.getChildCount()>0)lp.setMargins(dp(8),0,0,0);actions.addView(b,lp);actions.setVisibility(View.VISIBLE);}
 interface Change{void set(int n);}
 void slider(LinearLayout c,String label,int min,int max,int value,Change change){
  TextView caption=text(label+": "+value,15,TEXT);c.addView(caption);SeekBar bar=new SeekBar(this);tintSlider(bar);bar.setMax(max-min);bar.setProgress(value-min);bar.setContentDescription(label);c.addView(bar,new LinearLayout.LayoutParams(-1,dp(42)));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){if(user){change.set(v+min);caption.setText(label+": "+(v+min));saveDraft();}}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
 }
 boolean routeTilePreferences(){if(getIntent().getStringExtra("openTab")!=null){tab=getIntent().getStringExtra("openTab");getIntent().removeExtra("openTab");return true;}if(getIntent().getBooleanExtra("performanceSafety",false)){tab="Performance";getIntent().removeExtra("performanceSafety");return true;}if(!android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES.equals(getIntent().getAction()))return false;android.content.ComponentName component=getIntent().getParcelableExtra(Intent.EXTRA_COMPONENT_NAME);tab=component!=null&&component.getClassName().endsWith("CpuTile")?"Performance":component!=null&&component.getClassName().endsWith("LedTile")?"LEDs":"Fan";getIntent().setAction(Intent.ACTION_MAIN);return true;}
 void loadAppearance(){lightTheme=AppearanceMode.isLight(this);setTheme(getResources().getIdentifier(lightTheme?"AppThemeLight":"AppTheme","style",getPackageName()));BG=Color.parseColor(lightTheme?"#F5F5F8":"#131519");SURFACE=Color.parseColor(lightTheme?"#E9EAF0":"#1F2228");CARD=SURFACE;BUTTON=RavenVisual.secondary(lightTheme);TEXT=Color.parseColor(lightTheme?"#20232B":"#F1F2F6");MUTED=Color.parseColor(lightTheme?"#586171":"#A9B0BC");}
 Button overflow(){Button b=new Button(this){final Paint paint=new Paint(3);@Override protected void onDraw(Canvas c){paint.setColor(MUTED);for(int i=-1;i<=1;i++)c.drawCircle(getWidth()/2f,getHeight()/2f+dp(i*7),dp(2),paint);}};b.setBackground(box(SURFACE,24));b.setStateListAnimator(null);b.setElevation(0);b.setContentDescription("More options");b.setOnClickListener(v->showMenu(v));return b;}
 void rememberPagePosition(){if(pageScroll!=null&&!renderedTab.isEmpty())pagePositions.put(renderedTab,pageScroll.getScrollY());}
 void draw(){
  rememberPagePosition();
  android.util.DisplayMetrics display=getResources().getDisplayMetrics();
  String key=getResources().getConfiguration().orientation+":"+display.widthPixels+":"+display.heightPixels+":"+getResources().getConfiguration().fontScale+":"+BG+":"+accent;
  if(root==null||!key.equals(shellKey)){tabButtons.clear();buildShell();shellKey=key;}
  session=null;lightingStatusView=null;fanTemperatureView=null;
  body.removeAllViews();actions.removeAllViews();actions.setVisibility(View.GONE);
  renderHeader();
  for(String name:tabButtons.keySet()){Button button=tabButtons.get(name);boolean selected=name.equals(tab);button.setTextColor(selected?AppearanceColors.ink(accent):TEXT);button.setBackground(box(selected?accent:BUTTON,24));}
  if(tab.equals("Fan"))fan();else if(tab.equals("LEDs"))lights();else if(tab.equals("Performance"))performance.show(TEXT,MUTED,BUTTON,accent);else if(tab.equals("Settings"))settings();else device();
  renderedTab=tab;final int position=pagePositions.containsKey(tab)?pagePositions.get(tab):0;final int generation=++renderGeneration;
  pageScroll.post(()->{if(generation==renderGeneration)pageScroll.scrollTo(0,position);});
 }
 void renderHeader(){
  boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  header.removeAllViews();header.setGravity(Gravity.CENTER_VERTICAL);LinearLayout names=column();TextView title=text(tab.equals("Fan")?"Fan control":tab.equals("LEDs")?"LEDs":tab.equals("Performance")?"Performance":tab.equals("Settings")?"Settings":"Device & recovery",25,TEXT);title.setTypeface(null,Typeface.BOLD);names.addView(title);if(tab.equals("Device")){Button back=control("Back",this::backFromSettings,false);back.setContentDescription("Back from device details");header.addView(back,new LinearLayout.LayoutParams(dp(70),dp(44)));}header.addView(names,new LinearLayout.LayoutParams(0,-2,1));header.addView(overflow(),new LinearLayout.LayoutParams(dp(48),dp(44)));
 }
 void buildShell(){
  boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  float fontScale=getResources().getConfiguration().fontScale;
  int titleWidth=Math.max(96,(int)Math.ceil((83.31f*fontScale+8f)/8f)*8);
  int sidebarWidth=72+titleWidth;
  root=new LinearLayout(this);root.setOrientation(LinearLayout.HORIZONTAL);root.setBackgroundColor(BG);setContentView(root);
  nav=column();nav.setPadding(dp(12),dp(16),dp(12),dp(12));nav.setBackgroundColor(SURFACE);
  LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.HORIZONTAL);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setMinimumHeight(dp(72*Math.max(1f,fontScale)));
  ImageView emblem=new ImageView(this);emblem.setImageResource(getResources().getIdentifier("raven_system_control_foreground","drawable",getPackageName()));emblem.setContentDescription("Raven System Control");brand.addView(emblem,new LinearLayout.LayoutParams(dp(40),dp(40)));
  TextView name=text("Raven\nSystem\nControl",18,TEXT);name.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));name.setMaxLines(3);name.setIncludeFontPadding(false);name.setPadding(0,0,0,0);name.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);name.setLineHeight(Math.round(24*getResources().getDisplayMetrics().scaledDensity));LinearLayout.LayoutParams titleSize=new LinearLayout.LayoutParams(dp(titleWidth),-2);titleSize.setMargins(dp(8),0,0,0);brand.addView(name,titleSize);nav.addView(brand,new LinearLayout.LayoutParams(-1,-2));nav.addView(new View(this),new LinearLayout.LayoutParams(1,dp(24)));
  root.addView(nav,new LinearLayout.LayoutParams(dp(sidebarWidth),-1));
  LinearLayout page=column();page.setPadding(dp(22),dp(16),dp(22),dp(12));root.addView(page,new LinearLayout.LayoutParams(0,-1,1));
  header=new LinearLayout(this);page.addView(header);
  pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);body=column();body.setPadding(0,dp(6),0,0);pageScroll.addView(body);page.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));
  actions=new LinearLayout(this);actions.setPadding(0,dp(8),0,0);actions.setVisibility(View.GONE);page.addView(actions,new LinearLayout.LayoutParams(-1,-2));
  for(String nameTab:new String[]{"Fan","LEDs","Performance"}){Button button=control(nameTab,()->{saveDraft();tab=nameTab;draw();},nameTab.equals(tab));if(!landscape)button.setPadding(dp(3),dp(6),dp(3),dp(6));LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(48));size.setMargins(0,0,0,dp(8));nav.addView(button,size);tabButtons.put(nameTab,button);}
  final LinearLayout navigation=nav;
  root.setOnApplyWindowInsetsListener((view,insets)->{
   android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());int keyboard=insets.getInsets(WindowInsets.Type.ime()).bottom;int bottom=keyboard>0?0:safe.bottom;
   boolean rtl=view.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;int outer=rtl?safe.right:safe.left;
   // Both panes paint behind the bars; controls alone receive safe padding.
   navigation.setPadding(dp(12)+(rtl?0:outer),dp(16)+safe.top,dp(12)+(rtl?outer:0),dp(12)+Math.max(bottom,keyboard));
   LinearLayout.LayoutParams size=(LinearLayout.LayoutParams)navigation.getLayoutParams();int width=dp(sidebarWidth)+outer;if(size.width!=width){size.width=width;navigation.setLayoutParams(size);}
   page.setPadding(dp(22)+(rtl?safe.left:0),dp(16)+safe.top,dp(22)+(rtl?0:safe.right),dp(12)+Math.max(bottom,keyboard));return insets;
  });root.requestApplyInsets();
 }
 boolean performanceVisible(){return resumed&&tab.equals("Performance");}
 void performanceAction(Button button){actions.addView(button,new LinearLayout.LayoutParams(-1,dp(44)));actions.setVisibility(View.VISIBLE);}
 void performanceBusy(boolean value){busy=value;}
 void showMenu(View anchor){
  if(busy)return;
  LinearLayout entries=column();entries.setPadding(dp(8),dp(8),dp(8),dp(8));
  PopupWindow menu=new PopupWindow(entries,dp(224),-2,true);menu.setBackgroundDrawable(popupFrame());menu.setOutsideTouchable(true);menu.setElevation(dp(8));
  String[] labels={"Settings","About","Report an issue"};
  for(int n=0;n<labels.length;n++){final int index=n;TextView entry=text(labels[n],14,TEXT);entry.setGravity(Gravity.CENTER_VERTICAL);entry.setPadding(dp(16),0,dp(16),0);entry.setFocusable(true);entries.addView(entry,new LinearLayout.LayoutParams(-1,dp(44)));entry.setOnClickListener(view->{menu.dismiss();if(index==2){reportIssue();return;}if(index==1){about();return;}if(!tab.equals("Settings")&&!tab.equals("Device"))settingsReturnTab=tab;saveDraft();tab="Settings";draw();});}
  menu.showAsDropDown(anchor,0,dp(4),Gravity.END);
 }
 void reportIssue(){
  String issueUrl="https://github.com/Rsotbiemrptson/Raven-System-Control/issues/new";
  String version="";
  try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException ignored){}
  String body="### Test environment\nRaven System Control version: "+version
   +"\nDevice model: \nAndroid and firmware version: \n"
   +"\n### Steps to reproduce\n\n### Expected result\n\n### Actual result or error message\n";
  android.net.Uri issue=android.net.Uri.parse(issueUrl).buildUpon().appendQueryParameter("body",body).build();
  try{startActivity(new Intent(Intent.ACTION_VIEW,issue));}
  catch(ActivityNotFoundException unavailable){
   dialogBuilder().setTitle("Open GitHub Issues")
    .setMessage("Open this address in a browser to report an issue:\n\n"+issueUrl)
    .setPositiveButton("Close",null).show();
  }
 }
 void backFromSettings(){if(busy)return;saveDraft();tab=tab.equals("Device")?"Settings":settingsReturnTab;draw();}
 @Override public void onBackPressed(){if(tab.equals("Settings")||tab.equals("Device"))backFromSettings();else super.onBackPressed();}
 void describedButton(LinearLayout c,String label,String description,Runnable action){button(c,label,action,false);if(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT){View button=c.getChildAt(c.getChildCount()-1);LinearLayout.LayoutParams size=(LinearLayout.LayoutParams)button.getLayoutParams();size.height=dp(56);button.setLayoutParams(size);}c.addView(text(description,12,MUTED));}
 void advancedPair(LinearLayout parent,String a,String ad,Runnable ar,String b,String bd,Runnable br){LinearLayout row=new LinearLayout(this);for(int n=0;n<2;n++){LinearLayout column=column();LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(0,-2,1);if(n==1)space.setMargins(dp(8),0,0,0);row.addView(column,space);String label=n==0?a:b;if(label!=null)describedButton(column,label,n==0?ad:bd,n==0?ar:br);}parent.addView(row);}
 LinearLayout advancedGroup(){
  LinearLayout card=card("Advanced","");TextView title=(TextView)card.getChildAt(0);card.removeViewAt(0);LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));final boolean[] opened={prefs.getBoolean("advancedExpanded",true)};View chevron=new View(this){final Paint paint=new Paint(3);@Override protected void onDraw(Canvas canvas){float x=getWidth()/2f,y=getHeight()/2f,dy=dp(opened[0]?-3:3);paint.setColor(MUTED);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);Path path=new Path();path.moveTo(x-dp(5),y-dy);path.lineTo(x,y+dy);path.lineTo(x+dp(5),y-dy);canvas.drawPath(path,paint);}};header.addView(chevron,new LinearLayout.LayoutParams(dp(32),dp(44)));card.addView(header,0);LinearLayout content=column();content.setVisibility(opened[0]?View.VISIBLE:View.GONE);card.addView(content);header.setContentDescription("Advanced settings");header.setStateDescription(opened[0]?"Expanded":"Collapsed");header.setFocusable(true);header.setOnClickListener(v->{opened[0]=!opened[0];prefs.edit().putBoolean("advancedExpanded",opened[0]).apply();content.setVisibility(opened[0]?View.VISIBLE:View.GONE);header.setStateDescription(opened[0]?"Expanded":"Collapsed");chevron.invalidate();});header.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(Button.class.getName());info.setCheckable(true);info.setChecked(opened[0]);}});return content;
 }
 void notificationOptions(String id){startActivityForResult(ControlNotifications.settings(this,id),8);}
 void applyAppearance(String mode){saveDraft();prefs.edit().putString("appearanceMode",mode).apply();recreate();}
 void settings(){NotificationDefaults.schedule(this);
  LinearLayout c=card("Theme","");LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
  Switch dark=new Switch(this);dark.setText("Dark mode");dark.setTextColor(TEXT);dark.setTextSize(14);dark.setChecked(!lightTheme);tintSwitch(dark);boolean system=AppearanceMode.value(this).equals("system");dark.setEnabled(!system);dark.setAlpha(system?.6f:1f);row.addView(dark,new LinearLayout.LayoutParams(0,dp(44),1));
  Button color=control("Accent color",this::chooseAccent,true);LinearLayout.LayoutParams colorSize=new LinearLayout.LayoutParams(0,dp(44),1);colorSize.setMarginStart(dp(12));row.addView(color,colorSize);c.addView(row);
  CheckBox follow=new CheckBox(this);follow.setText("Follow system");follow.setTextSize(14);follow.setTextColor(TEXT);follow.setChecked(system);follow.setButtonTintList(android.content.res.ColorStateList.valueOf(AppearanceColors.readable(accent,CARD)));c.addView(follow,new LinearLayout.LayoutParams(-1,dp(44)));
  dark.setOnCheckedChangeListener((button,on)->applyAppearance(on?"dark":"light"));
  follow.setOnCheckedChangeListener((button,on)->{if(on){prefs.edit().putString("manualAppearanceMode",lightTheme?"light":"dark").apply();applyAppearance("system");}else applyAppearance(prefs.getString("manualAppearanceMode",lightTheme?"light":"dark"));});
  c=card("Notifications","");
  advancedPair(c,"Fan status",ControlNotifications.visibility(this,ControlNotifications.FAN)+" · Show, silence or hide fan status.",()->notificationOptions(ControlNotifications.FAN),"LED status",ControlNotifications.visibility(this,ControlNotifications.LED)+" · Show, silence or hide LED status.",()->notificationOptions(ControlNotifications.LED));
  advancedPair(c,"CPU/GPU status",ControlNotifications.visibility(this,ControlNotifications.CPU)+" · Show, silence or hide performance status.",()->notificationOptions(ControlNotifications.CPU),"Recovery alerts",ControlNotifications.visibility(this,ControlNotifications.RECOVERY)+" · Separate warnings when control needs attention.",()->notificationOptions(ControlNotifications.RECOVERY));
  c.addView(text("Routine status is hidden by default; your Android notification choices take priority. Hidden status does not stop profiles or safeguards. Keep recovery alerts enabled. Android may still show Raven under Active apps.",12,MUTED));
  c=advancedGroup();if(firmwareRecoveryPending)c.addView(text("Firmware changed. Rerun Guided Setup to verify your recovery backup.",12,MUTED));
  advancedPair(c,"Rerun Guided Setup","Check your device and retain original recovery backups.",this::guidedSetup,"Device & recovery","Review compatibility and device checks.",()->{tab="Device";draw();});
  advancedPair(c,"Factory Restore Fan","Restore original fan settings. "+DeviceState.backupDate(backupSummary),()->task(this::restoreFanBackup),"Factory Restore LEDs","Restore original LED settings. "+DeviceState.backupDate(backupSummary),()->task(this::restoreLighting));
  advancedPair(c,"Fan control safety","Review safeguards or enable fan control.",this::fanWarning,null,null,null);
  Switch extended=new Switch(this);
  extended.setText("Extended fan speed range (10–100%)");
  extended.setTextColor(TEXT);
  extended.setTextSize(14);
  extended.setMinHeight(dp(48));
  extended.setSwitchPadding(dp(12));
  extended.setContentDescription("Extended fan speed range");
  tintSwitch(extended);
  extended.setChecked(extendedFanRange());
  c.addView(extended,new LinearLayout.LayoutParams(-1,-2));
  c.addView(text("Off by default. Unlock experimental speeds after reading the warning. Temperature limits and automatic Smart fallback stay enabled. Turning this off returns an active custom fan session to Smart; saved profiles are retained.",12,MUTED));
  final boolean[] changing={false};extended.setOnCheckedChangeListener((v,enabled)->{if(changing[0])return;if(busy){changing[0]=true;extended.setChecked(extendedFanRange());changing[0]=false;return;}if(enabled){changing[0]=true;extended.setChecked(false);changing[0]=false;dialogBuilder().setTitle("Extended fan speed range").setMessage("This unlocks requested fan output from 10–100%, beyond the standard 50–70% limits. Percent is a control request, not measured RPM.\n\nRunning outputs below 10% are blocked. Curves can still switch the fan off at their off-temperature points. Insufficient cooling can cause overheating, throttling, shutdown or device damage. Higher output may increase noise and power use. Brief Odin 2 checks do not verify long-term cooling or other devices.\n\nCurve temperatures remain 35–78°C. The 80°C sensor fallback, sensor-loss and app-heartbeat checks, minimum run time, and system-tile takeover stay enabled. They cannot guarantee protection.\n\nEnabling this option does not change the fan until you apply a profile.").setPositiveButton("Enable extended range",(d,w)->setExtendedFanRange(true)).setNegativeButton("Cancel",null).show();}else setExtendedFanRange(false);});

 }
 boolean extendedFanRange(){return prefs.getBoolean("extendedFanRange",false);}
 void setExtendedFanRange(boolean enabled){prefs.edit().putBoolean("extendedFanRange",enabled).apply();if(!enabled){if(FanService.running)startForegroundService(new Intent(this,FanService.class).setAction("stock").putExtra("mode",4));boolean reset;try{reset=CurvePoints.needsExtended(points,manual);}catch(Exception e){reset=true;}if(reset){points=CurvePoints.defaults();manual=55;kind="curve";selectedStock=-1;fanChoice="Custom curve";}}saveDraft();draw();}
 TextView aboutText(String value,int size,int color){TextView view=text(value,size,color);view.setPadding(0,0,0,0);return view;}
 void aboutGap(LinearLayout content,int height){content.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
 void about(){
  LinearLayout content=column();content.setPadding(dp(24),dp(8),dp(24),dp(4));
  ImageView icon=new ImageView(this);icon.setImageResource(getResources().getIdentifier("raven_system_control_foreground","drawable",getPackageName()));icon.setContentDescription("Raven System Control icon");LinearLayout.LayoutParams iconLayout=new LinearLayout.LayoutParams(dp(72),dp(72));iconLayout.gravity=Gravity.CENTER_HORIZONTAL;content.addView(icon,iconLayout);aboutGap(content,8);
  TextView name=aboutText("Raven System Control",22,TEXT);name.setTypeface(null,Typeface.BOLD);name.setGravity(Gravity.CENTER);content.addView(name,new LinearLayout.LayoutParams(-1,-2));
  String version="";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
  TextView release=aboutText("Version "+version,13,AppearanceColors.readable(accent,CARD));release.setGravity(Gravity.CENTER);content.addView(release,new LinearLayout.LayoutParams(-1,-2));aboutGap(content,8);
  TextView slogan=aboutText("Your system. Your way.",16,AppearanceColors.readable(accent,CARD));slogan.setGravity(Gravity.START);content.addView(slogan,new LinearLayout.LayoutParams(-1,-2));aboutGap(content,8);
  content.addView(aboutText("Tune your cooling, choose your lighting, and keep recovery close at hand.",14,TEXT));aboutGap(content,8);
  content.addView(aboutText("Build date: "+BuildInfo.BUILD_DATE+"\nCreator: Rsotbiemrptson",13,MUTED));aboutGap(content,8);
  content.addView(aboutText("Open source · GNU GPL v3 only",13,MUTED));
  TextView license=aboutText("License",14,AppearanceColors.readable(accent,CARD));license.setPaintFlags(license.getPaintFlags()|Paint.UNDERLINE_TEXT_FLAG);license.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);license.setMinHeight(dp(44));license.setFocusable(true);license.setOnClickListener(v->showLicense());content.addView(license,new LinearLayout.LayoutParams(-2,-2));
  AlertDialog popup=dialogBuilder().setView(content).setPositiveButton("Close",null).show();
  sizeAboutDialog(popup);
 }
 void sizeAboutDialog(AlertDialog popup){popup.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(40),dp(480)),WindowManager.LayoutParams.WRAP_CONTENT);}
 void showLicense(){try(java.io.InputStream in=getAssets().open("LICENSE.txt")){java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);AlertDialog popup=dialogBuilder().setTitle("GNU GPL v3 only").setMessage(new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8)).setPositiveButton("Close",null).show();sizeAboutDialog(popup);}catch(Exception e){message("License text could not be opened");}}
 String restoreFanBackup()throws Exception{if(FanService.running)startService(new Intent(this,FanService.class).setAction("stop"));return Root.run(this,"fan-recover");}
 final class RgbControls {
  private final SeekBar[] bars=new SeekBar[3];
  private final EditText[] numbers=new EditText[3];
  private boolean syncing;
  RgbControls(LinearLayout parent,ColorWheelView wheel){
   String[] names={"R","G","B"};
   for(int i=0;i<3;i++){
    final int channel=i;LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
    TextView label=text(names[i],12,TEXT);label.setPadding(0,0,0,0);label.setGravity(Gravity.CENTER_VERTICAL);row.addView(label,new LinearLayout.LayoutParams(dp(18),dp(32)));
    bars[i]=new SeekBar(MainActivity.this);bars[i].setMax(255);tintSlider(bars[i]);bars[i].setContentDescription(new String[]{"Red","Green","Blue"}[i]+" channel");row.addView(bars[i],new LinearLayout.LayoutParams(0,dp(32),1));numbers[i]=new EditText(MainActivity.this);numbers[i].setTextColor(TEXT);numbers[i].setTextSize(12);numbers[i].setSingleLine();numbers[i].setGravity(Gravity.CENTER);numbers[i].setPadding(0,0,0,0);numbers[i].setInputType(android.text.InputType.TYPE_CLASS_NUMBER);numbers[i].setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3)});numbers[i].setContentDescription(new String[]{"Red","Green","Blue"}[i]+" value 0 to 255");row.addView(numbers[i],new LinearLayout.LayoutParams(dp(44),dp(32)));parent.addView(row,new LinearLayout.LayoutParams(-1,dp(32)));
    numbers[i].addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence text,int start,int count,int after){}public void onTextChanged(CharSequence text,int start,int before,int count){}public void afterTextChanged(android.text.Editable text){if(syncing||text.length()==0)return;int value;try{value=Integer.parseInt(text.toString());}catch(NumberFormatException invalid){numbers[channel].setError("0–255");return;}if(value>255){numbers[channel].setError("0–255");return;}int color=wheel.color(),shift=(2-channel)*8;wheel.setColor((color&~(255<<shift))|(value<<shift));}});
    bars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int value,boolean user){if(user&&!syncing){int color=wheel.color(),shift=(2-channel)*8;wheel.setColor((color&~(255<<shift))|(value<<shift));}}public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}});
   }
  }
  boolean valid(){boolean valid=true;for(EditText field:numbers){try{int value=Integer.parseInt(field.getText().toString());if(value<0||value>255)throw new NumberFormatException();}catch(NumberFormatException invalid){field.setError("0-255");valid=false;}}return valid;}
  void sync(int color){syncing=true;for(int i=0;i<3;i++){int value=(color>>((2-i)*8))&255;bars[i].setProgress(value);if(!numbers[i].getText().toString().equals(Integer.toString(value)))numbers[i].setText(Integer.toString(value));numbers[i].setError(null);}syncing=false;}
 }
 void pickerActions(LinearLayout row,Button cancel,Button defaults,Button apply){for(Button button:new Button[]{cancel,defaults,apply}){button.setBackgroundColor(Color.TRANSPARENT);button.setTextColor(button==apply?accent:TEXT);}row.setGravity(Gravity.CENTER_VERTICAL);row.addView(cancel,new LinearLayout.LayoutParams(dp(88),dp(44)));row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(dp(88),dp(44));gap.setMarginStart(dp(8));row.addView(defaults,gap);LinearLayout.LayoutParams last=new LinearLayout.LayoutParams(dp(88),dp(44));last.setMarginStart(dp(8));row.addView(apply,last);}
 void chooseAccent(){
  LinearLayout content=column();content.setPadding(dp(20),dp(8),dp(20),dp(8));boolean narrow=getResources().getConfiguration().screenWidthDp<440;
  LinearLayout controls=new LinearLayout(this);controls.setOrientation(narrow?1:0);ColorWheelView wheel=new ColorWheelView(this,accent,TEXT);controls.addView(wheel,new LinearLayout.LayoutParams(dp(176),dp(176)));LinearLayout fields=column();fields.setPadding(narrow?0:dp(20),0,0,0);controls.addView(fields,narrow?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
  TextView preview=text("Accent preview",16,AppearanceColors.ink(accent));preview.setGravity(Gravity.CENTER);preview.setBackground(box(accent,16));fields.addView(preview,new LinearLayout.LayoutParams(-1,dp(40)));
  EditText hex=new EditText(this);hex.setSingleLine();hex.setTextColor(TEXT);hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);hex.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);hex.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});hex.setContentDescription("Accent hex color");fields.addView(hex,new LinearLayout.LayoutParams(-1,dp(48)));
  RgbControls channels=new RgbControls(fields,wheel);
  content.addView(controls);
  LinearLayout presets=new LinearLayout(this);for(int color:COLOR_PRESETS){Button preset=colorPreset(color,()->wheel.setColor(color));preset.setContentDescription(String.format(Locale.ROOT,"Use #%06X",color&0xffffff));presets.addView(preset,new LinearLayout.LayoutParams(0,dp(42),1));}content.addView(presets);
  final boolean[] updating={false};wheel.changed=color->{updating[0]=true;hex.setText(String.format(Locale.ROOT,"#%06X",color&0xffffff));hex.setError(null);preview.setBackground(box(color,16));preview.setTextColor(AppearanceColors.ink(color));channels.sync(color);updating[0]=false;};
  hex.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence v,int a,int n,int f){}public void onTextChanged(CharSequence v,int a,int before,int count){if(!updating[0]&&v.toString().matches("#[A-Fa-f0-9]{6}")){wheel.setColor(Color.parseColor(v.toString()));hex.setSelection(hex.length());}}public void afterTextChanged(android.text.Editable e){}});
  wheel.setColor(accent);
  LinearLayout footer=new LinearLayout(this);footer.setPadding(0,dp(8),0,0);Button cancel=control("Cancel",()->{},false),defaults=control("Default",()->wheel.setColor(DEFAULT_ACCENT),false),apply=control("Apply",()->{},true);pickerActions(footer,cancel,defaults,apply);content.addView(footer);
  ScrollView scroll=new ScrollView(this);scroll.addView(content);AlertDialog dialog=dialogBuilder().setTitle("Accent color").setView(scroll).create();content.setFocusableInTouchMode(true);content.requestFocus();dialog.show();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(40),dp(600)),-2);
  cancel.setOnClickListener(view->dialog.dismiss());apply.setOnClickListener(view->{if(!channels.valid())return;String value=hex.getText().toString();if(!value.matches("#[A-Fa-f0-9]{6}")){hex.setError("Use #RRGGBB");return;}accent=Color.parseColor(value);prefs.edit().putInt("accentColor",accent).apply();dialog.dismiss();draw();});
 }
 void tintSlider(SeekBar bar){android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(AppearanceColors.readable(accent,CARD));bar.setProgressTintList(tint);bar.setThumbTintList(tint);}
 void tintSwitch(Switch toggle){RavenVisual.toggle(toggle,lightTheme,accent);}
 GradientDrawable popupFrame(){return RavenVisual.popup(this,lightTheme,accent);}
 AlertDialog.Builder dialogBuilder(){return new AlertDialog.Builder(this){@Override public AlertDialog create(){AlertDialog dialog=super.create();dialog.setCanceledOnTouchOutside(true);dialog.setOnShowListener(d->{dialog.getWindow().setBackgroundDrawable(popupFrame());for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button button=dialog.getButton(which);if(button!=null)button.setTextColor(AppearanceColors.readable(accent,CARD));}});return dialog;}};}
 void guidedSetup(){if(busy)return;fanWarning();}
 void fanWarning(){
  if(busy)return;
  dialogBuilder().setTitle("1 of 3 · Fan control safety").setMessage("Manipulating fan settings may cause your device to overheat and possibly cause damage. Only enable fan control if you understand this risk.\n\nFor custom profiles, Raven monitors the selected temperature sensor. At 80°C, sensor loss, a user switch or a missed app heartbeat, it requests stock Smart cooling. Standard custom speeds stay within the tested 50–70% range while running. The experimental 10–100% option in Advanced requires a separate warning. Once running, the fan stays on for at least 20 seconds to avoid rapid cycling. These safeguards cannot guarantee protection.\n\nSelecting a mode in the system fan tile ends Raven's custom control. Skipping leaves fan control disabled; LEDs are still available.")
   .setPositiveButton("Enable Fan Control",(d,w)->{prefs.edit().putBoolean("fanControlEnabled",true).apply();setupFanNotifications();}).setNegativeButton("Skip",(d,w)->{prefs.edit().putBoolean("fanControlEnabled",false).apply();if(FanService.running)startService(new Intent(this,FanService.class).setAction("stock").putExtra("mode",4));runGuidedChecks();}).show();
 }
 private static final int SETUP_FAN_NOTIFICATIONS=61;
 private static final int SETUP_NOTIFICATION_SETTINGS=7;
 private void setupFanNotifications(){
  ControlNotifications.ensure(this);
  if(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED){runGuidedChecks();return;}
  dialogBuilder().setTitle("Recovery alerts (optional)").setMessage("Allow notifications to receive recovery warnings. Routine fan, LED and CPU/GPU status is hidden by default. Controls and safeguards keep working. You can change each category separately in Settings.").setPositiveButton("Allow alerts",(d,w)->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},SETUP_FAN_NOTIFICATIONS)).setNegativeButton("Skip",(d,w)->runGuidedChecks()).show();
 }
 private void createFanNotificationChannel(){
  ControlNotifications.ensure(this);
 }
 private void openSetupNotificationSettings(){
  startActivityForResult(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
   .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()),SETUP_NOTIFICATION_SETTINGS);
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==SETUP_NOTIFICATION_SETTINGS)runGuidedChecks();else if(request==8&&tab.equals("Settings"))draw();
 }
 void runGuidedChecks(){
  if(busy)return;busy=true;AlertDialog progress=dialogBuilder().setTitle("2 of 3 · Checking your Odin").setMessage("Checking stock controls, reading sensors and retaining your original fan and LED recovery backups…").setCancelable(false).create();progress.show();
  io.execute(()->{String failure=null;try{readHardware();if(!checked)throw new Exception("No readable temperature sensors were found.");backupSummary=Root.run(this,"backup-create").substring(3);prefs.edit().putString("recoveryBackupSummary",backupSummary).putBoolean("setupCompleteV2",true).putString("recoveryVerifiedFirmware",Build.DISPLAY).apply();firmwareRecoveryPending=false;}catch(Exception e){checked=false;failure=e.getMessage();}final String error=failure;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;progress.dismiss();if(error!=null){report="Could not complete checks: "+error;dialogBuilder().setTitle("Checks need attention").setMessage(error).setPositiveButton("Try again",(d,w)->runGuidedChecks()).setNegativeButton("Close",null).show();return;}
   dialogBuilder().setTitle("3 of 3 · Ready to use").setMessage(Build.MODEL+" checks passed.\n\n"+DeviceState.backupDate(backupSummary)+"\n\nOriginal backups are retained outside app storage, including after uninstall/reinstall. Setup never replaces them with an applied profile. Fan control is "+(prefs.getBoolean("fanControlEnabled",false)?"enabled":"disabled")+". Add Raven Fan and Raven LED from Android's quick-tile editor.")
    .setPositiveButton("Finish",(d,w)->{draw();openQuickProfile();}).show();
  });});
 }
 String fanStatus(String status){return "Active: "+DeviceState.fan(this)+(FanService.running||status.startsWith("Could not")||status.startsWith("Stop could")||status.startsWith("System cooling resumed")?" · "+status:"");}
 // Read the active session's source, or resolve the same OEM source used at startup.
 // Never read hardware on the UI thread or change fan settings for this display.
 void refreshFanTemperature(){
  if(!resumed||fanTemperatureView==null)return;
  String controllerStatus=FanService.status;
  session.setText(fanStatus(controllerStatus));
  if(FanService.running){
   java.util.regex.Matcher reading=java.util.regex.Pattern.compile("^([0-9]+\\u00b0C)").matcher(controllerStatus);
   fanTemperatureView.setText(reading.find()?"Fan temperature: "+reading.group(1):"Fan temperature: Reading...");
   return;
  }
  if(temperaturePending||io.isShutdown())return;
  temperaturePending=true;
  io.execute(()->{
   String label="Fan temperature: Unavailable";
   try{
    String source=selectedStock>=0||!Build.MODEL.equals("Odin3")?Root.run(this,"oem-sensor").substring(3).trim():fanSensor;
    if(!FanService.validTemperatureSource(source))throw new IllegalArgumentException("Invalid source");
    long value=Long.parseLong(Root.run(this,"fan-temperature "+source).substring(3).trim());
    if(value<=0||value>250)throw new IllegalArgumentException("Invalid temperature");
    label="Fan temperature: "+value+"\u00b0C";
   }catch(Exception ignored){}
   final String reading=label;
   runOnUiThread(()->{temperaturePending=false;if(!resumed||isFinishing()||isDestroyed()||FanService.running)return;fanTemperature=reading;if(fanTemperatureView!=null)fanTemperatureView.setText(reading);});
  });
 }
 void fan(){
  final boolean extended=extendedFanRange(),rangeLocked=!extended&&CurvePoints.needsExtended(points,manual);LinearLayout c=card("Cooling profile","");Spinner profilePicker=profileSelector(c,true);if(rangeLocked)c.addView(text("This profile needs Extended fan speed range in Settings → Advanced before editing or applying it.",12,MUTED));
  LinearLayout fanReadings=new LinearLayout(this);fanReadings.setOrientation(LinearLayout.HORIZONTAL);fanReadings.setGravity(Gravity.TOP);c.addView(fanReadings);
  fanTemperatureView=text(fanTemperature,14,AppearanceColors.readable(accent,CARD));fanReadings.addView(fanTemperatureView,new LinearLayout.LayoutParams(-2,-2));
  session=text(fanStatus(FanService.status),14,AppearanceColors.readable(accent,CARD));LinearLayout.LayoutParams activeLayout=new LinearLayout.LayoutParams(0,-2,1);activeLayout.setMargins(dp(16),0,0,0);fanReadings.addView(session,activeLayout);refreshFanTemperature();
  boolean stock=selectedStock>=0;
  TextView hint=text(stock?"Stock profile · read only. Select Custom curve to edit.":"Drag points, or hold the graph to add a point. Changes stay in the draft until applied.",12,MUTED);
  FanGraph graph=new FanGraph(this,points,accent,TEXT,lightTheme?0xffd5d8e0:0xff48505c,extended);
  LinearLayout graphTools=new LinearLayout(this);graphTools.setGravity(Gravity.CENTER_VERTICAL);graphTools.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
  Button addPoint=stock?null:control("Add point",graph::addPoint,false);
  if(addPoint!=null){addPoint.setContentDescription("Add fan curve point");addPoint.setBackground(box(BUTTON,12));LinearLayout.LayoutParams addSize=new LinearLayout.LayoutParams(dp(108),dp(40));addSize.setMarginStart(dp(8));graphTools.addView(addPoint,addSize);}c.addView(graphTools);
  if(stock)showStockReference(graph,hint,selectedStock);
  else if(kind.equals("manual"))graph.manual(manual);
  c.addView(graph,new LinearLayout.LayoutParams(-1,dp(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?170:220)));
  graph.active(!rangeLocked);
  updateFanPointControls(graph,hint,addPoint);
  graph.changed=value->{
   points=value;
   updateFanPointControls(graph,hint,addPoint);
   if(!savedNames(true).contains(fanChoice)){fanChoice="Custom curve";profilePicker.setSelection(0);}
   saveDraft();
  };
  if(stock){action("Apply profile",this::applyFan,true);action("Use Smart",()->applyStock(4),false);return;}
  Switch manualMode=new Switch(this);
  manualMode.setText("Manual speed");
  manualMode.setTextColor(TEXT);
  manualMode.setTextSize(14);
  manualMode.setMinHeight(dp(48));
  manualMode.setSwitchPadding(dp(12));
  tintSwitch(manualMode);
  manualMode.setChecked(kind.equals("manual"));
  manualMode.setEnabled(!rangeLocked);
  c.addView(manualMode,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout manualControls=column();slider(manualControls,"Fan speed %",extended||rangeLocked?10:50,extended||rangeLocked?100:70,manual,n->{manual=n;graph.manual(n);});c.addView(manualControls);enableChildren(manualControls,kind.equals("manual")&&!rangeLocked);manualControls.setAlpha(kind.equals("manual")&&!rangeLocked?1:.35f);
  manualMode.setOnCheckedChangeListener((v,enabled)->{kind=enabled?"manual":"curve";if(selectedStock>=0||!savedNames(true).contains(fanChoice)){fanChoice="Custom curve";profilePicker.setSelection(0);}selectedStock=-1;if(enabled)graph.manual(manual);else graph.setCurve(points);updateFanPointControls(graph,hint,addPoint);enableChildren(manualControls,enabled);manualControls.setAlpha(enabled?1:.35f);saveDraft();});
  LinearLayout optionsRow=new LinearLayout(this);LinearLayout sensorColumn=column(),rampColumn=column();LinearLayout.LayoutParams sensorWidth=new LinearLayout.LayoutParams(0,-2,1),rampWidth=new LinearLayout.LayoutParams(0,-2,1);rampWidth.setMarginStart(dp(12));optionsRow.addView(sensorColumn,sensorWidth);optionsRow.addView(rampColumn,rampWidth);c.addView(optionsRow);sensorColumn.addView(text("Temperature source",14,TEXT));
  Spinner sensorPicker=fanOptionPicker();sensorPicker.setContentDescription("Fan temperature source");sensorPicker.setAdapter(adapter(FanOptions.SENSOR_LABELS));sensorPicker.setSelection(java.util.Arrays.asList(FanOptions.SENSORS).indexOf(fanSensor));sensorColumn.addView(sensorPicker,new LinearLayout.LayoutParams(-1,dp(48)));styleFanOption(sensorPicker);
  sensorPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){String value=FanOptions.SENSORS[pos];if(value.equals(fanSensor))return;fanSensor=value;fanTemperature="Fan temperature: Reading...";saveDraft();refreshFanTemperature();}});

  rampColumn.addView(text("Fan speed ramp",14,TEXT));
  Spinner rampPicker=fanOptionPicker();rampPicker.setContentDescription("Fan speed ramp");rampPicker.setAdapter(adapter(FanOptions.RAMP_LABELS));rampPicker.setSelection(java.util.Arrays.asList(FanOptions.RAMPS).indexOf(fanRamp));rampColumn.addView(rampPicker,new LinearLayout.LayoutParams(-1,dp(48)));styleFanOption(rampPicker);
  rampPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){String value=FanOptions.RAMPS[pos];if(value.equals(fanRamp))return;fanRamp=value;saveDraft();}});
  slider(c,"Ramp rate (% per second)",1,20,fanRampRate,n->{fanRampRate=n;saveDraft();});
  c.addView(text("Custom cooling pauses for screen off and uses OEM Smart. It resumes with fresh sensor readings after wake. Motor startup and thermal fallback take priority over the ramp.",12,MUTED));
  profileCard(true);action("Apply profile",this::applyFan,true);action("Use Smart",()->applyStock(4),false);
 }
 void updateFanPointControls(FanGraph graph,TextView hint,Button addPoint){if(addPoint==null)return;addPoint.setEnabled(graph.canAddPoint());hint.setText(kind.equals("manual")?"Turn off Manual speed to edit curve points.":graph.pointCount()+" / 8 points · Drag to adjust or hold to add.");}
 Spinner fanOptionPicker(){return new Spinner(this){final Paint arrow=new Paint(3);@Override protected void dispatchDraw(Canvas c){super.dispatchDraw(c);arrow.setColor(TEXT);float x=getWidth()-dp(20),y=getHeight()/2f;Path p=new Path();p.moveTo(x-dp(5),y-dp(3));p.lineTo(x+dp(5),y-dp(3));p.lineTo(x,y+dp(3));p.close();c.drawPath(p,arrow);}};}
 void styleFanOption(Spinner picker){picker.setPopupBackgroundDrawable(popupFrame());picker.setBackground(box(BUTTON,10));picker.setPaddingRelative(dp(12),0,dp(36),0);}
 private int[][] flatFanOutput(int speed){return new int[][]{{30,speed},{80,speed}};}
 private void showStockReference(FanGraph graph,TextView hint,int mode){
  if(mode!=4){graph.reference(flatFanOutput(mode==1?10:mode==5?50:0));return;}
  if(!Build.MODEL.equals("Odin3")){
   graph.reference(new int[][]{{35,16},{40,16},{50,23},{60,31},{70,38},{78,44}});
   return;
  }
  graph.reference(new int[][]{{0,0},{24,0},{25,20},{45,20},{65,45},{85,70},{105,100}});
  hint.setText("Stock Smart · read only · firmware defaults");
  io.execute(()->{
   try{
    String entry=Root.read("grep fan_temp_control_curve_point_key /data/user/0/com.odin.settings/shared_prefs/config.xml").trim();
    if(!entry.startsWith("<string"))return;
    org.xmlpull.v1.XmlPullParser parser=android.util.Xml.newPullParser();
    parser.setInput(new java.io.StringReader(entry));
    parser.nextTag();
    JSONArray saved=new JSONArray(parser.nextText());
    if(saved.length()<3||saved.length()>8)return;
    ArrayList<int[]> values=new ArrayList<>();
    int previous=-1;
    for(int i=0;i<saved.length();i++){
     JSONObject point=saved.getJSONObject(i);
     int t=point.optInt("x",point.optInt("a",-1)),speed=point.optInt("y",point.optInt("b",-1));
     if(t==Integer.MAX_VALUE&&i==saved.length()-1)break;
     if(t<=previous||t>105||speed<0||speed>100)return;
     if(i==1&&t>1)values.add(new int[]{t-1,0});
     values.add(new int[]{t,i==0?0:speed});
     previous=t;
    }
    if(values.size()<3)return;
    int[][] reference=values.toArray(new int[0][]);
    runOnUiThread(()->{if(graph.isAttachedToWindow()){graph.reference(reference);hint.setText("Stock Smart · read only · current Odin settings");}});
   }catch(Exception ignored){}
  });
 }
 void enableChildren(View v,boolean enabled){v.setEnabled(enabled);if(v instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)v;for(int i=0;i<group.getChildCount();i++)enableChildren(group.getChildAt(i),enabled);}}
 void applyFan(){if(selectedStock>=0){applyStock(selectedStock);return;}startFan();}
 void applyStock(int mode){if(!prefs.getBoolean("fanControlEnabled",false)){message("Enable Fan Control in Rerun Guided Setup before applying a fan mode.");return;}startForegroundService(new Intent(this,FanService.class).setAction("stock").putExtra("mode",mode));}
 void startFan(){
  try{validate();if(!prefs.getBoolean("fanControlEnabled",false))throw new IllegalArgumentException("Enable Fan Control in Rerun Guided Setup first.");if(!checked)throw new IllegalArgumentException("Rerun Guided Setup in Settings first.");if(zone.isEmpty())throw new IllegalArgumentException("The OEM temperature source is unavailable. Rerun Guided Setup.");}catch(Exception e){message(e.getMessage());return;}
  createFanNotificationChannel();
  saveDraft();startForegroundService(new Intent(this,FanService.class).setAction("apply").putExtra("kind",kind).putExtra("points",points).putExtra("manual",manual).putExtra("sensor",fanSensor).putExtra("rampMode",fanRamp).putExtra("rampRate",fanRampRate).putExtra("profileName",fanChoice));
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==SETUP_FAN_NOTIFICATIONS)runGuidedChecks();}
 String lightColor(int n){if(n>=4)return segmentData.optJSONObject(n-4).optString("color","FF8000");return n==0?left:n==1?right:n==2?sideLeft:sideRight;}
 void lightColor(int n,String color){if(n>=4){try{segmentData.getJSONObject(n-4).put("color",color);}catch(Exception e){throw new IllegalArgumentException(e);}return;}if(n==0)left=color;else if(n==1)right=color;else if(n==2)sideLeft=color;else sideRight=color;}
 int lightLevel(int n){return n<4?lightBrightness[n]:segmentData.optJSONObject(n-4).optInt("brightness",50);}
 void lightLevel(int n,int level){if(n<4)lightBrightness[n]=level;else try{segmentData.getJSONObject(n-4).put("brightness",level);}catch(Exception e){throw new IllegalArgumentException(e);}}
 void loadSegments(JSONObject j){segmentMode=Build.MODEL.equals("Odin3")&&j.optJSONArray("ringSegments")!=null;try{segmentData=RingSegments.read(j);}catch(Exception e){segmentMode=false;try{JSONObject plain=new JSONObject(j.toString());plain.remove("ringSegments");segmentData=RingSegments.uniform(plain);}catch(Exception ignored){}}normalizeSegmentRingMask();}
 void normalizeSegmentRingMask(){if(!segmentMode||segmentData.length()!=8)return;for(int ring=0;ring<2;ring++){boolean any=false;for(int pos=0;pos<4;pos++)any|=segmentData.optJSONObject(ring*4+pos).optBoolean("enabled",true);if(!any)setProfileLight(ring,false);}}
 JSONObject withSegments(JSONObject j)throws JSONException{if(segmentMode)j.put("ringSegments",new JSONArray(segmentData.toString()));return j;}
 String lightLabel(int n){return n<4?new String[]{"Left stick","Right stick","Left side","Right side"}[n]:(n<8?"Left stick · ":"Right stick · ")+RingSegments.POSITIONS[(n-4)%4];}
 String colorRequest(int editing,String hex,int level,boolean every)throws Exception{
  return colorRequest(editing,hex,level,every,true);
 }
 String colorRequest(int editing,String hex,int level,boolean every,boolean selectedOn)throws Exception{
  if(!segmentMode)return every?lightingRequest(new String[]{hex,hex,hex,hex},new int[]{level,level,level,level},"on"):(Build.MODEL.equals("Odin3")?"light-ring ":"light-one ")+editing+" "+hex+" "+level+(Build.MODEL.equals("Odin2")&&DeviceState.led(this).equals("System LEDs")?" system":"");
  JSONObject candidate=ledJSON();JSONArray a=RingSegments.read(candidate);
  for(int n=0;n<8;n++)if(every||(editing>=4?n==editing-4:n/4==editing))a.getJSONObject(n).put("color",hex).put("brightness",level).put("enabled",every||selectedOn);
  String mask=DeviceState.get(this,"joystick_light_enabled");if(!mask.matches("[01],[01]"))mask="0,0";int ring=editing>=4?(editing-4)/4:editing;String enabled=every?"11":!selectedOn?mask:ring==0?"1"+mask.charAt(2):""+mask.charAt(0)+"1";
  return ProfileActions.ledRequest(candidate.put("ringSegments",a).put("lightMask",enabled+"00"),false);
 }
 void styleSegmentButton(Button button,int index){JSONObject part=segmentData.optJSONObject(index);boolean enabled=part.optBoolean("enabled",true);int color=enabled?Color.parseColor("#"+part.optString("color","FF8000")):0xff101719;button.setBackground(box(color,10));button.setTextColor(enabled&&Color.luminance(color)>.5?Color.BLACK:enabled?Color.WHITE:MUTED);}
 /** Merge quick switch gestures; apply each latest frame without changing peer sections. */
 private final class SegmentSwitches {
  volatile boolean running;
  String packed,mask,pending,before,choice,editing;long revision;
  String livePacked()throws Exception{
   String owned=SegmentSession.packed(MainActivity.this);if(!owned.isEmpty())return owned;
   String colors=DeviceState.get(MainActivity.this,"joystick_led_light_picker_color");if(colors.equals("null"))colors="#2BE0D8,#2BE0D8";
   if(!colors.matches("#[A-Fa-f0-9]{6},#[A-Fa-f0-9]{6}"))throw new Exception("Cannot read the current ring colors");
   String brightness=DeviceState.get(MainActivity.this,"led_light_brightness_percent");float level=brightness.equals("null")?.5f:Float.parseFloat(brightness);if(!Float.isFinite(level)||level<0||level>1)throw new Exception("Cannot read current LED brightness");
   StringBuilder out=new StringBuilder();for(String hex:colors.split(",")){int rgb=Integer.parseInt(hex.substring(1),16);String scaled=String.format(Locale.ROOT,"%02X%02X%02X",(int)(((rgb>>16)&255)*level),(int)(((rgb>>8)&255)*level),(int)((rgb&255)*level));for(int i=0;i<4;i++)out.append(scaled);}return out.toString();
  }
  boolean change(int index,boolean on,Switch toggle){
   boolean previous=segmentData.optJSONObject(index).optBoolean("enabled",true);if(previous==on)return false;
   if((busy&&!running)||LedProfileService.isApplying()||!prefs.getBoolean("setupCompleteV2",false)){toggle.setChecked(previous);return false;}
   try{
    synchronized(this){
     if(!running){before=ledJSON().toString();choice=ledChoice;editing=ledEditingName;packed=livePacked();mask=DeviceState.get(MainActivity.this,"joystick_light_enabled");if(!mask.matches("[01],[01]"))mask="0,0";}
     JSONObject part=segmentData.getJSONObject(index);packed=SegmentColors.replace(packed,index,part.getString("color"),part.getInt("brightness"),on);
     if(on){mask=index<4?"1,"+mask.charAt(2):mask.charAt(0)+",1";setProfileLight(index/4,true);}
     part.put("enabled",on);normalizeSegmentRingMask();markLEDsEdited();saveDraft();pending="light-segments "+packed+" "+mask;revision++;
     if(!running){running=true;busy=true;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(false);io.execute(this::drain);}
    }
    return true;
   }catch(Exception e){toggle.setChecked(previous);message(e.getMessage());return false;}
  }
  void drain(){
   String error=null;long applied;
   while(true){String command;synchronized(this){if(pending==null){running=false;applied=revision;break;}command=pending;pending=null;}
    try{Root.run(MainActivity.this,command);DeviceState.ownLED(MainActivity.this,"Custom LEDs");}
    catch(Exception e){error=e.getMessage();synchronized(this){pending=null;running=false;applied=revision;}break;}
   }
   final String failure=error;final long finished=applied;
   runOnUiThread(()->{if(finished!=revision)return;busy=false;if(isFinishing()||isDestroyed())return;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(true);lastLED=DeviceState.ledSignature(MainActivity.this);if(failure!=null){try{loadLED(new JSONObject(before));ledChoice=choice;ledEditingName=editing;saveDraft();}catch(Exception ignored){}lightingStatus="Segment change failed";draw();message(failure);}else{if(ledProfilePicker!=null)ledProfilePicker.setSelection(0);lightingStatus="Segment switches applied";if(lightingStatusView!=null)lightingStatusView.setText(lightingStatus);}});
  }
 }
 void ringAlignment(int ring){
  if(busy||LedProfileService.isApplying())return;
  String key=ring==0?"ringRotationLeft":"ringRotationRight";
  String[] choices={"0° · Default","90° clockwise","180° clockwise","270° clockwise","360° · Same as default"};
  dialogBuilder().setTitle((ring==0?"Left":"Right")+" ring alignment")
   .setSingleChoiceItems(choices,prefs.getInt(key,0),(dialog,which)->{
    dialog.dismiss();if(busy||LedProfileService.isApplying())return;
    busy=true;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(false);
    io.execute(()->{String error=null;try{Root.ringRotation(this,ring,which%4);}catch(Exception e){error=e.getMessage();}final String failure=error;
     runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;lightingStatus=failure==null?"Ring alignment saved":"Ring alignment could not be applied";draw();if(failure!=null)message(failure);});});
   }).setNegativeButton("Cancel",null).show();
 }
 void circularChase(int ring,boolean on){
  if(busy||LedProfileService.isApplying()){draw();return;}
  if(on&&!prefs.getBoolean("setupCompleteV2",false)){draw();guidedSetup();return;}
  final String request;
  try{request=on?ProfileActions.ledRequest(ledJSON(),false):null;}catch(Exception e){draw();message(e.getMessage());return;}
  busy=true;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(false);
  io.execute(()->{String error=null;try{Root.ringChase(this,ring,on,request);if(on){DeviceState.ownLED(this,ledChoice.equals("Current LEDs")?"Custom LEDs":ledChoice);lastLED=DeviceState.ledSignature(this);}}catch(Exception e){error=e.getMessage();}final String failure=error;
   runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;lightingStatus=failure==null?(on?"Ring animation enabled":"Ring animation off"):"Ring animation could not be changed";draw();if(failure!=null)message(failure);});});
 }
 void chooseRingEffect(int ring){
  if(busy||LedProfileService.isApplying())return;
  dialogBuilder().setTitle((ring==0?"Left":"Right")+" ring effect").setSingleChoiceItems(new String[]{"Single-color chase","Rotate colors"},Root.ringEffect(this,ring),(dialog,mode)->{
   dialog.dismiss();if(busy||LedProfileService.isApplying())return;busy=true;
   io.execute(()->{String error=null;try{Root.ringEffect(this,ring,mode);}catch(Exception e){error=e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;draw();if(failure!=null)message(failure);});});
  }).setNegativeButton("Cancel",null).show();
 }
 boolean ensureRingSegments(){
  if(segmentMode)return true;
  if(!prefs.getBoolean("segmentsSupported",false)){message("Run device checks to confirm compatible ring controllers.");return false;}
  try{segmentData=RingSegments.uniform(ledJSON());segmentMode=true;markLEDsEdited();saveDraft();return true;}catch(Exception e){message(e.getMessage());return false;}
 }
 void outlined(Button b,boolean selected){int color=AppearanceColors.readable(accent,CARD);GradientDrawable bg=box(selected?accent:BUTTON,18);if(!selected)bg.setStroke(dp(1),color);b.setBackground(bg);b.setTextColor(selected?AppearanceColors.ink(accent):color);b.setSelected(selected);}
 boolean ringHasMultipleColors(int ring){
  try{JSONArray parts=RingSegments.read(ledJSON());String[] colors=new String[4];int[] levels=new int[4];boolean[] enabled=new boolean[4];for(int n=0;n<4;n++){JSONObject part=parts.getJSONObject(ring*4+n);colors[n]=part.getString("color");levels[n]=part.getInt("brightness");enabled[n]=part.getBoolean("enabled");}return SegmentColors.multipleColors(colors,levels,enabled);}catch(Exception e){return false;}
 }
 void ringSettings(int ring){
  if(busy)return;
  LinearLayout panel=column();panel.setPadding(dp(20),dp(8),dp(20),dp(12));
  Switch rotate=new Switch(this),chase=new Switch(this),reverse=new Switch(this);Switch[] switches={rotate,chase,reverse};String[] labels={"Rotate colors","Chase","Counterclockwise"};
  for(int n=0;n<3;n++){switches[n].setText(labels[n]);switches[n].setTextColor(TEXT);switches[n].setContentDescription((ring==0?"Left stick ":"Right stick ")+labels[n]);tintSwitch(switches[n]);panel.addView(switches[n],new LinearLayout.LayoutParams(-1,dp(44)));}
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);panel.addView(row);row.addView(text("Alignment",15,TEXT),new LinearLayout.LayoutParams(dp(110),dp(48)));
  Spinner alignment=new Spinner(this){final Paint arrow=new Paint(3);@Override protected void dispatchDraw(Canvas canvas){super.dispatchDraw(canvas);arrow.setColor(TEXT);float x=getWidth()-dp(20),y=getHeight()/2f;Path path=new Path();path.moveTo(x-dp(5),y-dp(3));path.lineTo(x+dp(5),y-dp(3));path.lineTo(x,y+dp(3));path.close();canvas.drawPath(path,arrow);}};
  alignment.setPopupBackgroundDrawable(popupFrame());alignment.setAdapter(adapter(new String[]{"0°","90°","180°","270°","360° (same as 0°)"}));alignment.setContentDescription((ring==0?"Left stick":"Right stick")+" alignment");GradientDrawable border=box(BUTTON,12);alignment.setBackground(border);alignment.setPaddingRelative(dp(12),0,dp(36),0);row.addView(alignment,new LinearLayout.LayoutParams(0,dp(48),1));
  final boolean[] updating={false};final int[] pendingSelection={-1};String key=ring==0?"ringRotationLeft":"ringRotationRight";
  Runnable refresh=()->{updating[0]=true;boolean running=Root.chaseOn(this,ring);int selection=pendingSelection[0]>=0?pendingSelection[0]:running?(Root.ringEffect(this,ring)==1?1:2):0;boolean rotating=selection==1;rotate.setChecked(rotating);chase.setChecked(selection==2);reverse.setChecked(Root.chaseReverse(this,ring));rotate.setEnabled(!busy&&(ringHasMultipleColors(ring)||rotating));rotate.setAlpha(rotate.isEnabled()?1:.45f);chase.setEnabled(!busy);reverse.setEnabled(!busy);alignment.setEnabled(!busy);if(!busy)alignment.setSelection(prefs.getInt(key,0));updating[0]=false;};
  AlertDialog dialog=dialogBuilder().setTitle((ring==0?"Left":"Right")+" stick effects").setView(panel).setNegativeButton("Close",null).create();
  java.util.function.IntConsumer apply=selection->{
   if(busy||LedProfileService.isApplying()){refresh.run();return;}
   if(selection>0&&!prefs.getBoolean("setupCompleteV2",false)){refresh.run();dialog.dismiss();guidedSetup();return;}
   if(selection>0&&!ensureRingSegments()){refresh.run();return;}
   final String request;try{request=selection>0?ProfileActions.ledRequest(ledJSON(),false):null;}catch(Exception e){refresh.run();message(e.getMessage());return;}
   pendingSelection[0]=selection;busy=true;refresh.run();io.execute(()->{String error=null;try{Root.ringAnimation(this,ring,selection,request);if(selection>0){DeviceState.ownLED(this,ledChoice.equals("Current LEDs")?"Custom LEDs":ledChoice);lastLED=DeviceState.ledSignature(this);}}catch(Exception e){error=e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;pendingSelection[0]=-1;if(isFinishing()||isDestroyed())return;refresh.run();draw();if(failure!=null)message(failure);});});
  };
  rotate.setOnCheckedChangeListener((v,on)->{if(!updating[0])apply.accept(on?1:0);});chase.setOnCheckedChangeListener((v,on)->{if(!updating[0])apply.accept(on?2:0);});
  reverse.setOnCheckedChangeListener((v,on)->{if(updating[0])return;if(busy){refresh.run();return;}prefs.edit().putBoolean(ring==0?"ringChaseLeftReverse":"ringChaseRightReverse",on).apply();});
  alignment.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int index,long id){int turns=index%4;if(updating[0]||turns==prefs.getInt(key,0))return;if(busy){refresh.run();return;}busy=true;refresh.run();io.execute(()->{String error=null;try{Root.ringRotation(MainActivity.this,ring,turns);}catch(Exception e){error=e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;pendingSelection[0]=-1;if(isFinishing()||isDestroyed())return;refresh.run();draw();if(failure!=null)message(failure);});});}});
  refresh.run();dialog.show();dialog.getWindow().setBackgroundDrawable(popupFrame());dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(440)),-2);
 }
 void setRingPower(int ring,boolean on){
  if(busy||LedProfileService.isApplying()){draw();return;}
  if(!prefs.getBoolean("setupCompleteV2",false)){draw();guidedSetup();return;}
  final String before=lightMask,choice=ledChoice;setProfileLight(ring,on);busy=true;
  io.execute(()->{String error=null;try{Root.run(this,"light-ring-enable "+(ring==0?"left":"right")+" "+(on?"1":"0"));String state=DeviceState.get(this,"joystick_light_enabled");DeviceState.ownLED(this,state.equals("0,0")?"Off":choice.equals("Current LEDs")?"Custom LEDs":choice);lastLED=DeviceState.ledSignature(this);}catch(Exception e){error=e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;if(failure!=null)lightMask=before;else{String state=DeviceState.get(this,"joystick_light_enabled");if(state.matches("[01],[01]"))setProfileLight(ring,state.charAt(ring*2)=='1');markLEDsEdited();saveDraft();}draw();if(failure!=null)message(failure);});});
 }
 void compactLEDProfileRow(){
  LinearLayout c=card("","");c.removeAllViews();c.setPadding(dp(12),dp(6),dp(12),dp(6));LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);c.addView(row);
  EditText name=new EditText(this);name.setSingleLine();name.setTextColor(TEXT);name.setHintTextColor(MUTED);name.setHint("Profile name");name.setContentDescription("LED profile name");name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});String selected=savedNames(false).contains(ledChoice)?ledChoice:savedNames(false).contains(ledEditingName)?ledEditingName:"";name.setText(selected);row.addView(name,new LinearLayout.LayoutParams(0,dp(44),1));
  Button save=control("Save profile",()->{try{String key=name.getText().toString().trim();if(key.isEmpty()||key.equals("Current LEDs")||key.equals("Custom curve")||key.endsWith(" · stock"))throw new IllegalArgumentException("Enter a profile name");JSONObject config=ledJSON();if(segmentMode)RingSegments.read(config);prefs.edit().putString("led:"+key,config.toString()).apply();ledChoice=key;ledEditingName=key;saveDraft();DeviceState.refreshTiles(this);draw();}catch(Exception e){message(e.getMessage());}},true);row.addView(save,new LinearLayout.LayoutParams(dp(108),dp(44)));
  Button delete=control("Delete",()->dialogBuilder().setTitle("Delete "+selected+"?").setPositiveButton("Delete",(d,w)->{prefs.edit().remove("led:"+selected).apply();ledChoice="Current LEDs";ledEditingName="";saveDraft();draw();DeviceState.refreshTiles(this);}).setNegativeButton("Cancel",null).show(),false);delete.setEnabled(!selected.isEmpty());LinearLayout.LayoutParams del=new LinearLayout.LayoutParams(dp(78),dp(44));del.setMarginStart(dp(6));row.addView(delete,del);
 }
 void compactLights(){
  LinearLayout c=card("LED profile","");c.setPadding(dp(14),dp(6),dp(14),dp(6));TextView heading=(TextView)c.getChildAt(0);c.removeView(heading);ledProfilePicker=profileSelector(c,false);c.removeView(ledProfilePicker);LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(heading,new LinearLayout.LayoutParams(dp(112),dp(44)));header.addView(ledProfilePicker,new LinearLayout.LayoutParams(0,dp(44),1));LinearLayout.LayoutParams profileRow=new LinearLayout.LayoutParams(-1,dp(44));profileRow.bottomMargin=dp(12);c.addView(header,profileRow);
  LinearLayout rings=new LinearLayout(this);c.addView(rings);LedRingView[] previews=new LedRingView[2];
  for(int n=0;n<2;n++){final int ring=n;final String editKey=ring==0?"segmentEditLeft":"segmentEditRight";final boolean editSegments=prefs.getBoolean(editKey,true);String label=n==0?"Left stick":"Right stick";LinearLayout column=column();column.setGravity(Gravity.CENTER_HORIZONTAL);rings.addView(column,new LinearLayout.LayoutParams(0,-2,1));int[] colors=new int[4],levels=new int[4];boolean[] enabled=new boolean[4];Runnable[] edits=new Runnable[4];
   for(int pos=0;pos<4;pos++){final int section=4+ring*4+pos;JSONObject part=segmentData.optJSONObject(ring*4+pos);colors[pos]=Color.parseColor("#"+(part==null?lightColor(ring):part.optString("color","FF8000")));levels[pos]=part==null?lightBrightness[ring]:part.optInt("brightness",50);enabled[pos]=part==null||part.optBoolean("enabled",true);edits[pos]=()->{if(busy)return;if(!editSegments)editLight(ring);else if(ensureRingSegments())editLight(section);};}
   previews[ring]=new LedRingView(this,label,colors,levels,enabled,BUTTON,TEXT,AppearanceColors.readable(accent,SURFACE),editSegments,"Effects",edits,()->ringSettings(ring));column.addView(previews[ring],new LinearLayout.LayoutParams(-1,dp(140)));
   boolean portrait=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT;LinearLayout toggles=new LinearLayout(this);toggles.setOrientation(portrait?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);toggles.setGravity(Gravity.CENTER);column.addView(toggles,new LinearLayout.LayoutParams(-1,dp(portrait?80:40)));Switch power=new Switch(this);power.setText("Enable");power.setTextColor(TEXT);power.setContentDescription(label+" power");tintSwitch(power);power.setChecked(profileLightMask().charAt(ring)=='1');toggles.addView(power,new LinearLayout.LayoutParams(-2,dp(40)));power.setOnCheckedChangeListener((v,on)->setRingPower(ring,on));Switch editing=new Switch(this);editing.setText("Segments");editing.setTextColor(TEXT);editing.setContentDescription(label+" segment editing");tintSwitch(editing);editing.setChecked(editSegments);LinearLayout.LayoutParams editSize=new LinearLayout.LayoutParams(-2,dp(40));editSize.setMarginStart(portrait?0:dp(12));toggles.addView(editing,editSize);editing.setOnCheckedChangeListener((v,on)->{if(busy){v.setChecked(editSegments);return;}prefs.edit().putBoolean(editKey,on).apply();draw();});
  }
  compactLEDProfileRow();
  final LinearLayout content=body;content.post(()->{if(content!=body||isFinishing()||isDestroyed())return;View viewport=(View)content.getParent();int actual=content.getPaddingTop()+content.getPaddingBottom();for(int i=0;i<content.getChildCount();i++){View child=content.getChildAt(i);LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)child.getLayoutParams();actual+=child.getMeasuredHeight()+p.topMargin+p.bottomMargin;}int size=Math.max(dp(104),Math.min(dp(144),dp(140)+viewport.getHeight()-actual));for(LedRingView preview:previews){android.view.ViewGroup.LayoutParams p=preview.getLayoutParams();p.height=size;preview.setLayoutParams(p);}});
 }
 void lights(){
  if(Build.MODEL.equals("Odin3")){compactLights();return;}
  boolean four=Build.MODEL.equals("Odin2");
  String[] labels={"Left stick","Right stick","Left side","Right side"};
  if(!four&&selectedLight>1)selectedLight=0;
  LinearLayout c=card("LED profile","");ledProfilePicker=profileSelector(c,false);
  if(Build.MODEL.equals("Odin3")){Switch sections=new Switch(this);sections.setText("Individual segments");sections.setTextColor(TEXT);tintSwitch(sections);sections.setChecked(segmentMode);sections.setContentDescription("Individual ring segments");c.addView(sections);sections.setOnCheckedChangeListener((v,on)->{if(busy){v.setChecked(segmentMode);return;}if(on&&!prefs.getBoolean("segmentsSupported",false)){v.setChecked(false);message("Run device checks to confirm compatible ring controllers.");return;}if(on&&!segmentMode){try{JSONObject plain=ledJSON();plain.remove("ringSegments");segmentData=RingSegments.uniform(plain);}catch(Exception e){message(e.getMessage());return;}}segmentMode=on;markLEDsEdited();saveDraft();draw();});}
  LinearLayout targets=new LinearLayout(this);
  String mask=profileLightMask();
  for(int target:four?new int[]{2,0,1,3}:new int[]{0,1}){
   LinearLayout light=column();
   light.setGravity(Gravity.CENTER_HORIZONTAL);
   light.addView(new LEDTarget(target,labels[target]),new LinearLayout.LayoutParams(-1,dp(82)));
   Switch enabled=new Switch(this);
   tintSwitch(enabled);
   enabled.setContentDescription(labels[target]+" enabled in profile");
   enabled.setChecked(mask.charAt(target)=='1');
   light.addView(enabled,new LinearLayout.LayoutParams(-2,dp(48)));
   if(segmentMode&&target<2){LinearLayout sections=new LinearLayout(this);for(int pos=0;pos<4;pos++){final int index=target*4+pos,edit=index+4;LinearLayout section=column();Button pick=control(RingSegments.POSITIONS[pos],()->{if(!busy)editLight(edit);},false);pick.setTextSize(11);pick.setContentDescription(lightLabel(edit));GradientDrawable chip=box(Color.parseColor("#"+lightColor(edit)),10);pick.setBackground(chip);pick.setTextColor(Color.luminance(Color.parseColor("#"+lightColor(edit)))>.5?Color.BLACK:Color.WHITE);styleSegmentButton(pick,index);section.addView(pick,new LinearLayout.LayoutParams(-1,dp(48)));Switch active=new Switch(this);tintSwitch(active);active.setChecked(segmentData.optJSONObject(index).optBoolean("enabled",true));active.setContentDescription(lightLabel(edit)+" enabled in profile");section.addView(active,new LinearLayout.LayoutParams(-2,dp(40)));active.setOnCheckedChangeListener((v,on)->{if(segmentSwitches.change(index,on,active)){styleSegmentButton(pick,index);light.getChildAt(0).invalidate();enabled.setChecked(profileLightMask().charAt(target)=='1');}});sections.addView(section,new LinearLayout.LayoutParams(0,-2,1));}light.addView(sections);}
   if(segmentMode&&target<2){final int ring=target;Button rotation=control("Alignment · "+(prefs.getInt(target==0?"ringRotationLeft":"ringRotationRight",0)*90)+"°",()->ringAlignment(ring),false);rotation.setContentDescription(labels[target]+" ring alignment");light.addView(rotation,new LinearLayout.LayoutParams(-1,dp(48)));}
   if(segmentMode&&target<2){final int ring=target;Switch chase=new Switch(this);chase.setText("Animate ring");chase.setTextColor(TEXT);tintSwitch(chase);chase.setChecked(Root.chaseOn(this,ring));chase.setContentDescription(labels[target]+" animation");light.addView(chase);chase.setOnCheckedChangeListener((v,on)->circularChase(ring,on));
    Button effect=control(Root.ringEffect(this,ring)==1?"Rotate colors":"Single-color chase",()->chooseRingEffect(ring),false);effect.setContentDescription(labels[target]+" animation effect");light.addView(effect,new LinearLayout.LayoutParams(-1,dp(48)));
    Button direction=control(Root.chaseReverse(this,ring)?"Counterclockwise":"Clockwise",()->{if(busy||LedProfileService.isApplying())return;prefs.edit().putBoolean(ring==0?"ringChaseLeftReverse":"ringChaseRightReverse",!Root.chaseReverse(this,ring)).apply();draw();},false);direction.setContentDescription(labels[target]+" chase direction");light.addView(direction,new LinearLayout.LayoutParams(-1,dp(48)));
   }
   enabled.setOnCheckedChangeListener((view,on)->{
    if(busy||LedProfileService.isApplying()){
     boolean previous=profileLightMask().charAt(target)=='1';
     if(on!=previous)view.setChecked(previous);
     return;
    }
    setProfileLight(target,on);
    markLEDsEdited();
    ledProfilePicker.setSelection(0);
    saveDraft();
   });
   targets.addView(light,new LinearLayout.LayoutParams(0,-2,1));
  }
  c.addView(targets);
  if(segmentMode)c.addView(text("Each ring has its own effect and direction. Rotate colors keeps the lit sections on. Chase moves the first lit section’s color and brightness around the ring. Disabled sections stay dark; animation pauses in standby. Turning animation off leaves the saved pattern still.",12,MUTED));
  c.addView(text(segmentMode?"Segment switches apply immediately and retain each section’s color and brightness. Save a profile to keep your choices.":"Use the switches to choose which LEDs the profile turns on. Tap a light to edit its color. Saving a color turns that light on.",12,MUTED));
  lightingStatusView=text(lightingStatus,13,MUTED);c.addView(lightingStatusView);
  profileCard(false);
  action("Turn on LEDs",this::turnOnLEDs,true);
  action("Turn off LEDs",()->lightingTask(()->{String before=DeviceState.led(this);if(!before.equals("Off"))prefs.edit().putString("lastLEDProfile",before).apply();String result=Root.run(this,"light-off");return result;},"LEDs off"),false);

 }
 String profileLightMask(){
  if(!lightMask.isEmpty())return lightMask;
  String sides=sideLights.equals("keep")?readLightFlag("left_handle_light_enabled")+readLightFlag("right_handle_light_enabled"):sideLights.equals("on")?"11":"00";
  return "11"+sides;
 }
 String readLightFlag(String key){return DeviceState.get(this,key).equals("1")?"1":"0";}
 void setProfileLight(int target,boolean enabled){
  StringBuilder mask=new StringBuilder(profileLightMask());
  mask.setCharAt(target,enabled?'1':'0');
  lightMask=mask.toString();
 }
 void turnOnLEDs(){
  if(!prefs.getBoolean("setupCompleteV2",false)){guidedSetup();return;}
  try{
   String request=ProfileActions.ledRequest(ledJSON(),Build.MODEL.equals("Odin2"));
   saveDraft();
   lightingTask(()->Root.run(this,request),"LED profile applied");
  }catch(Exception e){message(e.getMessage());}
 }
 void editLight(int editing){
  editingLight=true;
  final boolean[] selectedEnabled={editing<4||!segmentMode||segmentData.optJSONObject(editing-4).optBoolean("enabled",true)};
  String[] labels={"Left stick","Right stick","Left side","Right side"};LinearLayout editor=column();editor.setPadding(dp(24),dp(8),dp(24),dp(8));boolean narrow=getResources().getConfiguration().screenWidthDp<440;
  int initial=DEFAULT_ACCENT;try{initial=Color.parseColor("#"+lightColor(editing));}catch(Exception ignored){}
  ColorWheelView ledWheel=new ColorWheelView(this,initial,TEXT);ledWheel.setContentDescription("LED hue and saturation wheel");LinearLayout controls=new LinearLayout(this);controls.setOrientation(narrow?1:0);controls.addView(ledWheel,new LinearLayout.LayoutParams(dp(176),dp(176)));LinearLayout fields=column();fields.setPadding(narrow?0:dp(20),0,0,0);controls.addView(fields,narrow?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
  TextView swatch=text("",16,TEXT);swatch.setGravity(Gravity.CENTER);swatch.setContentDescription(lightLabel(editing)+" color preview");swatch.setBackground(box(initial,16));LinearLayout sampleRow=new LinearLayout(this);sampleRow.setGravity(Gravity.CENTER_VERTICAL);fields.addView(sampleRow,new LinearLayout.LayoutParams(-1,dp(40)));sampleRow.addView(swatch,new LinearLayout.LayoutParams(0,dp(40),1));
  Switch segmentPower=editing>=4&&segmentMode?new Switch(this):null;if(segmentPower!=null){segmentPower.setText("On");segmentPower.setTextColor(TEXT);segmentPower.setContentDescription(lightLabel(editing)+" enabled");tintSwitch(segmentPower);segmentPower.setChecked(selectedEnabled[0]);LinearLayout.LayoutParams powerSize=new LinearLayout.LayoutParams(-2,dp(40));powerSize.setMarginStart(dp(12));sampleRow.addView(segmentPower,powerSize);}
  EditText rgb=new EditText(this);rgb.setSingleLine();rgb.setTextColor(TEXT);rgb.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);rgb.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);rgb.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});rgb.setContentDescription(lightLabel(editing)+" hex color");fields.addView(rgb,new LinearLayout.LayoutParams(-1,dp(48)));
  RgbControls channels=new RgbControls(fields,ledWheel);
  final int[] level={lightLevel(editing)};TextView brightnessCaption=text("Brightness: "+level[0]+"%",12,MUTED);fields.addView(brightnessCaption);SeekBar dimmer=new SeekBar(this);tintSlider(dimmer);dimmer.setMax(100);dimmer.setProgress(level[0]);dimmer.setContentDescription("Light brightness");fields.addView(dimmer,new LinearLayout.LayoutParams(-1,dp(40)));editor.addView(controls);
  LinearLayout presets=new LinearLayout(this);for(int color:COLOR_PRESETS){Button preset=colorPreset(color,()->ledWheel.setColor(color));preset.setContentDescription(String.format(Locale.ROOT,"LED preset #%06X",color&0xffffff));presets.addView(preset,new LinearLayout.LayoutParams(0,dp(42),1));}editor.addView(presets);
  RingPreview preview=Build.MODEL.equals("Odin3")&&prefs.getBoolean("setupCompleteV2",false)?new RingPreview(editing,rgb):null;
  if(preview!=null)preview.selectedOn=selectedEnabled[0];
  if(segmentPower!=null)segmentPower.setOnCheckedChangeListener((v,on)->{if(busy){v.setChecked(selectedEnabled[0]);return;}selectedEnabled[0]=on;if(preview!=null){preview.selectedOn=on;preview.schedule(rgb.getText().toString(),level[0]);}});
  final boolean[] updating={false};
  ledWheel.changed=color->{
   String hex=String.format(Locale.ROOT,"#%06X",color&0xffffff);
   if(!updating[0]){
    updating[0]=true;
    rgb.setText(hex);
    updating[0]=false;
   }
   rgb.setError(null);
   swatch.setBackground(box(color,16));
   channels.sync(color);
   if(preview!=null)preview.schedule(hex,level[0]);
  };
  rgb.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence v,int a,int n,int f){}
   public void onTextChanged(CharSequence v,int a,int before,int count){}
   public void afterTextChanged(android.text.Editable v){
    if(updating[0]||!v.toString().matches("#?[A-Fa-f0-9]{6}"))return;
    updating[0]=true;
    ledWheel.setColor(Color.parseColor("#"+v.toString().replace("#","")));
    updating[0]=false;
   }
  });
  dimmer.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int value,boolean user){if(user){level[0]=value;brightnessCaption.setText("Brightness: "+value+"%");if(preview!=null)preview.schedule(rgb.getText().toString(),value);}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});ledWheel.setColor(initial);
  LinearLayout footer=new LinearLayout(this);
  footer.setPadding(0,dp(8),0,0);
  Button cancel=control("Cancel",()->{},false);
  Button defaults=control("Default",()->ledWheel.setColor(DEFAULT_ACCENT),false);
  Button save=control("Save",()->{},false);
  Button[] footerButtons={cancel,defaults,save};
  pickerActions(footer,cancel,defaults,save);
  editor.addView(footer);
  ScrollView scroll=new ScrollView(this);scroll.addView(editor);
  int editorWidth=Math.min(getResources().getDisplayMetrics().widthPixels-dp(40),dp(600))-dp(48);
  editor.measure(View.MeasureSpec.makeMeasureSpec(editorWidth,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  int height=Math.min(editor.getMeasuredHeight(),getResources().getDisplayMetrics().heightPixels-dp(100));scroll.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1,height));
  AlertDialog dialog=dialogBuilder().setView(scroll).create();
  ledEditor=dialog;
  activeRingPreview=preview;
  dialog.setOnDismissListener(d->{
   ledEditor=null;
   activeRingPreview=null;
   if(preview!=null)preview.close();
   else editingLight=false;
  });
  dialog.setOnShowListener(d->{
   dialog.getWindow().setBackgroundDrawable(popupFrame());dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(40),dp(600)),-2);
   if(preview!=null)preview.enabled=true;
   cancel.setOnClickListener(v->{if(!busy)dialog.dismiss();});
   java.util.function.Consumer<Boolean> apply=every->{
    if(busy||!channels.valid())return;String hex=rgb.getText().toString().replace("#","").toUpperCase(Locale.ROOT);if(!hex.matches("[A-Fa-f0-9]{6}")){rgb.setError("Enter six RGB hex digits");return;}
    final int appliedLevel=level[0];final boolean appliedEnabled=every||selectedEnabled[0];
    Runnable commit=()->{if(segmentMode){try{for(int n=0;n<8;n++)if(every||(editing>=4?n==editing-4:n/4==editing))segmentData.getJSONObject(n).put("color",hex).put("brightness",appliedLevel).put("enabled",appliedEnabled);}catch(Exception e){message(e.getMessage());}}markLEDsEdited();if(every){for(int n=0;n<(Build.MODEL.equals("Odin2")?4:2);n++){lightColor(n,hex);lightBrightness[n]=appliedLevel;}lightMask="1111";}else{lightColor(editing,hex);lightLevel(editing,appliedLevel);if(appliedEnabled)setProfileLight(editing>=4?(editing-4)/4:editing,true);normalizeSegmentRingMask();}saveDraft();dialog.dismiss();draw();};
    if(preview!=null)preview.pause();
    busy=true;dialog.setCancelable(false);for(Button button:footerButtons)button.setEnabled(false);save.setText("Saving…");
    final boolean analogBefore=ProfileActions.groupOn(this,true),sideBefore=ProfileActions.groupOn(this,false);
    final String request;try{request=colorRequest(editing,hex,appliedLevel,every,appliedEnabled);}catch(Exception e){busy=false;dialog.setCancelable(true);for(Button button:footerButtons)button.setEnabled(true);save.setText("Save");rgb.setError(e.getMessage());return;}
    io.execute(()->{String error=null;try{Root.run(this,request);if(preview!=null)preview.committed=true;if(every||Build.MODEL.equals("Odin3"))DeviceState.ownLED(this,"Custom LEDs");else DeviceState.ownSingleLED(this,editing,analogBefore,sideBefore);lastLED=DeviceState.ledSignature(this);}catch(Exception e){error=e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;if(failure==null){lightingStatus=every?"Lighting colors applied":lightLabel(editing)+" color applied";commit.run();}else{if(preview!=null)preview.enabled=true;dialog.setCancelable(true);for(Button button:footerButtons)button.setEnabled(true);save.setText("Save");rgb.setError(failure);}});});
   };
   save.setOnClickListener(v->apply.accept(false));
  });
  dialog.show();
 }
 /** Coalesces picker gestures and restores the stock ring state when dismissed. */
 private final class RingPreview {
  final int ring;
  final EditText field;
  boolean enabled,scheduled,inFlight,closed,selectedOn=true;
  volatile boolean committed;
  String nextCommand;
  String original,previewSignature,originalSegments="",originalFallback;
  final Runnable send=this::sendPreview;
  void sendPreview(){
   scheduled=false;
   inFlight=true;
   String request=nextCommand;
   io.execute(()->{
    try{
     String current=DeviceState.ledSignature(MainActivity.this);
     if(original==null||!current.equals(previewSignature)){
      originalSegments=SegmentSession.packed(MainActivity.this);
      originalFallback=prefs.getString("segmentStockColors",null);
      original=DeviceState.get(MainActivity.this,"joystick_led_light_picker_color")+" "
       +DeviceState.get(MainActivity.this,"led_light_brightness_percent")+" "
       +DeviceState.get(MainActivity.this,"joystick_light_enabled");
     }
     try{Root.run(MainActivity.this,request);}
     finally{previewSignature=DeviceState.ledSignature(MainActivity.this);}
    }catch(Exception e){runOnUiThread(()->{if(enabled)field.setError(e.getMessage());});}
    finally{runOnUiThread(()->{
     inFlight=false;
     if(enabled&&!request.equals(nextCommand))queue();
    });}
   });
  }
  RingPreview(int ring,EditText field){this.ring=ring;this.field=field;}
  void schedule(String hex,int level){
   if(!enabled||!hex.matches("#?[A-Fa-f0-9]{6}"))return;
   try{nextCommand=colorRequest(ring,hex.replace("#",""),level,false,selectedOn);}catch(Exception e){field.setError(e.getMessage());return;}
   queue();
  }
  void queue(){
   if(!scheduled&&!inFlight){scheduled=true;timer.postDelayed(send,85);}
  }
  void pause(){enabled=false;scheduled=false;timer.removeCallbacks(send);}
  void close(){
   if(closed)return;
   closed=true;
   pause();
   if(committed){editingLight=false;return;}
   io.execute(()->{
    String error=null;
    try{
     if(!committed&&original!=null&&DeviceState.ledSignature(MainActivity.this).equals(previewSignature)){
      String[] state=original.split(" ",-1);
      if(state.length!=3||!state[0].matches("null|#[A-Fa-f0-9]{6},#[A-Fa-f0-9]{6}")
        ||!state[1].matches("null|[0-9]+(\\.[0-9]+)?")||!state[2].matches("null|[01],[01]"))
       throw new IllegalStateException("Invalid original ring settings");
      if(!originalSegments.isEmpty()){
       if(originalFallback!=null)prefs.edit().putString("segmentStockColors",originalFallback).commit();
       Root.run(MainActivity.this,"light-segments "+originalSegments+" "+(state[2].equals("null")?"0,0":state[2]));
      }else Root.run(MainActivity.this,"light-ring-restore "+Root.q(state[0])+" "+state[1]+" "+state[2]);
     }
    }catch(Exception e){error=e.getMessage();}
    final String failure=error;
    runOnUiThread(()->{editingLight=false;if(failure!=null&&!isDestroyed()&&!isFinishing())message(failure);});
   });
  }
 }
 String lightingRequest(String[] colors,int[] levels,String sides){
  if(Build.MODEL.equals("Odin2"))return "light-zones "+colors[0]+" "+colors[1]+" "+colors[2]+" "+colors[3]+" "+levels[0]+" "+levels[1]+" "+levels[2]+" "+levels[3]+" "+sides;
  String[] scaled=new String[2];for(int n=0;n<2;n++){int c=Color.parseColor("#"+colors[n]);scaled[n]=String.format(Locale.ROOT,"%02X%02X%02X",Color.red(c)*levels[n]/100,Color.green(c)*levels[n]/100,Color.blue(c)*levels[n]/100);}return "light "+scaled[0]+" "+scaled[1]+" 100";
 }
 void lightingTask(Work action,String success){
  if(busy)return;GameProfileSession.globalChoice(this,"led");final String appliedChoice=ledChoice;busy=true;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(false);lightingStatus="Working…";if(lightingStatusView!=null)lightingStatusView.setText(lightingStatus);
  io.execute(()->{String error=null;try{action.run();DeviceState.ownLED(this,success.equals("LEDs off")?"Off":appliedChoice.equals("Current LEDs")?"Custom LEDs":appliedChoice);lastLED=DeviceState.ledSignature(this);}catch(Exception e){error="Could not complete: "+e.getMessage();}final String failure=error;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;if(ledProfilePicker!=null)ledProfilePicker.setEnabled(true);lightingStatus=failure==null?success:"Lighting change could not be completed";if(lightingStatusView!=null)lightingStatusView.setText(lightingStatus);if(failure!=null)message(failure);});});
 }
 EditText colorField(LinearLayout c,String label,String value){c.addView(text(label,15,TEXT));EditText e=new EditText(this);e.setSingleLine();e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);e.setTextColor(TEXT);e.setText(value);e.setSelectAllOnFocus(true);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});e.setContentDescription(label);c.addView(e);return e;}
 ArrayList<String> savedNames(boolean fan){ArrayList<String> names=new ArrayList<>();String prefix=fan?"fan:":"led:";for(String key:prefs.getAll().keySet())if(key.startsWith(prefix))names.add(key.substring(prefix.length()));Collections.sort(names,String.CASE_INSENSITIVE_ORDER);return names;}
 ArrayList<String> choices(boolean fan){ArrayList<String> names=new ArrayList<>();if(fan)Collections.addAll(names,"Custom curve","Quiet · stock","Smart · stock","Sport · stock");else names.add("Current LEDs");names.addAll(savedNames(fan));return names;}
 Spinner profileSelector(LinearLayout c,boolean fan){ArrayList<String> names=choices(fan);Spinner picker=new Spinner(this){final Paint arrow=new Paint(3);@Override protected void dispatchDraw(Canvas canvas){super.dispatchDraw(canvas);arrow.setColor(MUTED);float x=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL?dp(20):getWidth()-dp(20),y=getHeight()/2f;Path path=new Path();path.moveTo(x-dp(5),y-dp(3));path.lineTo(x+dp(5),y-dp(3));path.lineTo(x,y+dp(3));path.close();canvas.drawPath(path,arrow);}};picker.setPopupBackgroundDrawable(popupFrame());picker.setContentDescription(fan?"Fan profile":"LED profile");GradientDrawable outline=box(BUTTON,12);outline.setStroke(dp(1),MUTED);picker.setBackground(outline);picker.setPaddingRelative(dp(12),0,dp(36),0);String[] shown=new String[names.size()];for(int n=0;n<shown.length;n++)shown[n]=fan?ProfileActions.displayName(names.get(n)):names.get(n);picker.setAdapter(adapter(shown));String selection=fan?fanChoice:ledChoice;picker.setSelection(Math.max(0,names.indexOf(selection)));c.addView(picker,new LinearLayout.LayoutParams(-1,dp(48)));picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int index,long id){String name=names.get(index);if(name.equals(fan?fanChoice:ledChoice))return;if(!fan&&(busy||LedProfileService.isApplying())){picker.setSelection(Math.max(0,names.indexOf(ledChoice)));return;}try{selectProfile(fan,name);saveDraft();draw();if(!fan&&!name.equals("Current LEDs"))turnOnLEDs();}catch(Exception e){picker.setSelection(Math.max(0,names.indexOf(fan?fanChoice:ledChoice)));message("Profile could not be loaded: "+e.getMessage());}}});return picker;}
 void selectProfile(boolean fan,String name)throws Exception{if(fan){lastFan=DeviceState.get(this,"fan_mode");int stock=name.equals("Quiet · stock")?1:name.equals("Smart · stock")?4:name.equals("Sport · stock")?5:-1;if(stock>=0){fanChoice=name;selectedStock=stock;kind="curve";return;}if(name.equals("Custom curve")){fanChoice=name;selectedStock=-1;kind="curve";return;}loadFan(new JSONObject(prefs.getString("fan:"+name,"{}")));fanChoice=name;}else{ledChoice=name;ledEditingName=name.equals("Current LEDs")?"":name;if(!name.equals("Current LEDs"))loadLED(new JSONObject(prefs.getString("led:"+name,"{}")));}}
 JSONObject fanJSON()throws JSONException{return new JSONObject().put("sensor",fanSensor).put("rampMode",fanRamp).put("rampRate",fanRampRate).put("points",points).put("kind",kind).put("manual",manual).put("zone",zone).put("stockMode",selectedStock);}
 JSONObject ledJSON()throws JSONException{return withSegments(new JSONObject().put("left",left).put("right",right).put("sideLeft",sideLeft).put("sideRight",sideRight).put("sideLights",sideLights).put("lightMask",lightMask).put("lightingZones",1).put("lightBrightness",new JSONArray().put(lightBrightness[0]).put(lightBrightness[1]).put(lightBrightness[2]).put(lightBrightness[3])));}
 void loadFan(JSONObject j){fanSensor=FanOptions.sensor(j);fanRamp=FanOptions.ramp(j);fanRampRate=FanOptions.rate(j);String candidate=j.optString("points",CurvePoints.defaults());CurvePoints.parse(candidate,true);int requested=FanCurve.manual(j.optInt("manual",55),true);String requestedKind=j.optString("kind","curve").equals("manual")?"manual":"curve";points=candidate;kind=requestedKind;manual=requested;zone=prefs.getString("oemZone",zone);selectedStock=-1;}
 void loadLED(JSONObject j){if(RingSegments.present(j)&&!Build.MODEL.equals("Odin3"))throw new IllegalArgumentException("This profile uses Odin 3 ring segments.");left=j.optString("left","FF8000");right=j.optString("right",left);sideLeft=j.optString("sideLeft",left);sideRight=j.optString("sideRight",right);lightMask=ProfileActions.lightMask(j);sideLights=j.optString("sideLights","keep");if(!sideLights.equals("on")&&!sideLights.equals("off"))sideLights="keep";JSONArray levels=j.optJSONArray("lightBrightness");for(int n=0;n<4;n++)lightBrightness[n]=Math.max(0,Math.min(100,levels==null?j.optInt("brightness",50):levels.optInt(n,50)));loadSegments(j);}
 void profileCard(boolean fan){LinearLayout c=card("","");c.removeAllViews();c.setPadding(dp(12),dp(6),dp(12),dp(6));LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);c.addView(row);EditText name=new EditText(this);name.setSingleLine();name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);name.setTextColor(TEXT);name.setHintTextColor(MUTED);name.setHint(fan?"Fan profile name":"LED profile name");name.setContentDescription(fan?"Fan profile name":"LED profile name");name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});String current=fan?fanChoice:ledChoice;if(savedNames(fan).contains(current))name.setText(current);else if(!fan&&savedNames(false).contains(ledEditingName))name.setText(ledEditingName);row.addView(name,new LinearLayout.LayoutParams(0,dp(44),1));
  Button save=control("Save profile",()->{try{String key=name.getText().toString().trim();if(fan&&key.matches("(?i)(quiet|smart|sport)"))throw new IllegalArgumentException("Stock profiles are read-only. Choose a different name for your custom profile.");if(key.isEmpty())throw new IllegalArgumentException("Enter a profile name");if(key.equals("Custom curve")||key.equals("Current LEDs")||key.endsWith(" · stock"))throw new IllegalArgumentException("Choose a different profile name");if(fan){validate();prefs.edit().putString("fan:"+key,fanJSON().toString()).apply();fanChoice=key;}else{for(int n=0;n<4;n++)if(!lightColor(n).matches("[A-Fa-f0-9]{6}"))throw new IllegalArgumentException("Use valid LED colors");lightMask=profileLightMask();prefs.edit().putString("led:"+key,ledJSON().toString()).apply();ledChoice=key;ledEditingName=key;}saveDraft();draw();DeviceState.refreshTiles(this);if(fan)applyFan();else lightingStatus="LED profile saved";}catch(Exception e){message(e.getMessage());}},true);row.addView(save,new LinearLayout.LayoutParams(dp(108),dp(44)));
  String selected=fan?fanChoice:ledChoice;boolean removable=savedNames(fan).contains(selected);Button delete=control("Delete",()->dialogBuilder().setTitle("Delete "+selected+"?").setPositiveButton("Delete",(d,w)->{prefs.edit().remove((fan?"fan:":"led:")+selected).apply();if(fan)fanChoice="Custom curve";else ledChoice="Current LEDs";saveDraft();draw();DeviceState.refreshTiles(this);}).setNegativeButton("Cancel",null).show(),false);delete.setEnabled(removable);LinearLayout.LayoutParams del=new LinearLayout.LayoutParams(dp(78),dp(44));del.setMarginStart(dp(6));row.addView(delete,del);
 }
 void migrateProfiles(){if(prefs.getBoolean("separateProfilesV1",false))return;android.content.SharedPreferences.Editor edit=prefs.edit();for(String key:prefs.getAll().keySet())if(key.startsWith("saved:")){try{JSONObject j=new JSONObject(prefs.getString(key,"{}"));JSONObject f=new JSONObject();for(String field:new String[]{"kind","manual","zone"})if(j.has(field))f.put(field,j.get(field));f.put("points",legacyPoints(j));edit.putString("fan:"+key.substring(6),f.toString());JSONObject led=new JSONObject();for(String field:new String[]{"left","right","sideLeft","sideRight","sideLights","brightness","lightBrightness","lightingZones"})if(j.has(field))led.put(field,j.get(field));edit.putString("led:"+key.substring(6),led.toString());}catch(Exception ignored){}}edit.putBoolean("separateProfilesV1",true).apply();}
 void markLEDsEdited(){if(savedNames(false).contains(ledChoice))ledEditingName=ledChoice;ledChoice="Current LEDs";}
 void normalizeLEDChoice(){if(ledChoice.equals("Current LEDs"))return;try{String saved=prefs.getString("led:"+ledChoice,null);if(saved==null){markLEDsEdited();return;}JSONObject j=new JSONObject(saved);String[] values={j.optString("left","FF8000"),j.optString("right",j.optString("left","FF8000")),j.optString("sideLeft",j.optString("left","FF8000")),j.optString("sideRight",j.optString("right","FF8000"))};JSONArray b=j.optJSONArray("lightBrightness");boolean same=lightMask.equals(ProfileActions.lightMask(j))&&sideLights.equals(j.optString("sideLights","keep"));for(int n=0;n<4;n++)same&=lightColor(n).equalsIgnoreCase(values[n])&&lightBrightness[n]==(b==null?j.optInt("brightness",50):b.optInt(n,50));same&=segmentMode==(j.optJSONArray("ringSegments")!=null);if(segmentMode)same&=segmentData.toString().equals(RingSegments.read(j).toString());if(!same)markLEDsEdited();}catch(Exception e){markLEDsEdited();}}
 String legacyPoints(JSONObject j){try{int a=j.optInt("off",45),b=j.optInt("on",50),c=j.optInt("full",75),lo=j.optInt("low",50),hi=j.optInt("high",70);FanCurve.validate(a,b,c,lo,hi);String value=a+":0,"+b+":"+lo+","+c+":"+hi;CurvePoints.parse(value);return value;}catch(Exception e){return CurvePoints.defaults();}}
 void openQuickProfile(){String type=getIntent().getStringExtra("quickProfile");if(type==null||!prefs.getBoolean("setupCompleteV2",false))return;getIntent().removeExtra("quickProfile");if(!java.util.Arrays.asList("led","fan","cpu").contains(type)){message("Unknown profile picker.");return;}if(type.equals("cpu")){tab="Performance";draw();performance.quickProfiles();return;}boolean fan=type.equals("fan");tab=fan?"Fan":"LEDs";draw();ArrayList<String> list=fan?choices(true):savedNames(false);if(fan)list.remove("Custom curve");if(list.isEmpty()){message("Save an LED profile in the LEDs tab to use it from Raven LED.");return;}dialogBuilder().setTitle(fan?"Raven Fan · "+DeviceState.fan(this):"Raven LED · "+DeviceState.led(this)).setItems(list.toArray(new String[0]),(d,n)->{try{selectProfile(fan,list.get(n));saveDraft();draw();if(fan)applyFan();else turnOnLEDs();}catch(Exception e){message(e.getMessage());}}).setNegativeButton("Cancel",null).show();}
 void syncFan(){String selected=prefs.getString("tileFanSelection","");if(!selected.isEmpty()){prefs.edit().remove("tileFanSelection").apply();try{loadFan(new JSONObject(prefs.getString("fan:"+selected,"{}")));fanChoice=selected;saveDraft();if(tab.equals("Fan")&&!busy&&!editingLight)draw();}catch(Exception ignored){}}String mode=DeviceState.get(this,"fan_mode");if(FanService.running){lastFan="";return;}if(mode.equals(lastFan))return;lastFan=mode;if(selectedStock<0)return;String name=DeviceState.stockName(mode);if(name.equals("Quiet")||name.equals("Smart")||name.equals("Sport")){fanChoice=name+" · stock";selectedStock=Integer.parseInt(mode);kind="curve";saveDraft();if(tab.equals("Fan")&&!busy&&!editingLight)draw();}}
 void syncLEDs(){if(prefs==null||busy||editingLight||LedProfileService.isApplying())return;String chosen=prefs.getString("tileLEDSelection","");if(!chosen.isEmpty()){prefs.edit().remove("tileLEDSelection").apply();try{loadLED(new JSONObject(prefs.getString("tileLEDConfig",prefs.getString("led:"+chosen,"{}"))));prefs.edit().remove("tileLEDConfig").apply();ledChoice=chosen;if(savedNames(false).contains(chosen))ledEditingName=chosen;lastLED=DeviceState.ledSignature(this);saveDraft();if(tab.equals("LEDs"))draw();}catch(Exception ignored){}return;}String signature=DeviceState.ledSignature(this);if(signature.equals(lastLED))return;if(SegmentSession.owned(this)){lastLED=signature;prefs.edit().putString("ledObserved",signature).apply();return;}lastLED=signature;prefs.edit().putString("ledObserved",signature).putString("activeLED","System LEDs").apply();ledChoice="Current LEDs";ledEditingName="";try{if(Build.MODEL.equals("Odin2")){String raw=DeviceState.get(this,"led_light_picker_color");if(!raw.equals("null")){String color=String.format(Locale.ROOT,"%06X",Long.parseLong(raw)&0xffffff);left=right=sideLeft=sideRight=color;}String level=DeviceState.get(this,"led_light_brightness_percent");if(!level.equals("null"))Arrays.fill(lightBrightness,Math.max(0,Math.min(100,Math.round(Float.parseFloat(level)*100))));lightMask=readLightFlag("left_joystick_light_enabled")+readLightFlag("right_joystick_light_enabled")+readLightFlag("left_handle_light_enabled")+readLightFlag("right_handle_light_enabled");}else{String rawColors=DeviceState.get(this,"joystick_led_light_picker_color");String[] colors=(rawColors.equals("null")?"#2BE0D8,#2BE0D8":rawColors).split(",");if(colors.length==2){left=colors[0].replace("#","");right=colors[1].replace("#","");}String rings=DeviceState.get(this,"joystick_light_enabled");if(rings.matches("[01],[01]"))lightMask=rings.replace(",","")+"00";}segmentMode=false;saveDraft();lightingStatus="System LED settings updated";DeviceState.refreshTiles(this);if(tab.equals("LEDs"))draw();}catch(Exception ignored){}}
 void device(){
  LinearLayout c=card("Device checks","");
  c.addView(text(Build.MANUFACTURER+" · "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\n"+Build.DISPLAY,14,MUTED));
  describedButton(c,"Run device checks","Read stock controls, fan interfaces and temperature sensors without changing them.",this::checkHardware);describedButton(c,"Read fan status","Read the current fan controller status.",()->task(()->Root.run(this,"status")));
  TextView result=text(report,14,TEXT);result.setTextIsSelectable(true);c.addView(result);

 }
 void checkHardware(){task(this::readHardware);}
 String readHardware()throws Exception{
  if(Build.MODEL.equals("Odin3")){boolean compatible=false;try{compatible=Root.run(this,"light-segments-probe").startsWith("OK");}catch(Exception ignored){}prefs.edit().putBoolean("segmentsSupported",compatible).apply();}
  checked=false;String probe=Root.run(this,"probe");
  String oem=Root.run(this,"oem-sensor").substring(3).trim();if(!FanService.validTemperatureSource(oem))throw new Exception("OEM sensor unavailable");zone=oem;prefs.edit().putString("oemZone",zone).apply();
  String sensorText=Root.read("for z in /sys/class/thermal/thermal_zone*; do echo ${z##*zone}:$(cat $z/type):$(cat $z/temp 2>/dev/null); done");
  ArrayList<String> ids=new ArrayList<>(),names=new ArrayList<>();
  for(String line:sensorText.split("\n")){String[] p=line.trim().split(":",3);if(p.length!=3||!p[0].matches("[0-9]{1,3}"))continue;
   try{double n=Double.parseDouble(p[2]);if(n>=1000)n/=1000;if(n>0&&n<100){ids.add(p[0]);names.add(sensorLabel(p[1])+" · "+String.format(Locale.US,"%.1f°C",n)+" · zone "+p[0]);}}catch(Exception ignored){}
  }
  synchronized(this){sensors=ids;sensorNames=names;checked=!ids.isEmpty();report=probe+"\n\n"+ids.size()+" readable temperature sensors. Fan temperature source: "+("cpu-average".equals(zone)?"CPU thermal sensor average":"thermal_zone"+zone)+". Checks do not change your fan or lights.";}
  return report;
 }
 String sensorLabel(String name){String lower=name.toLowerCase(Locale.ROOT);if(lower.contains("pwr"))return "Device temperature ("+name+")";if(lower.contains("cpu")||lower.contains("tsens"))return "Processor sensor ("+name+")";if(lower.contains("battery"))return "Battery sensor";return name;}
 String restoreLighting()throws Exception{String result=Root.run(this,"restore-light");lightingStatus="Original LEDs restored";DeviceState.ownLED(this,"Factory LEDs");lastLED=DeviceState.ledSignature(this);return result;}
 interface Work{String run()throws Exception;}
 void task(Work action){if(busy)return;busy=true;AlertDialog progress=dialogBuilder().setMessage("Working…").setCancelable(false).create();progress.show();io.execute(()->{String s;try{s=action.run();}catch(Exception e){s="Could not complete: "+e.getMessage();}final String result=DeviceState.backupDate(s);runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;progress.dismiss();message(result);if(lightingStatusView!=null)lightingStatusView.setText(lightingStatus);if(tab.equals("Device")){if(!checked)report=result;draw();}});});}
 void message(String s){dialogBuilder().setMessage(DeviceState.backupDate(s)).setPositiveButton("OK",null).show();}
 android.widget.ArrayAdapter<String> adapter(String[] items){android.widget.ArrayAdapter<String> a=new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,items);return a;}
 void validate(){if(!extendedFanRange()&&CurvePoints.needsExtended(points,manual))throw new IllegalArgumentException("Enable Extended fan speed range in Settings → Advanced to apply this profile.");CurvePoints.parse(points,extendedFanRange());FanCurve.manual(manual,extendedFanRange());}
 JSONObject json()throws JSONException{return withSegments(new JSONObject().put("sensor",fanSensor).put("rampMode",fanRamp).put("rampRate",fanRampRate).put("points",points).put("stockMode",selectedStock).put("fanChoice",fanChoice).put("ledChoice",ledChoice).put("ledEditingName",ledEditingName).put("off",off).put("on",on).put("full",full).put("low",low).put("high",high).put("manual",manual).put("brightness",lightBrightness[0]).put("lightBrightness",new JSONArray().put(lightBrightness[0]).put(lightBrightness[1]).put(lightBrightness[2]).put(lightBrightness[3])).put("left",left).put("right",right).put("kind",kind).put("zone",zone).put("sideLights",sideLights).put("lightMask",lightMask).put("lightingZones",1).put("sideLeft",sideLeft).put("sideRight",sideRight));}
 void load(JSONObject j){try{fanSensor=FanOptions.sensor(j);fanRamp=FanOptions.ramp(j);fanRampRate=FanOptions.rate(j);}catch(Exception invalid){fanSensor="cpu-average";fanRamp="off";fanRampRate=5;}points=j.optString("points",legacyPoints(j));try{CurvePoints.parse(points,true);}catch(Exception ignored){points=CurvePoints.defaults();}selectedStock=j.optInt("stockMode",-1);fanChoice=j.optString("fanChoice","Custom curve");ledChoice=j.optString("ledChoice","Current LEDs");ledEditingName=j.optString("ledEditingName","");off=j.optInt("off",45);on=j.optInt("on",50);full=j.optInt("full",75);low=j.optInt("low",50);high=j.optInt("high",70);manual=j.optInt("manual",55);try{FanCurve.manual(manual,true);}catch(Exception e){manual=55;}brightness=j.optInt("brightness",50);left=j.optString("left","FF8000");right=j.optString("right","FF8000");kind=j.optString("kind","curve");zone=j.optString("zone","");lightMask=ProfileActions.lightMask(j);sideLights=j.optString("sideLights","keep");if(!sideLights.equals("on")&&!sideLights.equals("off"))sideLights="keep";if(j.optInt("lightingZones",0)==0&&Build.MODEL.equals("Odin2"))right=left;sideLeft=j.optString("sideLeft",left);sideRight=j.optString("sideRight",right);JSONArray levels=j.optJSONArray("lightBrightness");for(int n=0;n<4;n++)lightBrightness[n]=Math.max(0,Math.min(100,levels==null?brightness:levels.optInt(n,brightness)));loadSegments(j);normalizeLEDChoice();}
 void saveDraft(){try{prefs.edit().putString("draft",json().toString()).apply();}catch(Exception ignored){}}
 final class LEDTarget extends View {
  final Paint paint=new Paint(3);final int target;final String label;
  LEDTarget(int target,String label){super(MainActivity.this);this.target=target;this.label=label;setContentDescription("Select "+label);setFocusable(true);setClickable(true);setOnClickListener(v->{if(!busy){selectedLight=target;editLight(target);}});}
  @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float x=getWidth()/2f,y=dp(29),radius=dp(18);paint.setStyle(Paint.Style.FILL);paint.setColor(0xff101719);if(target<2)c.drawCircle(x,y,radius+dp(6),paint);try{paint.setColor(Color.parseColor("#"+lightColor(target)));}catch(Exception e){paint.setColor(accent);}paint.setAlpha(lightBrightness[target]*255/100);
   if(target<2){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(7));if(segmentMode){for(int pos=0;pos<4;pos++){JSONObject part=segmentData.optJSONObject(target*4+pos);paint.setColor(part.optBoolean("enabled",true)?Color.parseColor("#"+part.optString("color","FF8000")):0xff101719);paint.setAlpha(part.optBoolean("enabled",true)?part.optInt("brightness",50)*255/100:255);c.drawArc(new RectF(x-radius,y-radius,x+radius,y+radius),180+pos*90+3,84,false,paint);}}else c.drawCircle(x,y,radius,paint);}else c.drawRoundRect(x-dp(5),y-radius-dp(6),x+dp(5),y+radius+dp(6),dp(5),dp(5),paint);
   paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);paint.setColor(TEXT);paint.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);paint.setTextAlign(Paint.Align.CENTER);float top=y+radius+dp(15);c.drawText(label,x,top-paint.getFontMetrics().top,paint);
  }
 }
}


