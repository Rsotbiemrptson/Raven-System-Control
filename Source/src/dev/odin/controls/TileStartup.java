package dev.odin.controls;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PersistableBundle;
import android.os.UserManager;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.util.Log;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Refresh ACTIVE_TILE presentation after startup, without reading/applying hardware. */
final class TileStartup {
 private static final int JOB_ID=148;
 private static final long[] DELAYS={0,1500,4000,8000,15000};
 private static final ExecutorService worker=Executors.newSingleThreadExecutor();
 private static boolean watching;
 private TileStartup(){}

 static void watchUnlock(Context context){
  if(!"Odin3".equals(Build.MODEL)||watching)return;
  IntentFilter filter=new IntentFilter(Intent.ACTION_USER_UNLOCKED);filter.addAction(Intent.ACTION_USER_PRESENT);
  try{context.getApplicationContext().registerReceiver(new BroadcastReceiver(){
    @Override public void onReceive(Context c,Intent i){ensure(c);}
   },filter,Context.RECEIVER_NOT_EXPORTED);watching=true;
  }catch(RuntimeException e){Log.w("RavenTiles","Unlock refresh receiver unavailable",e);}
 }
 static void ensure(Context context){ensure(context,false);}
 static void ensure(Context context,boolean bootEvent){
  Context app=context.getApplicationContext();
  worker.execute(()->{try{start(app,bootEvent);}catch(Exception e){Log.w("RavenTiles","Startup refresh deferred",e);}});
 }
 private static boolean ready(Context c){
  UserManager users=c.getSystemService(UserManager.class);
  return "Odin3".equals(Build.MODEL)&&users!=null&&users.isUserUnlocked();
 }
 private static SharedPreferences state(Context c){return c.getSharedPreferences("tile-startup-runtime",0);}
 private static String generation(Context c)throws Exception{
  int boot=Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
  long version=c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode();
  return boot+":"+version;
 }
 private static void start(Context c,boolean bootEvent)throws Exception{
  if(!ready(c))return;
  SharedPreferences p=state(c);String generation=generation(c);
  if(!generation.equals(p.getString("generation",""))||(bootEvent&&generation.startsWith("-1:"))){
   if(!p.edit().putString("generation",generation).putInt("attempts",0).putBoolean("cpuReady",false).putBoolean("ledReady",false).putBoolean("complete",false).commit())return;
  }
  int attempt=p.getInt("attempts",0);if(p.getBoolean("complete",false)||attempt>=DELAYS.length)return;
  JobScheduler scheduler=c.getSystemService(JobScheduler.class);
  JobInfo pending=scheduler==null?null:scheduler.getPendingJob(JOB_ID);
  if(pending!=null&&generation.equals(pending.getExtras().getString("generation"))&&pending.getExtras().getInt("attempt",-1)==attempt)return;
  // First request is immediate on this worker; JobScheduler carries only retries.
  refresh(c,generation,attempt);
 }
 private static void refresh(Context c,String generation,int attempt){
  if(!ready(c))return;
  SharedPreferences p=state(c);
  if(!generation.equals(p.getString("generation",""))||p.getBoolean("complete",false)||attempt!=p.getInt("attempts",0)||attempt<0||attempt>=DELAYS.length)return;
  // Commit before requests so process restarts cannot reset the bounded budget.
  if(!p.edit().putInt("attempts",attempt+1).commit())return;
  for(Class<?> service:new Class<?>[]{CpuTile.class,LedTile.class}){
   if(p.getBoolean(service==CpuTile.class?"cpuReady":"ledReady",false))continue;
   try{TileService.requestListeningState(c,new ComponentName(c,service));}
   catch(RuntimeException e){Log.w("RavenTiles","Tile refresh deferred: "+service.getSimpleName(),e);}
  }
  Log.i("RavenTiles","Startup tile refresh "+(attempt+1)+"/"+DELAYS.length);
  int next=attempt+1;if(next>=DELAYS.length)return;
  PersistableBundle extras=new PersistableBundle();extras.putString("generation",generation);extras.putInt("attempt",next);
  JobScheduler scheduler=c.getSystemService(JobScheduler.class);
  if(scheduler!=null){
   JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(c,TileStartupJob.class))
    .setMinimumLatency(DELAYS[next]).setExtras(extras).build();
   if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)Log.w("RavenTiles","Startup tile retry could not be scheduled");
  }
 }
 static void published(Context context,Class<?> service){
  if(service!=CpuTile.class&&service!=LedTile.class)return;
  Context app=context.getApplicationContext();
  worker.execute(()->{try{
   if(!ready(app))return;SharedPreferences p=state(app);String key=service==CpuTile.class?"cpuReady":"ledReady";
   if(p.getBoolean(key,false)||!generation(app).equals(p.getString("generation","")))return;
   boolean complete=service==CpuTile.class?p.getBoolean("ledReady",false):p.getBoolean("cpuReady",false);
   if(!p.edit().putBoolean(key,true).putBoolean("complete",complete).commit())return;
   Log.i("RavenTiles",service.getSimpleName()+" published while listening; startup complete="+complete);
   if(complete){JobScheduler scheduler=app.getSystemService(JobScheduler.class);if(scheduler!=null)scheduler.cancel(JOB_ID);}
  }catch(Exception e){Log.w("RavenTiles","Tile readiness acknowledgement deferred",e);}});
 }
 static void job(Context context,JobParameters params,Runnable finished){
  Context app=context.getApplicationContext();PersistableBundle extras=params.getExtras();
  worker.execute(()->{try{refresh(app,extras.getString("generation",""),extras.getInt("attempt",-1));}
   catch(Exception e){Log.w("RavenTiles","Startup tile retry deferred",e);}finally{finished.run();}});
 }
}
