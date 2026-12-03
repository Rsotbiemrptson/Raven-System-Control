package dev.odin.controls;
import dev.raven.profileformat.PortableProfiles;
import org.json.*;
public final class FanProfileFormatCheck {
 static int checks;
 static void ok(boolean value)throws Exception{if(!value)throw new Exception("Profile format assertion failed");checks++;}
 interface Check{void run()throws Exception;}
 static void rejects(Check c)throws Exception{try{c.run();}catch(Exception expected){checks++;return;}throw new Exception("Invalid fan options accepted");}
 static JSONObject profile()throws Exception{return new JSONObject().put("kind","curve").put("manual",55).put("zone","cpu-average").put("points","45:0,50:50,75:70");}
 static JSONObject archive(JSONObject p)throws Exception{return PortableProfiles.empty().put("fan",new JSONObject().put("Test",p));}
 public static void main(String[] args)throws Exception{
  JSONObject legacy=profile();PortableProfiles.validate(archive(legacy));ok(FanOptions.sensor(legacy).equals("cpu-average"));ok(FanOptions.ramp(legacy).equals("off"));ok(FanOptions.rate(legacy)==5);
  for(String sensor:FanOptions.SENSORS)for(String ramp:FanOptions.RAMPS){JSONObject p=profile().put("sensor",sensor).put("rampMode",ramp).put("rampRate",3);JSONObject a=archive(p);PortableProfiles.validate(a);JSONObject merged=PortableProfiles.merge(PortableProfiles.empty(),a,false);ok(merged.getJSONObject("fan").getJSONObject("Test").getString("sensor").equals(sensor));ok(merged.getJSONObject("fan").getJSONObject("Test").getString("rampMode").equals(ramp));ok(merged.getJSONObject("fan").getJSONObject("Test").getInt("rampRate")==3);}
  rejects(()->PortableProfiles.validate(archive(profile().put("sensor","skin"))));rejects(()->PortableProfiles.validate(archive(profile().put("rampMode","invalid"))));
  for(int n:new int[]{0,21,-1})rejects(()->PortableProfiles.validate(archive(profile().put("rampRate",n))));
  rejects(()->PortableProfiles.validate(archive(profile().put("rampRate","5"))));rejects(()->PortableProfiles.validate(archive(profile().put("rampRate",2.5))));
  System.out.println("PASS "+checks+" fan profile checks: legacy defaults, all sensor/ramp combinations, merge retention and invalid-field rejection.");
 }
}
