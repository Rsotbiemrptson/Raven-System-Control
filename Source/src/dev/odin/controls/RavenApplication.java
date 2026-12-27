package dev.odin.controls;

import android.app.Application;

public final class RavenApplication extends Application {
 @Override public void onCreate(){
  super.onCreate();
  ControlNotifications.ensure(this);
  NotificationDefaults.schedule(this);
  TileSyncJob.ensureScheduled(this);
  TileStartup.watchUnlock(this);
  TileStartup.ensure(this);
  if(android.os.Build.MODEL.equals("Odin2"))ZoneSession.ensure(this);
  if(android.os.Build.MODEL.equals("Odin3")){
   // LED startup must not depend on the independent CPU recovery probe.
   SegmentSession.ensureService(this);
   new Thread(()->{
    try{Root.run(this,"performance-bootstrap");}
    catch(Exception error){android.util.Log.e("RavenPerformance","Performance recovery check failed",error);}
   },"PerformanceRecoveryCheck").start();
  }
 }
}

