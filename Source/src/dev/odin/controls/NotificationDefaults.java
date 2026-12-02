package dev.odin.controls;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/** One-time own-package channel defaults through the existing OEM privileged service. */
public final class NotificationDefaults {
 private static final String PACKAGE="dev.odin.controls";
 private static final AtomicBoolean pending=new AtomicBoolean();
 static void schedule(Context original){
  Context c=original.getApplicationContext();
  if(c.getSharedPreferences("notification-defaults",0).getInt("version",0)>=1||!pending.compareAndSet(false,true))return;
  new Thread(()->{
   try{
    File dir=c.getExternalFilesDir(null);if(dir==null)throw new Exception("App storage unavailable");
    File script=new File(dir,"notification-defaults.sh");
    String text="#!/system/bin/sh\nexport CLASSPATH="+Root.q(c.getPackageCodePath())+"\nexec app_process /system/bin dev.odin.controls.NotificationDefaults\n";
    try(FileOutputStream out=new FileOutputStream(script)){out.write(text.getBytes(StandardCharsets.UTF_8));}
    String result=Root.call("sh "+Root.q(script.getPath()));
    if(!result.startsWith("OK "))throw new Exception(result);
    c.getSharedPreferences("notification-defaults",0).edit().putInt("version",1).commit();
    android.util.Log.i("RavenNotifications",result);
   }catch(Exception e){android.util.Log.w("RavenNotifications","Keep existing notification settings; defaults can be retried",e);}
   finally{pending.set(false);}
  },"NotificationDefaults").start();
 }
 private static Method method(Class<?> type,String name,Class<?>... args)throws Exception{
  Method m=type.getDeclaredMethod(name,args);m.setAccessible(true);return m;
 }
 private static NotificationChannel channel(Object service,Class<?> api,String id,int uid)throws Exception{
  try{return (NotificationChannel)method(api,"getNotificationChannelForPackage",String.class,int.class,String.class,String.class,boolean.class).invoke(service,PACKAGE,uid,id,null,false);}
  catch(NoSuchMethodException older){return (NotificationChannel)method(api,"getNotificationChannelForPackage",String.class,int.class,String.class,boolean.class).invoke(service,PACKAGE,uid,id,false);}
 }
 /** Root entry point accepts no package/UID overrides and never changes recovery or app permission. */
 public static void main(String[] args){
  try{
   if(android.os.Process.myUid()!=0||args.length!=0)throw new SecurityException("OEM privileged execution required");
   if(Looper.myLooper()==null)Looper.prepareMainLooper();
   Class<?> activity=Class.forName("android.app.ActivityThread");
   Object thread=method(activity,"systemMain").invoke(null);
   Context system=(Context)method(activity,"getSystemContext").invoke(thread);
   int uid=system.getPackageManager().getApplicationInfo(PACKAGE,0).uid;
   if(uid<10000||uid>=100000)throw new SecurityException("Primary-user app required");
   Object service=method(NotificationManager.class,"getService").invoke(null);
   Class<?> api=Class.forName("android.app.INotificationManager");
   java.lang.reflect.Field lockedField=NotificationChannel.class.getDeclaredField("USER_LOCKED_IMPORTANCE");lockedField.setAccessible(true);int locked=lockedField.getInt(null);
   Method getLocked=method(NotificationChannel.class,"getUserLockedFields");
   Method markShown;
   try{markShown=method(NotificationChannel.class,"setUserVisibleTaskShown",boolean.class);}
   catch(NoSuchMethodException older){markShown=method(NotificationChannel.class,"setFgServiceShown",boolean.class);}
   NotificationChannel recovery=channel(service,api,"recovery-alerts",uid);
   int recoveryImportance=recovery==null?-1:recovery.getImportance();
   int hidden=0,preserved=0;
   for(String id:RoutineNotificationPolicy.CHANNELS){
    NotificationChannel n=channel(service,api,id,uid);if(n==null)throw new Exception("Missing routine channel");
    boolean selected=(((Integer)getLocked.invoke(n))&locked)!=0;
    if(!RoutineNotificationPolicy.shouldHide(id,selected)){preserved++;continue;}
    n.setImportance(NotificationManager.IMPORTANCE_NONE);
    // Commit the chosen default as a channel preference. Keep Android's Active apps entry;
    // do not let the first foreground-service post reset the category to visible.
    markShown.invoke(n,true);
    method(NotificationChannel.class,"lockFields",int.class).invoke(n,locked);
    method(api,"updateNotificationChannelForPackage",String.class,int.class,NotificationChannel.class).invoke(service,PACKAGE,uid,n);
    if(channel(service,api,id,uid).getImportance()!=NotificationManager.IMPORTANCE_NONE)throw new Exception("Default was not retained");
    hidden++;
   }
   NotificationChannel after=channel(service,api,"recovery-alerts",uid);
   if((after==null?-1:after.getImportance())!=recoveryImportance)throw new Exception("Recovery preference changed");
   System.out.println("OK hidden="+hidden+" preserved="+preserved);
  }catch(Throwable e){System.out.println("ERROR Notification defaults unavailable: "+e.getClass().getSimpleName()+" "+e.getMessage());}
 }
}
