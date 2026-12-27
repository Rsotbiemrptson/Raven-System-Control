package dev.odin.controls;
import android.app.PendingIntent;import android.content.Intent;import android.database.ContentObserver;import android.os.*;import android.service.quicksettings.*;

public class FanTile extends TileService {
 protected boolean leds(){return false;}
 private android.app.AlertDialog popup;private ProfileGrid profileGrid;private RingControls ringControls;private android.widget.Switch analogToggle,sideToggle;private boolean refreshing,listening;private long waitUntil,pendingUntil;private Boolean pendingAnalog,pendingSide;
 private final Runnable popupTick=new Runnable(){public void run(){refreshPopup();if(popup!=null&&popup.isShowing())handler.postDelayed(this,250);}};
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ContentObserver observer=new ContentObserver(handler){@Override public void onChange(boolean self){update();}};
 private final Runnable tick=new Runnable(){public void run(){update();handler.postDelayed(this,3000);}};
 void update(){Tile tile=getQsTile();if(tile==null)return;String status=leds()?DeviceState.ledTileStatus(this):DeviceState.fan(this);tile.setIcon(android.graphics.drawable.Icon.createWithResource(this,getResources().getIdentifier(leds()?"ic_tile_led":"ic_tile_fan","drawable",getPackageName())));tile.setLabel(leds()?"Raven LED":"Raven Fan");tile.setSubtitle(status);tile.setState(("Off".equals(status))?Tile.STATE_INACTIVE:Tile.STATE_ACTIVE);tile.setContentDescription((leds()?"Raven LED: ":"Raven Fan: ")+status);tile.updateTile();if(leds()&&listening)TileStartup.published(this,LedTile.class);}
 @Override public void onTileAdded(){super.onTileAdded();update();}
 @Override public void onStartListening(){if(!listening){listening=true;getContentResolver().registerContentObserver(android.provider.Settings.System.CONTENT_URI,true,observer);}handler.removeCallbacks(tick);update();handler.postDelayed(tick,3000);}
 @Override public void onStopListening(){if(listening){listening=false;getContentResolver().unregisterContentObserver(observer);}handler.removeCallbacks(tick);}
 @Override public void onDestroy(){handler.removeCallbacks(popupTick);if(popup!=null)popup.dismiss();handler.removeCallbacks(tick);getContentResolver().unregisterContentObserver(observer);super.onDestroy();}
 private android.widget.Switch groupToggle(android.content.Context c,String label,boolean analog){android.widget.Switch toggle=new android.widget.Switch(c);toggle.setText(label);toggle.setContentDescription(label);toggle.setTextSize(16);int accent=getSharedPreferences("profile",0).getInt("accentColor",0xffff8000);boolean light=AppearanceMode.isLight(this);toggle.setTextColor(RavenVisual.text(light));RavenVisual.toggle(toggle,light,accent);toggle.setMinimumHeight((int)(48*getResources().getDisplayMetrics().density));toggle.setChecked(ProfileActions.groupOn(this,analog));toggle.setOnCheckedChangeListener((b,on)->{if(refreshing)return;try{if(analog)pendingAnalog=on;else pendingSide=on;pendingUntil=SystemClock.uptimeMillis()+8000;waitUntil=0;ProfileActions.groups(this,analog,on);}catch(Exception e){android.widget.Toast.makeText(this,e.getMessage(),1).show();}refreshPopup();});return toggle;}
 private void refreshPopup(){if(popup==null||!popup.isShowing())return;boolean applying=LedProfileService.isApplying();long now=SystemClock.uptimeMillis();if(!applying){if(pendingAnalog!=null&&(ProfileActions.groupOn(this,true)==pendingAnalog||now>=pendingUntil))pendingAnalog=null;if(pendingSide!=null&&(ProfileActions.groupOn(this,false)==pendingSide||now>=pendingUntil))pendingSide=null;}boolean busy=leds()&&(applying||now<waitUntil||pendingAnalog!=null||pendingSide!=null);if(profileGrid!=null)profileGrid.setEnabled(!busy);if(ringControls!=null)ringControls.refresh(busy);for(int which:new int[]{-1,-3})if(popup.getButton(which)!=null)popup.getButton(which).setEnabled(!busy);if(analogToggle!=null){boolean profileBusy=LedProfileService.isProfileApplying()||now<waitUntil;analogToggle.setEnabled(!profileBusy&&pendingAnalog==null);sideToggle.setEnabled(!profileBusy&&pendingSide==null);if(!busy){refreshing=true;boolean a=ProfileActions.groupOn(this,true),s=ProfileActions.groupOn(this,false);if(analogToggle.isChecked()!=a)analogToggle.setChecked(a);if(sideToggle.isChecked()!=s)sideToggle.setChecked(s);refreshing=false;}}if(!busy&&profileGrid!=null){java.util.ArrayList<String> names=ProfileActions.names(this,!leds());String current=leds()?DeviceState.led(this):DeviceState.fan(this);if(!leds()&&(current.equals("Quiet")||current.equals("Smart")||current.equals("Sport")))current+=" · stock";profileGrid.setProfiles(names,current);}}

