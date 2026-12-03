package dev.odin.controls;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.UUID;
import java.util.concurrent.*;

/** User-started session. The root-side lease returns to OEM automatic control on loss. */
public final class FanService extends Service {
 static final java.util.concurrent.atomic.AtomicLong appliedRevision=new java.util.concurrent.atomic.AtomicLong();
 public static volatile String status="No fan session running";
 public static volatile boolean running=false;
 static volatile String lastExitReason="";
 static volatile FanService instance;static boolean closingNow(){return instance!=null&&instance.closing;}
 private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
 private volatile boolean closing=false;
 private String token;
 private String failure="";
 private volatile ScheduledFuture<?> ticker;
 private boolean sessionExtended;
 public static volatile boolean paused=false;
 private volatile boolean sleeping;
 private volatile Intent desired;
 private BroadcastReceiver screenReceiver;
 static boolean interactive(Context c){PowerManager pm=c.getSystemService(PowerManager.class);return pm!=null&&pm.isInteractive();}
 private void cancelHeartbeat(){if(ticker!=null){ticker.cancel(false);ticker=null;}}
 private void pauseForSleep(){
  if(closing)return;cancelHeartbeat();
  try{Root.run(this,"fan-screen off");token=null;paused=true;running=desired!=null;getSharedPreferences("state",0).edit().remove("session").apply();status="Paused for screen off · OEM Smart cooling";appliedRevision.incrementAndGet();DeviceState.refreshTiles(this);getSystemService(NotificationManager.class).notify(1,notice());}
  catch(Exception e){failure="Could not confirm Smart cooling for sleep: "+e.getMessage();finishSession("stock-fan 4");}
 }
 private void resumeAfterWake(){
  if(closing||desired==null||!paused)return;
  if(!interactive(this)){sleeping=true;pauseForSleep();return;}
  // Yield if another controller changed the OEM mode while our session slept.
  if(!DeviceState.get(this,"fan_mode").equals("4")||!DeviceState.get(this,"smart_fan_mode_switch").equals("1")){desired=null;finishSession();return;}
  Intent expected=desired;Intent next=new Intent(expected).putExtra("gameOverride",true);
  new Handler(Looper.getMainLooper()).post(()->{if(!closing&&interactive(this)&&desired==expected)onStartCommand(next,0,0);});
 }
 static boolean validTemperatureSource(String source){
  return source.matches("[0-9]{1,3}")||("Odin3".equals(Build.MODEL)&&java.util.Arrays.asList(FanOptions.SENSORS).contains(source));
 }
 @Override public void onCreate(){
  super.onCreate();instance=this;
  NotificationManager nm=getSystemService(NotificationManager.class);
  ControlNotifications.ensure(this);
  sleeping=!interactive(this);
  screenReceiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
   if(closing||worker.isShutdown())return;
   if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){sleeping=true;cancelHeartbeat();worker.execute(()->pauseForSleep());}
   else if(Intent.ACTION_SCREEN_ON.equals(i.getAction())){sleeping=false;worker.execute(()->resumeAfterWake());}
  }};
  IntentFilter filter=new IntentFilter();filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenReceiver,filter);
 }
 private Notification notice(){
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,FanService.class).setAction("stock").putExtra("mode",4),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return ControlNotifications.status(this,ControlNotifications.FAN,"Raven System Control · fan session",status).setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Use Smart",stop).build()).build();
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){
  startForeground(1,notice());
  if(intent!=null&&!intent.getBooleanExtra("gameOverride",false))GameProfileSession.globalChoice(this,"fan");
  if(intent==null||"stop".equals(intent.getAction())){finishSession();return START_NOT_STICKY;}
  if("stock".equals(intent.getAction())){finishSession("stock-fan "+(interactive(this)?intent.getIntExtra("mode",4):4));return START_NOT_STICKY;}
  if(closing)return START_NOT_STICKY;
  if(!getSharedPreferences("profile",0).getBoolean("fanControlEnabled",false)){status="Enable fan control in Guided Setup first";stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
  int manual=intent.getIntExtra("manual",55);
  String kind="manual".equals(intent.getStringExtra("kind"))?"manual":"curve",points=intent.getStringExtra("points");
  final String name=intent.getStringExtra("profileName")==null?"Custom fan":intent.getStringExtra("profileName");
  try{FanOptions.sensor(new org.json.JSONObject().put("sensor",intent.getStringExtra("sensor")==null?"cpu-average":intent.getStringExtra("sensor")));boolean extended=getSharedPreferences("profile",0).getBoolean("extendedFanRange",false);CurvePoints.parse(points,extended);FanCurve.manual(manual,extended);}
  catch(Exception e){status=e.getMessage();if(!running)stopSelf();return START_NOT_STICKY;}

  desired=new Intent(intent);
  final boolean fromTile=intent.getBooleanExtra("fromTile",false);
  worker.execute(()->{
   try{
    if(closing)return;
    lastExitReason="";
    Root.run(this,"probe");
    org.json.JSONObject options=new org.json.JSONObject().put("sensor",intent.getStringExtra("sensor")==null?"cpu-average":intent.getStringExtra("sensor")).put("rampMode",intent.getStringExtra("rampMode")==null?"off":intent.getStringExtra("rampMode")).put("rampRate",intent.getIntExtra("rampRate",5));
    String sensor=FanOptions.sensor(options),ramp=FanOptions.ramp(options);int rate=FanOptions.rate(options);
    boolean extended=getSharedPreferences("profile",0).getBoolean("extendedFanRange",false);CurvePoints.parse(points,extended);FanCurve.manual(manual,extended);
    getSharedPreferences("profile",0).edit().putString("activeFan",name).putString("lastFanProfile",name).apply();running=true;
    if(sleeping||!interactive(this)){sleeping=true;pauseForSleep();return;}
    Root.run(this,"fan-screen on");
    String source=Build.MODEL.equals("Odin3")?sensor:Root.run(this,"oem-sensor").substring(3).trim();
    if(!Build.MODEL.equals("Odin3")&&!sensor.equals("cpu-average"))throw new IllegalArgumentException("This sensor currently requires Odin 3");
    if(!validTemperatureSource(source))throw new IllegalArgumentException("Temperature sensor unavailable");
    Root.run(this,"fan-temperature "+source);
    // Recheck consent on the worker too: a queued tile action must not retain
    // a revoked extended-range preference.
    extended=getSharedPreferences("profile",0).getBoolean("extendedFanRange",false);CurvePoints.parse(points,extended);FanCurve.manual(manual,extended);
    final String configuration=kind+" "+source+" 45 50 75 50 70 "+manual+" "+points+" "+(extended?"extended":"standard")+" "+ramp+" "+rate+"\n";
    try(java.io.OutputStream out=new java.io.FileOutputStream(new java.io.File(getExternalFilesDir(null),"curve.cfg"))){out.write(configuration.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    if(sleeping||!interactive(this)){sleeping=true;pauseForSleep();return;}
    boolean update=token!=null&&running;if(!update)token=UUID.randomUUID().toString().replace("-","");
    ControlNotifications.clear(this,ControlNotifications.FAN_ALERT);
    paused=false;status=Root.run(this,(update?"update2 ":"start2 ")+token).substring(3);running=true;sessionExtended=extended;
    if(sessionExtended&&!getSharedPreferences("profile",0).getBoolean("extendedFanRange",false)){finishSession("stock-fan 4");return;}
    getSharedPreferences("profile",0).edit().putString("activeFan",name).putString("lastFanProfile",name).apply();if(fromTile)getSharedPreferences("profile",0).edit().putString("tileFanSelection",name).apply();DeviceState.refreshTiles(this);
    getSharedPreferences("state",0).edit().putString("session",token).apply();appliedRevision.incrementAndGet();
    if(ticker==null)ticker=worker.scheduleWithFixedDelay(this::heartbeat,1,3,TimeUnit.SECONDS);
   }catch(Exception e){failure="Could not apply: "+e.getMessage();status=failure;finishSession();}
  });
  return START_NOT_STICKY;
 }
 private void heartbeat(){

     if(closing||paused||sleeping)return;
     if(!interactive(this)){sleeping=true;pauseForSleep();return;}
     if(sessionExtended&&!getSharedPreferences("profile",0).getBoolean("extendedFanRange",false)){finishSession("stock-fan 4");return;}
     try{String sample=Root.run(this,"lease "+token);if(sample.length()>3)status=sample.substring(3);getSystemService(NotificationManager.class).notify(1,notice());}
     catch(Exception e){failure="System cooling resumed or session ended: "+e.getMessage();status=failure;finishSession();}
    
 }
 private void finishSession(){finishSession("stop");}
 private synchronized void finishSession(String request){
  if(closing)return;closing=true;running=false;paused=false;desired=null;
  cancelHeartbeat();
  worker.execute(()->{
   boolean confirmed=false;String reason="";
   try{Root.run(this,request);confirmed=true;appliedRevision.incrementAndGet();if(request.equals("stock-fan 1")||request.equals("stock-fan 4")||request.equals("stock-fan 5")){String mode=request.substring(request.length()-1);getSharedPreferences("profile",0).edit().putString("lastFanProfile",DeviceState.stockName(mode)+" · stock").apply();}}
   catch(Exception e){android.util.Log.e("RavenFan","Fan recovery was not confirmed",e);}
   try{reason=Root.read("cat /data/local/odin-controls/last-result").trim();}catch(Exception ignored){}
   lastExitReason=token==null?"":reason;
   boolean recoveryFailed=FanRecoveryOutcome.needsAlert(confirmed,reason);
   if(recoveryFailed)status=FanRecoveryOutcome.failureStatus();
   else status=failure.startsWith("Could not apply:")?failure:FanRecoveryOutcome.successStatus(request,reason);
   if(!failure.isEmpty())android.util.Log.i("RavenFan","Session ended: "+failure+"; recovery="+reason+"; confirmed="+confirmed);
   getSharedPreferences("state",0).edit().remove("session").apply();
   getSharedPreferences("profile",0).edit().remove("activeFan").apply();DeviceState.refreshTiles(this);
   if(recoveryFailed)ControlNotifications.recovery(this,ControlNotifications.FAN_ALERT,"Raven · Fan recovery",status);
   else ControlNotifications.clear(this,ControlNotifications.FAN_ALERT);
   stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();worker.shutdown();
  });
 }
 @Override public void onDestroy(){if(screenReceiver!=null){unregisterReceiver(screenReceiver);screenReceiver=null;}if(instance==this)instance=null;if(!closing)finishSession();super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
