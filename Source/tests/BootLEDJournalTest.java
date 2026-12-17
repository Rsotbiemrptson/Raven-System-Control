package dev.odin.controls;
import android.content.SharedPreferences;
import java.util.*;

public final class BootLEDJournalTest {
 static int checks;
 static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
 static final class Memory implements SharedPreferences {
  final Map<String,Object> data=new HashMap<>();boolean fail;
  public Map<String,?> getAll(){return new HashMap<>(data);}
  public String getString(String k,String d){return data.containsKey(k)?(String)data.get(k):d;}
  @SuppressWarnings("unchecked") public Set<String> getStringSet(String k,Set<String>d){return data.containsKey(k)?(Set<String>)data.get(k):d;}
  public int getInt(String k,int d){return data.containsKey(k)?(Integer)data.get(k):d;}
  public long getLong(String k,long d){return data.containsKey(k)?(Long)data.get(k):d;}
  public float getFloat(String k,float d){return data.containsKey(k)?(Float)data.get(k):d;}
  public boolean getBoolean(String k,boolean d){return data.containsKey(k)?(Boolean)data.get(k):d;}
  public boolean contains(String k){return data.containsKey(k);}
  public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){}
  public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){}
  public Editor edit(){return new Editor(){
   final Map<String,Object> additions=new HashMap<>();final Set<String> removed=new HashSet<>();boolean clear;
   public Editor putString(String k,String v){if(v==null)return remove(k);additions.put(k,v);return this;}
   public Editor putStringSet(String k,Set<String>v){additions.put(k,v);return this;}
   public Editor putInt(String k,int v){additions.put(k,v);return this;}
   public Editor putLong(String k,long v){additions.put(k,v);return this;}
   public Editor putFloat(String k,float v){additions.put(k,v);return this;}
   public Editor putBoolean(String k,boolean v){additions.put(k,v);return this;}
   public Editor remove(String k){removed.add(k);additions.remove(k);return this;}
   public Editor clear(){clear=true;return this;}
   public boolean commit(){if(fail)return false;if(clear)data.clear();for(String k:removed)data.remove(k);data.putAll(additions);return true;}
   public void apply(){commit();}
  };}
 }
 static Memory session(){Memory p=new Memory();p.edit().putInt("boot",7).putString("game","example.game").putString("global_led","original-global").putString("applied_led","red|profile").putString("applied_led_owner","red-lease").putString("global_cpu","old-cpu-session").putString("global_fan","old-fan-session").commit();return p;}
 public static void main(String[] args){
  Memory p=session();Map<String,?> original=p.getAll();BootLEDJournal.migrate(p,7,true,"legacy");check(p.getAll().equals(original));
  BootLEDJournal.migrate(p,8,true,"legacy");check(p.getInt("boot",-1)==8);check(p.getString(BootLEDJournal.SNAPSHOT,"").equals("original-global"));check(p.getString(BootLEDJournal.OWNER,"").equals("red-lease"));check(!p.contains("global_cpu")&&!p.contains("global_fan")&&!p.contains("game"));
  p.edit().putBoolean(BootLEDJournal.STARTED,true).putString("global_led","do-not-replace-pending").commit();BootLEDJournal.migrate(p,9,true,"other");check(p.getString(BootLEDJournal.SNAPSHOT,"").equals("original-global")&&p.getBoolean(BootLEDJournal.STARTED,false));
  p=session();p.edit().remove("applied_led_owner").commit();BootLEDJournal.migrate(p,8,true,"legacy-proof");check(p.getString(BootLEDJournal.OWNER,"").equals("legacy-proof"));
  p=session();p.edit().remove("applied_led").commit();BootLEDJournal.migrate(p,8,true,"{}");check(p.contains(BootLEDJournal.SNAPSHOT));
  p=session();original=p.getAll();BootLEDJournal.migrate(p,-1,true,"fallback");check(p.getAll().equals(original));
  p=session();original=p.getAll();p.fail=true;boolean rejected=false;try{BootLEDJournal.migrate(p,8,true,"fallback");}catch(IllegalStateException expected){rejected=true;}check(rejected&&p.getAll().equals(original));
  p=session();BootLEDJournal.migrate(p,8,false,"fallback");check(!p.contains(BootLEDJournal.SNAPSHOT)&&p.getInt("boot",-1)==8);
  p=new Memory();p.edit().putInt("boot",7).putString("game","old").commit();BootLEDJournal.migrate(p,8,true,"{}");check(!p.contains(BootLEDJournal.SNAPSHOT));
  p=session();BootLEDJournal.migrate(p,8,true,"fallback");p.edit().putString("unrelated","keep").commit();BootLEDJournal.clear(p);check(!p.contains(BootLEDJournal.SNAPSHOT)&&!p.contains(BootLEDJournal.OWNER)&&!p.contains(BootLEDJournal.STARTED)&&p.getString("unrelated","").equals("keep")&&p.getInt("boot",-1)==8);
  check(LedRecoveryOwner.exact("sig","frame","game","sig","frame","game"));
  check(!LedRecoveryOwner.exact("new-sig","frame","game","sig","frame","game"));
  check(!LedRecoveryOwner.exact("sig","new-frame","game","sig","frame","game"));
  check(!LedRecoveryOwner.exact("sig","frame","global","sig","frame","game"));
  check(!LedRecoveryOwner.exact("","frame","game","","frame","game"));
  String[] old={"dark","1,1"},target={"global","1,1"};
  check(LedRecoveryOwner.partial(old,old,target,"old","old","new","game","game","global"));
  check(LedRecoveryOwner.partial(target,old,target,"new","old","new","global","game","global"));
  check(!LedRecoveryOwner.partial(new String[]{"dark","0,0"},old,target,"old","old","new","game","game","global"));
  check(!LedRecoveryOwner.partial(new String[]{"oem-new","1,1"},old,target,"old","old","new","game","game","global"));
  check(!LedRecoveryOwner.partial(old,old,target,"manual-frame","old","new","game","game","global"));
  check(!LedRecoveryOwner.partial(old,old,target,"old","old","new","manual-choice","game","global"));
  System.out.println("PASS "+checks+" boot-journal and LED ownership checks: same boot, ended game, interrupted retry, unknown boot, failed commit, OEM/manual takeover and Odin2 scope");
 }
}
