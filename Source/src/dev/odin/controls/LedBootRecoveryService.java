package dev.odin.controls;
import android.app.*;import android.content.*;import android.os.*;

/** Finite, foreground restoration of a global LED snapshot from an ended boot. */
public final class LedBootRecoveryService extends Service {
 static volatile boolean active;
 final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
 final Handler handler=new Handler(Looper.getMainLooper());
 boolean restoring;volatile boolean destroyed;
 static boolean request(Context c){
  if(active)return true;
  try{c.startForegroundService(new Intent(c,LedBootRecoveryService.class));return true;}
  catch(ForegroundServiceStartNotAllowedException|SecurityException e){android.util.Log.i("RavenSegments","Global LED recovery deferred until an allowed entry");return false;}
 }
 final BroadcastReceiver wake=new BroadcastReceiver(){public void onReceive(Context c,Intent i){kick();}};
 @Override public void onCreate(){super.onCreate();active=true;IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);registerReceiver(wake,filter,Context.RECEIVER_NOT_EXPORTED);}
 @Override public int onStartCommand(Intent i,int flags,int id){
  startForeground(7,ControlNotifications.status(this,ControlNotifications.LED,"Raven LED","Restoring global lighting after restart").build());kick();return START_STICKY;
 }
 void kick(){
  if(restoring||destroyed||!getSystemService(UserManager.class).isUserUnlocked()||!getSystemService(PowerManager.class).isInteractive())return;
  restoring=true;
  worker.execute(()->{
   try{
    boolean applied=GameProfileSession.restoreBootLED(this);
    if(!destroyed&&!SegmentSession.requestService(this,applied))throw new IllegalStateException("Android deferred the global LED service");
    ControlNotifications.clear(this,ControlNotifications.LED_ALERT);
   }catch(Exception e){android.util.Log.e("RavenSegments","Global LED restart recovery failed; snapshot retained",e);ControlNotifications.recovery(this,ControlNotifications.LED_ALERT,"Raven · LED recovery","Global lighting could not be restored after restart. The saved recovery state is retained; open Raven to retry.");}
   finally{handler.post(()->{if(!destroyed)stopSelf();});}
  });
 }
 @Override public void onDestroy(){destroyed=true;active=false;unregisterReceiver(wake);worker.shutdownNow();handler.removeCallbacksAndMessages(null);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
