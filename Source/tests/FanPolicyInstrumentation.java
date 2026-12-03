package dev.raven.fanqa;
import android.app.Instrumentation;import android.content.*;import android.os.*;
import java.lang.reflect.*;import java.util.*;import org.json.*;

/** Temporary, separately signed test APK. No screenshots or temperature writes. */
public final class FanPolicyInstrumentation extends Instrumentation {
 Context c;ClassLoader loader;int checks;Map<String,?> original;String initialSettings;
 static final String NAME="__Raven fan policy QA__";
 interface Probe{boolean ready()throws Exception;}
 Object call(String cls,String method,Class<?>[] types,Object... args)throws Exception{Method m=Class.forName("dev.odin.controls."+cls,true,loader).getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(null,args);}
 Object field(String name)throws Exception{Field f=Class.forName("dev.odin.controls.FanService",true,loader).getDeclaredField(name);f.setAccessible(true);return f.get(null);}
 String root(String command)throws Exception{return (String)call("Root","read",new Class[]{String.class},command);}
 void ok(boolean condition,String why)throws Exception{if(!condition)throw new Exception(why);checks++;}
 void await(Probe probe,String why)throws Exception{long end=SystemClock.elapsedRealtime()+15000;while(SystemClock.elapsedRealtime()<end){if(probe.ready()){checks++;return;}SystemClock.sleep(150);}throw new Exception(why+"; status="+field("status"));}
 String settings()throws Exception{return root("settings get system fan_mode; settings get system fan_speed; settings get system smart_fan_mode_switch").trim();}
 boolean custom()throws Exception{return root("if [ -d /data/local/odin-controls/run ];then echo yes;else echo no;fi").trim().equals("yes");}
 void start(String sensor,String ramp,int rate)throws Exception{c.startForegroundService(new Intent().setClassName(c,"dev.odin.controls.FanService").setAction("apply").putExtra("gameOverride",true).putExtra("kind","manual").putExtra("manual",55).putExtra("points","45:0,50:50,75:70").putExtra("sensor",sensor).putExtra("rampMode",ramp).putExtra("rampRate",rate).putExtra("profileName",NAME));}
 void stop()throws Exception{c.startForegroundService(new Intent().setClassName(c,"dev.odin.controls.FanService").setAction("stock").putExtra("mode",4).putExtra("gameOverride",true));await(()->field("instance")==null&&!custom(),"Fan service did not stop");}
 void restorePrefs(){if(original==null)return;SharedPreferences.Editor e=c.getSharedPreferences("profile",0).edit().clear();for(Map.Entry<String,?> v:original.entrySet()){Object x=v.getValue();String k=v.getKey();if(x instanceof String)e.putString(k,(String)x);else if(x instanceof Boolean)e.putBoolean(k,(Boolean)x);else if(x instanceof Integer)e.putInt(k,(Integer)x);else if(x instanceof Long)e.putLong(k,(Long)x);else if(x instanceof Float)e.putFloat(k,(Float)x);else if(x instanceof Set)e.putStringSet(k,(Set<String>)x);}if(!e.commit())throw new RuntimeException("Could not restore profile preferences");}
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){c=getTargetContext();loader=c.getClassLoader();Bundle result=new Bundle();try{
  SystemClock.sleep(1200);original=new HashMap<>(c.getSharedPreferences("profile",0).getAll());initialSettings=settings();ok(initialSettings.equals("4\nnull\n1"),"Expected idle OEM Smart baseline");ok(!custom(),"A custom fan session is already active");
  for(String sensor:new String[]{"cpu-average","cpu-max","gpu-max","battery"}){
   start(sensor,"down",3);await(()->custom()&&root("cat /data/local/odin-controls/run/config").contains(" "+sensor+" "),"Sensor was not applied: "+sensor);String config=root("cat /data/local/odin-controls/run/config");ok(config.trim().endsWith("down 3"),"Ramp fields missing");
  }
  JSONObject profile=new JSONObject().put("kind","manual").put("manual",55).put("points","45:0,50:50,75:70").put("zone","cpu-average").put("sensor","gpu-max").put("rampMode","down").put("rampRate",3);
  c.getSharedPreferences("profile",0).edit().putString("fan:"+NAME,profile.toString()).commit();JSONObject exported=(JSONObject)call("ProfileDefinitions","export",new Class[]{Context.class},c);JSONObject saved=exported.getJSONObject("fan").getJSONObject(NAME);ok(saved.getString("sensor").equals("gpu-max")&&saved.getString("rampMode").equals("down")&&saved.getInt("rampRate")==3,"Export lost fan options");
  c.getSharedPreferences("profile",0).edit().remove("fan:"+NAME).commit();call("ProfileDefinitions","restore",new Class[]{Context.class,JSONObject.class,boolean.class},c,exported,false);ok(new JSONObject(c.getSharedPreferences("profile",0).getString("fan:"+NAME,"{}")).getString("sensor").equals("gpu-max"),"Import lost fan options");
  call("Root","call",new Class[]{String.class},"input keyevent 223");await(()->(Boolean)field("paused")&&!custom()&&settings().startsWith("4\n"),"Screen off did not return fan control to Smart");ok(settings().endsWith("\n1"),"OEM Smart switch was not enabled");
  Field ticker=Class.forName("dev.odin.controls.FanService",true,loader).getDeclaredField("ticker");ticker.setAccessible(true);ok(ticker.get(field("instance"))==null,"Sleeping session still has a heartbeat timer");
  // Exercise an actual profile application while asleep, as a background client might.
  call("ProfileActions","applyScoped",new Class[]{Context.class,boolean.class,String.class},c,true,NAME);SystemClock.sleep(4000);ok(!custom()&&(Boolean)field("paused")&&settings().startsWith("4\n"),"A background profile restarted the fan while asleep");
  call("Root","call",new Class[]{String.class},"input keyevent 224");await(()->!(Boolean)field("paused")&&custom(),"Wake did not resume the selected fan profile");ok(root("cat /data/local/odin-controls/run/config").contains("gpu-max"),"Wake lost sensor selection");
  stop();ok(settings().equals(initialSettings),"Fan settings were not retained after test");restorePrefs();ok(c.getSharedPreferences("profile",0).getAll().equals(original),"Saved user preferences changed");
  result.putString("result","PASS "+checks+" live fan checks: sensors, ramp configuration, export/import, screen-off Smart handoff, no sleeping heartbeat, background apply guard, wake resume and exact preference restore.");finish(0,result);
 }catch(Throwable error){try{call("Root","call",new Class[]{String.class},"input keyevent 224");stop();restorePrefs();}catch(Throwable recovery){error.addSuppressed(recovery);}result.putString("result","FAIL "+error+" "+Arrays.toString(error.getStackTrace()));finish(1,result);}}
}
