from pathlib import Path
import subprocess,json,xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[2];work=p/'Outputs/Release staging'/ET.parse(p/'Source/AndroidManifest.xml').getroot().get('{http://schemas.android.com/apk/res/android}versionName')/'boot-receiver-host';work.mkdir(parents=True,exist_ok=True)
fixtures={
'dev/odin/controls/TileStartup.java':'package dev.odin.controls;class TileStartup {static void ensure(android.content.Context c,boolean boot){}}',
'dev/odin/controls/GameProfileSession.java':'package dev.odin.controls;class GameProfileSession {static boolean pending;static boolean bootLEDRecoveryPending(android.content.Context c){return pending;}}',
'android/content/Context.java':'package android.content; public class Context { public android.os.UserManager users=new android.os.UserManager(); public <T>T getSystemService(Class<T> c){return c.cast(users);} }',
'android/content/Intent.java':'package android.content; public class Intent {public static final String ACTION_BOOT_COMPLETED="boot",ACTION_MY_PACKAGE_REPLACED="replace";String a;public Intent(String a){this.a=a;}public String getAction(){return a;}}',
'android/content/BroadcastReceiver.java':'package android.content;public abstract class BroadcastReceiver {public abstract void onReceive(Context c,Intent i);}',
'android/os/Build.java':'package android.os;public class Build {public static String MODEL="Odin3";}',
'android/os/UserManager.java':'package android.os;public class UserManager {public boolean unlocked=true;public boolean isUserUnlocked(){return unlocked;}}',
'android/util/Log.java':'package android.util;public class Log {public static int e(String a,String b,Throwable t){return 0;}}',
'dev/odin/controls/SegmentSession.java':'package dev.odin.controls;class SegmentSession {static boolean owns=true,allowed=true,fail;static int starts;static boolean owned(android.content.Context c){if(fail)throw new IllegalStateException();return owns;}static boolean requestService(android.content.Context c){starts++;return allowed;}}',
'dev/odin/controls/ControlNotifications.java':'package dev.odin.controls;class ControlNotifications {static int LED_ALERT=106,alerts;static void recovery(android.content.Context c,int id,String title,String message){if(id!=106)throw new AssertionError();alerts++;}}',
'dev/odin/controls/LedBootReceiverTest.java':'''package dev.odin.controls;
public class LedBootReceiverTest {
 static int checks;static void expect(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static void reset(){SegmentSession.owns=true;SegmentSession.allowed=true;SegmentSession.fail=false;SegmentSession.starts=0;ControlNotifications.alerts=0;GameProfileSession.pending=false;android.os.Build.MODEL="Odin3";}
 public static void main(String[] args){
  LedBootReceiver r=new LedBootReceiver();android.content.Context c=new android.content.Context();
  for(String action:new String[]{android.content.Intent.ACTION_BOOT_COMPLETED,android.content.Intent.ACTION_MY_PACKAGE_REPLACED}){
   reset();r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==1&&ControlNotifications.alerts==0);
   reset();SegmentSession.owns=false;r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==0&&ControlNotifications.alerts==0);
   reset();SegmentSession.owns=false;GameProfileSession.pending=true;r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==1&&ControlNotifications.alerts==0);
   reset();c.users.unlocked=false;r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==0);c.users.unlocked=true;
   reset();android.os.Build.MODEL="Odin2";r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==0);
   reset();SegmentSession.allowed=false;r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==1&&ControlNotifications.alerts==1&&SegmentSession.owns);
   reset();SegmentSession.fail=true;r.onReceive(c,new android.content.Intent(action));expect(SegmentSession.starts==0&&ControlNotifications.alerts==1&&SegmentSession.owns);
  }
  reset();r.onReceive(c,new android.content.Intent("untrusted-other-action"));r.onReceive(c,null);expect(SegmentSession.starts==0);
  reset();c.users=null;r.onReceive(c,new android.content.Intent(android.content.Intent.ACTION_BOOT_COMPLETED));expect(SegmentSession.starts==0);
  System.out.println("PASS "+checks+" actual boot-receiver host checks; no device or synthetic Android broadcasts");
 }
}'''
}
for rel,text in fixtures.items():
 f=work/'src'/rel;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(text,encoding='utf-8')
classes=work/'classes';classes.mkdir(exist_ok=True)
java=Path(r'C:\APK-Workbench\Toolchain\Java\bin')
subprocess.run([str(java/'javac.exe'),'-encoding','UTF-8','-d',str(classes),*[str(work/'src'/x) for x in fixtures],str(p/'Source/src/dev/odin/controls/LedBootReceiver.java')],check=True)
subprocess.run([str(java/'java.exe'),'-cp',str(classes),'dev.odin.controls.LedBootReceiverTest'],check=True)
ns={'a':'http://schemas.android.com/apk/res/android'};m=ET.parse(p/'Source/AndroidManifest.xml').getroot();attr='{'+ns['a']+'}'
assert any(x.get(attr+'name')=='android.permission.RECEIVE_BOOT_COMPLETED' for x in m.findall('uses-permission'))
r=m.find("application/receiver[@a:name='.LedBootReceiver']",ns);assert r is not None and r.get(attr+'exported')=='false' and r.get(attr+'directBootAware')=='false'
assert {x.get(attr+'name') for x in r.findall('intent-filter/action')}=={'android.intent.action.BOOT_COMPLETED','android.intent.action.MY_PACKAGE_REPLACED'}
print('PASS boot permission, private post-unlock receiver, narrow actions; hardware reboot acceptance still pending')
(work/'result.json').write_text(json.dumps({'actualReceiverChecks':16,'manifestChecks':'passed','hostOnly':True,'hardwareBootVerified':False},indent=2),encoding='utf-8')
