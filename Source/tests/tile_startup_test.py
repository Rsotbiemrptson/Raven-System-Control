from pathlib import Path
import subprocess,json,xml.etree.ElementTree as ET
P=Path(__file__).resolve().parents[2];W=P/'Outputs/Release staging'/ET.parse(P/'Source/AndroidManifest.xml').getroot().get('{http://schemas.android.com/apk/res/android}versionName')/'tile-startup-host';W.mkdir(parents=True,exist_ok=True)
fixtures={
'android/content/SharedPreferences.java':'''package android.content;import java.util.*;public class SharedPreferences{public Map<String,Object> data=new HashMap<>();public boolean commitOk=true;public String getString(String k,String d){return data.containsKey(k)?(String)data.get(k):d;}public int getInt(String k,int d){return data.containsKey(k)?(Integer)data.get(k):d;}public boolean getBoolean(String k,boolean d){return data.containsKey(k)?(Boolean)data.get(k):d;}public Editor edit(){return new Editor();}public class Editor{Map<String,Object> pending=new HashMap<>();public Editor putString(String k,String v){pending.put(k,v);return this;}public Editor putInt(String k,int v){pending.put(k,v);return this;}public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}public boolean commit(){if(!commitOk)return false;data.putAll(pending);return true;}}}''',
'android/content/Context.java':'''package android.content;import java.util.*;public class Context{public static final int RECEIVER_NOT_EXPORTED=4;public android.os.UserManager users=new android.os.UserManager();public android.app.job.JobScheduler jobs=new android.app.job.JobScheduler();public SharedPreferences runtime=new SharedPreferences();public android.content.pm.PackageManager packages=new android.content.pm.PackageManager();public List<String> prefs=new ArrayList<>();public BroadcastReceiver receiver;public int receivers;public Context getApplicationContext(){return this;}public Object getContentResolver(){return this;}public String getPackageName(){return "dev.odin.controls";}public android.content.pm.PackageManager getPackageManager(){return packages;}public <T>T getSystemService(Class<T> c){return c.cast(c==android.os.UserManager.class?users:jobs);}public SharedPreferences getSharedPreferences(String n,int m){if(!users.unlocked)throw new AssertionError("CE accessed while locked");prefs.add(n);if(!n.equals("tile-startup-runtime"))throw new AssertionError("Business preferences accessed");return runtime;}public Intent registerReceiver(BroadcastReceiver r,IntentFilter f,int flags){receiver=r;receivers++;return null;}}''',
'android/content/ComponentName.java':'''package android.content;public class ComponentName{public final Class<?> type;public ComponentName(Context c,Class<?> t){type=t;}}''',
'android/content/Intent.java':'''package android.content;public class Intent{public static final String ACTION_USER_UNLOCKED="unlock",ACTION_USER_PRESENT="present";}''',
'android/content/IntentFilter.java':'''package android.content;public class IntentFilter{public IntentFilter(String s){}public void addAction(String s){}}''',
'android/content/BroadcastReceiver.java':'''package android.content;public abstract class BroadcastReceiver{public abstract void onReceive(Context c,Intent i);}''',
'android/content/pm/PackageManager.java':'''package android.content.pm;public class PackageManager{public PackageInfo info=new PackageInfo();public PackageInfo getPackageInfo(String s,int flags){return info;}}''',
'android/content/pm/PackageInfo.java':'''package android.content.pm;public class PackageInfo{public long version=113;public long getLongVersionCode(){return version;}}''',
'android/os/Build.java':'''package android.os;public class Build{public static String MODEL="Odin3";}''',
'android/os/UserManager.java':'''package android.os;public class UserManager{public boolean unlocked=true;public boolean isUserUnlocked(){return unlocked;}}''',
'android/os/PersistableBundle.java':'''package android.os;import java.util.*;public class PersistableBundle{Map<String,Object> data=new HashMap<>();public void putString(String k,String v){data.put(k,v);}public void putInt(String k,int v){data.put(k,v);}public String getString(String k){return getString(k,null);}public String getString(String k,String v){return data.containsKey(k)?(String)data.get(k):v;}public int getInt(String k,int v){return data.containsKey(k)?(Integer)data.get(k):v;}}''',
'android/provider/Settings.java':'''package android.provider;public class Settings{public static class Global{public static final String BOOT_COUNT="boot";public static int boot=40;public static int getInt(Object c,String k,int d){return boot;}}}''',
'android/util/Log.java':'''package android.util;public class Log{public static int w(String a,String b){return 0;}public static int w(String a,String b,Throwable t){return 0;}public static int i(String a,String b){return 0;}}''',
'android/service/quicksettings/TileService.java':'''package android.service.quicksettings;import java.util.*;public class TileService{public static List<Class<?>> calls=new ArrayList<>();public static boolean failCpu;public static Thread caller;public static void requestListeningState(android.content.Context c,android.content.ComponentName n){calls.add(n.type);caller=Thread.currentThread();if(failCpu&&n.type.getSimpleName().equals("CpuTile"))throw new IllegalStateException("SystemUI not ready");}}''',
'android/app/job/JobInfo.java':'''package android.app.job;public class JobInfo{public int id;public android.content.ComponentName component;public long latency,deadline;public android.os.PersistableBundle extras;public android.os.PersistableBundle getExtras(){return extras;}public static class Builder{JobInfo j=new JobInfo();public Builder(int id,android.content.ComponentName c){j.id=id;j.component=c;}public Builder setMinimumLatency(long n){j.latency=n;return this;}public Builder setOverrideDeadline(long n){j.deadline=n;return this;}public Builder setExtras(android.os.PersistableBundle b){j.extras=b;return this;}public JobInfo build(){return j;}}}''',
'android/app/job/JobScheduler.java':'''package android.app.job;public class JobScheduler{public static final int RESULT_SUCCESS=1;public JobInfo pending;public boolean fail;public JobInfo getPendingJob(int id){if(id!=148)throw new AssertionError("Existing sync job changed");return pending;}public int schedule(JobInfo j){if(fail)return 0;pending=j;return 1;}public void cancel(int id){if(id!=148)throw new AssertionError();pending=null;}public JobInfo take(){JobInfo j=pending;pending=null;return j;}}''',
'android/app/job/JobParameters.java':'''package android.app.job;public class JobParameters{android.os.PersistableBundle b;public JobParameters(android.os.PersistableBundle x){b=x;}public android.os.PersistableBundle getExtras(){return b;}}''',
'dev/odin/controls/CpuTile.java':'package dev.odin.controls;class CpuTile{}',
'dev/odin/controls/LedTile.java':'package dev.odin.controls;class LedTile{}',
'dev/odin/controls/TileStartupJob.java':'package dev.odin.controls;class TileStartupJob{}',
'dev/odin/controls/TileStartupTest.java':'''package dev.odin.controls;
import android.content.*;import android.app.job.*;import android.service.quicksettings.TileService;import java.util.concurrent.*;
public class TileStartupTest{
 static int checks,finished;static void expect(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static ExecutorService executor()throws Exception{java.lang.reflect.Field f=TileStartup.class.getDeclaredField("worker");f.setAccessible(true);return (ExecutorService)f.get(null);}
 static void drain()throws Exception{executor().submit(()->{}).get(5,TimeUnit.SECONDS);}
 static void ensure(Context c)throws Exception{TileStartup.ensure(c);drain();}
 static void fire(Context c,JobInfo j)throws Exception{expect(j!=null);TileStartup.job(c,new JobParameters(j.extras),()->finished++);drain();}
 static Context fresh(){TileService.calls.clear();TileService.failCpu=false;android.os.Build.MODEL="Odin3";android.provider.Settings.Global.boot=40;return new Context();}
 static void exhaust(Context c)throws Exception{while(c.jobs.pending!=null)fire(c,c.jobs.take());}
 static void run()throws Exception{
  Context c=fresh();android.os.Build.MODEL="Odin2";ensure(c);expect(TileService.calls.isEmpty()&&c.prefs.isEmpty());
  c=fresh();c.users.unlocked=false;ensure(c);expect(TileService.calls.isEmpty()&&c.prefs.isEmpty());c.users.unlocked=true;
  Thread main=Thread.currentThread();ensure(c);expect(TileService.calls.size()==2);expect(TileService.calls.get(0)==CpuTile.class&&TileService.calls.get(1)==LedTile.class);expect(TileService.caller!=main);expect(c.runtime.getString("generation","").equals("40:113"));expect(c.runtime.getInt("attempts",0)==1);expect(c.jobs.pending.latency==1500&&c.jobs.pending.deadline==0);
  ensure(c);expect(TileService.calls.size()==2);TileStartup.watchUnlock(c);TileStartup.watchUnlock(c);expect(c.receivers==1);c.receiver.onReceive(c,new Intent());drain();expect(TileService.calls.size()==2);
  JobInfo first=c.jobs.take();fire(c,first);expect(TileService.calls.size()==4&&c.runtime.getInt("attempts",0)==2);expect(c.jobs.pending.latency==4000);fire(c,first);expect(TileService.calls.size()==4);exhaust(c);expect(TileService.calls.size()==10&&c.runtime.getInt("attempts",0)==5&&c.jobs.pending==null);ensure(c);expect(TileService.calls.size()==10);
  // Re-created Context shares persistent state: no reset on process restart.
  Context restarted=new Context();restarted.runtime=c.runtime;ensure(restarted);expect(TileService.calls.size()==10&&restarted.jobs.pending==null);
  android.provider.Settings.Global.boot=41;ensure(c);expect(TileService.calls.size()==12&&c.runtime.getInt("attempts",0)==1);fire(c,first);expect(TileService.calls.size()==12);
  c.packages.info.version++;ensure(c);expect(TileService.calls.size()==14&&c.runtime.getString("generation","").equals("41:114"));
  c=fresh();TileService.failCpu=true;ensure(c);expect(TileService.calls.size()==2&&TileService.calls.get(1)==LedTile.class&&c.jobs.pending!=null);exhaust(c);expect(TileService.calls.size()==10);ensure(c);expect(TileService.calls.size()==10);
  c=fresh();c.runtime.commitOk=false;ensure(c);expect(TileService.calls.isEmpty()&&c.runtime.data.isEmpty()&&c.jobs.pending==null);c.runtime.commitOk=true;ensure(c);expect(TileService.calls.size()==2);
  c=fresh();ensure(c);JobInfo locked=c.jobs.take();c.users.unlocked=false;fire(c,locked);expect(TileService.calls.size()==2&&c.runtime.getInt("attempts",0)==1);c.users.unlocked=true;ensure(c);expect(TileService.calls.size()==4);
  c=fresh();c.jobs.fail=true;for(int i=0;i<9;i++)ensure(c);expect(TileService.calls.size()==10&&c.runtime.getInt("attempts",0)==5);
  c=fresh();c.jobs=null;for(int i=0;i<9;i++)ensure(c);expect(TileService.calls.size()==10&&c.runtime.getInt("attempts",0)==5);
  c=fresh();ensure(c);TileStartup.published(c,CpuTile.class);drain();expect(c.runtime.getBoolean("cpuReady",false)&&!c.runtime.getBoolean("complete",false));fire(c,c.jobs.take());expect(TileService.calls.size()==3&&TileService.calls.get(2)==LedTile.class);JobInfo stale=c.jobs.pending;TileStartup.published(c,LedTile.class);drain();expect(c.runtime.getBoolean("complete",false)&&c.jobs.pending==null);ensure(c);fire(c,stale);expect(TileService.calls.size()==3);TileStartup.published(c,LedTile.class);drain();expect(TileService.calls.size()==3);
  c=fresh();android.provider.Settings.Global.boot=-1;ensure(c);exhaust(c);ensure(c);expect(TileService.calls.size()==10);TileStartup.ensure(c,true);drain();expect(TileService.calls.size()==12&&c.runtime.getInt("attempts",0)==1);
  for(String name:c.prefs)expect(name.equals("tile-startup-runtime"));
  expect(finished>10);System.out.println("PASS "+checks+" actual startup-refresh checks: async CPU/LED only, lock guard, bounded/restart-safe budget, dedupe, stale jobs, boot/update/unlock, per-tile exceptions, commit/scheduler failures; no hardware/profile methods available");
 }
 public static void main(String[] args)throws Exception{try{run();}finally{executor().shutdownNow();}}
}'''
}
for rel,text in fixtures.items():
 f=W/'src'/rel;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(text,encoding='utf-8')
classes=W/'classes';classes.mkdir(exist_ok=True);J=Path(r'C:\APK-Workbench\Toolchain\Java\bin')
subprocess.run([str(J/'javac.exe'),'-encoding','UTF-8','-d',str(classes),*[str(W/'src'/x) for x in fixtures],str(P/'Source/src/dev/odin/controls/TileStartup.java')],check=True)
r=subprocess.run([str(J/'java.exe'),'-cp',str(classes),'dev.odin.controls.TileStartupTest'],capture_output=True,text=True,encoding='utf-8',check=True,timeout=30)
(W/'result.txt').write_text(r.stdout,encoding='utf-8');print(r.stdout)
