package dev.odin.controls;
import java.util.Arrays;
import org.json.JSONObject;

/** Portable fan policy options. Legacy profiles retain their existing behavior. */
final class FanOptions {
 static final String[] SENSORS={"cpu-average","cpu-max","gpu-max","battery"};
 static final String[] SENSOR_LABELS={"CPU average","CPU hottest","GPU hottest","Battery"};
 static final String[] RAMPS={"off","both","up","down"};
 static final String[] RAMP_LABELS={"Off","Both directions","Speed up only","Slow down only"};
 static String sensor(JSONObject p){String s=p.optString("sensor","cpu-average");if(!Arrays.asList(SENSORS).contains(s))throw new IllegalArgumentException("Unsupported fan sensor");return s;}
 static String ramp(JSONObject p){String s=p.optString("rampMode","off");if(!Arrays.asList(RAMPS).contains(s))throw new IllegalArgumentException("Unsupported fan ramp");return s;}
 static int rate(JSONObject p){int n=p.optInt("rampRate",5);if(n<1||n>20)throw new IllegalArgumentException("Ramp rate must be 1–20 percentage points per second");return n;}
}
