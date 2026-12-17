package dev.odin.controls;
import android.content.SharedPreferences;

/** Preserve only LED rollback data when old boot-scoped game ownership expires. */
final class BootLEDJournal {
 static final String SNAPSHOT="boot_led_restore",OWNER="boot_led_owner",STARTED="boot_led_started";
 static void migrate(SharedPreferences p,int boot,boolean enabled,String legacyOwner){
  if(boot<0||p.getInt("boot",-2)==boot)return;
  String snapshot=enabled?p.getString(SNAPSHOT,null):null;
  String owner=enabled?p.getString(OWNER,null):null;
  boolean started=enabled&&p.getBoolean(STARTED,false);
  if(enabled&&snapshot==null&&p.contains("global_led")){
   snapshot=p.getString("global_led",null);
   owner=p.getString("applied_led_owner",legacyOwner);
  }
  SharedPreferences.Editor edit=p.edit().clear().putInt("boot",boot);
  if(snapshot!=null)edit.putString(SNAPSHOT,snapshot).putString(OWNER,owner==null?"{}":owner).putBoolean(STARTED,started);
  if(!edit.commit())throw new IllegalStateException("Could not preserve global LED recovery data");
 }
 static void clear(SharedPreferences p){
  if(!p.edit().remove(SNAPSHOT).remove(OWNER).remove(STARTED).commit())throw new IllegalStateException("Could not finish global LED recovery");
 }
}
