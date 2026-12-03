import org.json.*;import java.lang.reflect.*;import java.nio.charset.StandardCharsets;
/** Load the real staged Game Assistant backup codec from its APK classpath. */
public final class GameAssistantFanCodecCheck {
 public static void main(String[] args)throws Exception{
  JSONObject fan=new JSONObject().put("kind","curve").put("manual",55).put("zone","cpu-average").put("points","45:0,50:50,75:70").put("sensor","gpu-max").put("rampMode","down").put("rampRate",3);
  JSONObject definitions=new JSONObject().put("schema",1).put("led",new JSONObject()).put("cpu",new JSONObject()).put("fan",new JSONObject().put("Fan QA",fan));
  JSONObject p=new JSONObject().put("preferences",new JSONObject()).put("systemUi",new JSONObject()).put("config_list",new JSONArray()).put("last_config",new JSONArray()).put("application_config",new JSONArray()).put("ravenProfiles",definitions);
  Class<?> codec=Class.forName("dev.raven.gameassistant.BackupCodec");JSONObject wrapped=(JSONObject)codec.getMethod("wrap",JSONObject.class).invoke(null,p);JSONObject parsed=(JSONObject)codec.getMethod("parse",byte[].class).invoke(null,(Object)wrapped.toString().getBytes(StandardCharsets.UTF_8));
  JSONObject result=parsed.getJSONObject("payload").getJSONObject("ravenProfiles").getJSONObject("fan").getJSONObject("Fan QA");if(!result.getString("sensor").equals("gpu-max")||!result.getString("rampMode").equals("down")||result.getInt("rampRate")!=3)throw new Exception("Backup lost fan options");
  System.out.println("PASS: actual Game Assistant backup codec retains fan sensor, ramp mode and ramp rate.");
 }
}
