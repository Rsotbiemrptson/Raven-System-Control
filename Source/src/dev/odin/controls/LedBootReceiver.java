package dev.odin.controls;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.UserManager;
/** Resume an existing Odin 3 LED owner after unlock, never fan/CPU profiles. */
public final class LedBootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent intent){
  if(intent==null)return;
  String action=intent.getAction();
  if(!Intent.ACTION_BOOT_COMPLETED.equals(action)&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))return;
  if(!"Odin3".equals(Build.MODEL))return;
  UserManager users=c.getSystemService(UserManager.class);
  if(users==null||!users.isUserUnlocked())return;
  // Tiles need an initial update even when no LED session is owned.
  TileStartup.ensure(c,Intent.ACTION_BOOT_COMPLETED.equals(action));
  try{
   // A saved definition alone is not permission to take over current stock LEDs.
   if(!GameProfileSession.bootLEDRecoveryPending(c)&&!SegmentSession.owned(c))return;
   if(!SegmentSession.requestService(c))ControlNotifications.recovery(c,ControlNotifications.LED_ALERT,"Raven · LED recovery","Android deferred saved LED startup. Open Raven to resume your lighting. Your saved settings are retained.");
  }catch(RuntimeException error){
   android.util.Log.e("RavenSegments","Boot LED recovery deferred; saved state retained",error);
   ControlNotifications.recovery(c,ControlNotifications.LED_ALERT,"Raven · LED recovery","Saved LED startup could not be confirmed. Open Raven to check lighting. Your saved settings are retained.");
  }
 }
}