 @Override public void onClick(){
  if(isLocked())unlockAndRun(this::openChooser);
  else openChooser();
 }
 private void openChooser(){
  if(leds())SegmentSession.ensureService(this);
  if(ShadeProfileBridge.open(this,leds()?"led":"fan")){update();return;}
  if(TilePopupService.supported(Build.MODEL,Build.VERSION.SDK_INT)){
   TilePopupService.open(this,!leds(),this::standardPopup);
  }else standardPopup();
  update();
 }
 private void standardPopup(){
  boolean light=AppearanceMode.isLight(this);
  android.content.Context themed=new android.view.ContextThemeWrapper(this,getResources().getIdentifier(light?"AppThemeLight":"AppTheme","style",getPackageName()));
  int accent=getSharedPreferences("profile",0).getInt("accentColor",0xffff8000);
  ProfilePopupLayout content=new ProfilePopupLayout(themed);
  android.widget.TextView title=new android.widget.TextView(themed);title.setText(leds()?"Raven LED":"Raven Fan");title.setTextSize(20);title.setTextColor(RavenVisual.text(light));
  content.addView(title,new android.widget.LinearLayout.LayoutParams(-1,dp(48)));
  profileGrid=new ProfileGrid(themed,light,accent,name->{
   try{ProfileActions.apply(this,!leds(),name);waitUntil=SystemClock.uptimeMillis()+700;profileGrid.setSelection(name);refreshPopup();}
   catch(Exception e){android.widget.Toast.makeText(this,e.getMessage(),android.widget.Toast.LENGTH_LONG).show();}
  });
  java.util.ArrayList<String> names=ProfileActions.names(this,!leds());
  String current=leds()?DeviceState.led(this):DeviceState.fan(this);if(!leds()&&(current.equals("Quiet")||current.equals("Smart")||current.equals("Sport")))current+=" · stock";
  profileGrid.setProfiles(names,current);content.addView(profileGrid,new android.widget.LinearLayout.LayoutParams(-1,0,1));
  analogToggle=null;sideToggle=null;ringControls=null;
  if(leds()&&Build.MODEL.equals("Odin2")){
   android.widget.LinearLayout controls=new android.widget.LinearLayout(themed);controls.setOrientation(1);
   analogToggle=groupToggle(themed,"Analog lights",true);sideToggle=groupToggle(themed,"Side lights",false);controls.addView(analogToggle);controls.addView(sideToggle);content.addView(controls);
  }else if(leds()&&Build.MODEL.equals("Odin3")){
   ringControls=new RingControls(themed,accent,light);content.addView(ringControls.row);
  }
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(themed).create();dialog.setView(content,0,0,0,0);
  dialog.setOnShowListener(d->{dialog.getWindow().setBackgroundDrawable(RavenVisual.popup(this,light,accent));int width=Math.min(dp(520),getResources().getDisplayMetrics().widthPixels-dp(32));dialog.getWindow().setLayout(width,android.view.ViewGroup.LayoutParams.WRAP_CONTENT);});
  dialog.setCanceledOnTouchOutside(true);dialog.setOnDismissListener(d->{handler.removeCallbacks(popupTick);if(popup==dialog){popup=null;profileGrid=null;}});popup=dialog;showDialog(dialog);handler.post(popupTick);
 }
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private final class RingControls {
  final android.widget.LinearLayout row;
  final android.widget.Switch power,left,right;
  final int accent,ink;
  boolean syncing;
  RingControls(android.content.Context context,int accent,boolean light){
   this.accent=accent;
   ink=AppearanceColors.readable(accent,RavenVisual.surface(light));
   row=new android.widget.LinearLayout(context);
   row.setGravity(android.view.Gravity.CENTER_VERTICAL);
   row.setPadding(dp(16),dp(4),dp(16),dp(4));
   power=ringSwitch(context,"Power","both",light);
   left=ringSwitch(context,"Left","left",light);
   right=ringSwitch(context,"Right","right",light);
   add(power);add(left);add(right);
   refresh(false);
  }
  int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
  void add(android.view.View control){
   android.widget.LinearLayout.LayoutParams size=new android.widget.LinearLayout.LayoutParams(control==power?-2:0,dp(48),control==power?0:1);
   if(control==power)size.setMarginEnd(dp(12));
   if(row.getChildCount()>0)size.setMarginStart(dp(8));
   row.addView(control,size);
  }
  android.widget.Switch ringSwitch(android.content.Context context,String label,String ring,boolean light){
   android.widget.Switch toggle=new android.widget.Switch(context);
   toggle.setText(label);
   toggle.setTextColor(RavenVisual.text(light));
   toggle.setTextSize(14);
   toggle.setSwitchPadding(dp(4));
   RavenVisual.toggle(toggle,light,accent);
   toggle.setOnCheckedChangeListener((v,on)->{if(!syncing)request(ring,on);});
   return toggle;
  }
  void request(String ring,boolean enabled){
   try{
    ProfileActions.ringPower(FanTile.this,ring,enabled);
    waitUntil=SystemClock.uptimeMillis()+350;
   }catch(Exception e){android.widget.Toast.makeText(FanTile.this,e.getMessage(),android.widget.Toast.LENGTH_LONG).show();}
   refreshPopup();
  }
  void refresh(boolean busy){
   String mask=DeviceState.get(FanTile.this,"joystick_light_enabled");
   boolean leftOn=mask.startsWith("1,"),rightOn=mask.endsWith(",1");
   syncing=true;
   if(!busy){
    left.setChecked(leftOn);
    right.setChecked(rightOn);
    power.setChecked(leftOn||rightOn);
   }
   syncing=false;
   power.setEnabled(!busy);
   left.setEnabled(!busy);
   right.setEnabled(!busy);
  }
 }

}

