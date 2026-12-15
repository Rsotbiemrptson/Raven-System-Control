package dev.odin.controls;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Only the observed OEM protocol. No global SELinux changes or filesystem remounts. */
final class Root {
 static volatile int chaseLeftPosition,chaseRightPosition,chaseFadeStep;
 static boolean chaseOn(Context c,int ring){android.content.SharedPreferences p=c.getSharedPreferences("profile",0);return p.getBoolean(ring==0?"ringChaseLeft":"ringChaseRight",p.getBoolean("ringChase",false));}
 static boolean chaseReverse(Context c,int ring){android.content.SharedPreferences p=c.getSharedPreferences("profile",0);return p.getBoolean(ring==0?"ringChaseLeftReverse":"ringChaseRightReverse",p.getBoolean("ringChaseReverse",false));}
 static boolean anyChase(Context c){return chaseOn(c,0)||chaseOn(c,1);}
 static int ringEffect(Context c,int ring){return c.getSharedPreferences("profile",0).getInt(ring==0?"ringEffectLeft":"ringEffectRight",0)==1?1:0;}
 static String effectFrame(Context c,String packed,int left,int right){return SegmentColors.animateSoft(packed,chaseOn(c,0)?ringEffect(c,0):-1,chaseOn(c,1)?ringEffect(c,1):-1,left,right,chaseReverse(c,0),chaseReverse(c,1),chaseFadeStep);}
 static boolean softChase(Context c){String mask=DeviceState.get(c,"joystick_light_enabled");return mask.matches("[01],[01]")&&(chaseOn(c,0)&&ringEffect(c,0)==0&&mask.charAt(0)=='1'||chaseOn(c,1)&&ringEffect(c,1)==0&&mask.charAt(2)=='1');}
 static synchronized String call(String command)throws Exception {
  if(command.getBytes(StandardCharsets.UTF_8).length>192)throw new IOException("Request too long");
  Class<?> sm=Class.forName("android.os.ServiceManager");
  IBinder binder=(IBinder)sm.getMethod("getService",String.class).invoke(null,"PServerBinder");
  if(binder==null)throw new IOException("AYN privileged service is unavailable to this app");
  Parcel in=Parcel.obtain(),out=Parcel.obtain();
  try {in.writeStringArray(new String[]{command,"1"});
   if(!binder.transact(0,in,out,0))throw new IOException("OEM service rejected the request");
   byte[] bytes=out.createByteArray();if(bytes==null)throw new IOException("OEM service returned no result");
   return new String(bytes,StandardCharsets.UTF_8).trim();
  }finally{in.recycle();out.recycle();}
 }
 static String q(String s){return "'"+s.replace("'","'\\''")+"'";}
 static synchronized boolean chaseStep(Context c,int left,int right,int fade,java.util.function.BooleanSupplier current)throws Exception{
  if(!current.getAsBoolean()||!anyChase(c)||!c.getSystemService(PowerManager.class).isInteractive())return false;
  String frame=SegmentSession.packed(c),mask=DeviceState.get(c,"joystick_light_enabled");
  if(frame.isEmpty()||!mask.matches("[01],[01]")||mask.equals("0,0"))return false;
  if(!(chaseOn(c,0)&&mask.charAt(0)=='1')&&!(chaseOn(c,1)&&mask.charAt(2)=='1'))return false;
  chaseLeftPosition=left;chaseRightPosition=right;chaseFadeStep=fade;
  String result=read("/data/local/odin-controls/ring-segments step "+aligned(c,effectFrame(c,frame,left,right))+" "+mask);
  if(!result.startsWith("OK"))throw new IOException(result);
  return true;
 }
 static synchronized void chaseEnabled(Context c,boolean on)throws Exception{
  android.content.SharedPreferences p=c.getSharedPreferences("profile",0);
  if(!p.edit().putBoolean("ringChase",on).putBoolean("ringChaseLeft",on).putBoolean("ringChaseRight",on).commit())throw new IOException("Could not save circular chase");
  if(on)SegmentSession.ensureService(c);else resumeSegments(c);
 }
 static synchronized void ringChase(Context c,int ring,boolean on,String request)throws Exception{
  if(ring<0||ring>1||(on&&(request==null||!request.startsWith("light-segments "))))throw new IOException("Circular chase requires individual segments");
  String key=ring==0?"ringChaseLeft":"ringChaseRight";android.content.SharedPreferences p=c.getSharedPreferences("profile",0);boolean previous=chaseOn(c,ring);
  if(!p.edit().putBoolean(key,on).commit())throw new IOException("Could not save circular chase");
  try{if(on)run(c,request);else resumeSegments(c);}catch(Exception e){p.edit().putBoolean(key,previous).commit();throw e;}
 }
 static synchronized void ringAnimation(Context c,int ring,int selection,String request)throws Exception{
  if(ring<0||ring>1||selection<0||selection>2||selection>0&&(request==null||!request.startsWith("light-segments ")))throw new IOException("Invalid ring animation");
  android.content.SharedPreferences p=c.getSharedPreferences("profile",0);String power=ring==0?"ringChaseLeft":"ringChaseRight",effect=ring==0?"ringEffectLeft":"ringEffectRight";boolean previousOn=chaseOn(c,ring);int previousMode=ringEffect(c,ring);
  if(!p.edit().putBoolean(power,selection>0).putInt(effect,selection==1?1:0).commit())throw new IOException("Could not save ring animation");
  try{if(selection>0)run(c,request);else resumeSegments(c);}catch(Exception e){p.edit().putBoolean(power,previousOn).putInt(effect,previousMode).commit();throw e;}
 }
 static String aligned(Context c,String packed){
  android.content.SharedPreferences p=c.getSharedPreferences("profile",0);
  return SegmentColors.rotate(packed,p.getInt("ringRotationLeft",0),p.getInt("ringRotationRight",0));
 }
 static String segmentOutputArgs(Context c,String packed,String mask)throws Exception{
  String args="light-segments "+aligned(c,packed)+" "+mask;
  if(!anyChase(c))return args;
  File dir=c.getExternalFilesDir(null);if(dir==null)throw new IOException("App storage unavailable");
  File temp=new File(dir,"segment-output.txt.tmp"),target=new File(dir,"segment-output.txt");
  try(OutputStream out=new FileOutputStream(temp)){out.write(aligned(c,effectFrame(c,packed,chaseLeftPosition,chaseRightPosition)).getBytes(StandardCharsets.US_ASCII));}
  if(!temp.renameTo(target))throw new IOException("Could not stage ring animation frame");
  return args+" frame";
 }
 static synchronized void ringEffect(Context c,int ring,int mode)throws Exception{
  if(ring<0||ring>1||mode<0||mode>1)throw new IOException("Invalid ring animation effect");
  android.content.SharedPreferences p=c.getSharedPreferences("profile",0);String key=ring==0?"ringEffectLeft":"ringEffectRight";int previous=ringEffect(c,ring);
  if(!p.edit().putInt(key,mode).commit())throw new IOException("Could not save ring animation effect");
  try{if(chaseOn(c,ring))resumeSegments(c);}catch(Exception e){p.edit().putInt(key,previous).commit();throw e;}
 }
 static synchronized void ringRotation(Context c,int ring,int turns)throws Exception{
  if(ring<0||ring>1||turns<0||turns>3)throw new IOException("Invalid ring alignment");
  android.content.SharedPreferences p=c.getSharedPreferences("profile",0);String key=ring==0?"ringRotationLeft":"ringRotationRight";
  int previous=p.getInt(key,0);String frame=SegmentSession.packed(c),mask=DeviceState.get(c,"joystick_light_enabled");
  if(!p.edit().putInt(key,turns).commit())throw new IOException("Could not save ring alignment");
  try{if(!frame.isEmpty())run(c,"light-segments "+frame+" "+mask);}
  catch(Exception e){p.edit().putInt(key,previous).commit();throw e;}
 }
 static synchronized File helper(Context c)throws Exception {
  File dir=c.getExternalFilesDir(null);
  if(dir==null)throw new IOException("App storage unavailable");
  for(String name:new String[]{"performance-guard.sh","performance.sh","hardware.sh","ring-segments","odin2-zones"}){
   File file=new File(dir,name),temp=new File(dir,name+".tmp");
   try(InputStream in=c.getAssets().open(name);OutputStream out=new FileOutputStream(temp)){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   }
   if(!temp.renameTo(file))throw new IOException("Could not stage hardware helper");
  }
  return new File(dir,"hardware.sh");
 }
 static synchronized String run(Context c,String args)throws Exception {
  if(ZoneSession.handles(c,args))return ZoneSession.run(c,args);
  return runDirect(c,args);
 }
 static synchronized String runDirect(Context c,String args)throws Exception {return runDirect(c,args,false);}
 static synchronized String runDirect(Context c,String args,boolean retainFailedSession)throws Exception {
  String retained=SegmentSession.packed(c);
  if(!retained.isEmpty()&&args.startsWith("light-ring-enable ")){
   String[] fields=args.split(" ");String mask=DeviceState.get(c,"joystick_light_enabled");
   if(fields.length!=3||!fields[1].matches("left|right|both")||!fields[2].matches("[01]")||!mask.matches("[01],[01]"))throw new IOException("Invalid ring power request");
   mask=fields[1].equals("left")?fields[2]+","+mask.charAt(2):fields[1].equals("right")?mask.charAt(0)+","+fields[2]:fields[2]+","+fields[2];
   args="light-segments "+retained+" "+mask;
  }
  if(args.startsWith("light-segments ")){String[] fields=args.split(" ");if(fields.length!=3)throw new IOException("Invalid segment request");args="light-segments "+fields[1]+" "+SegmentColors.effectiveMask(fields[1],fields[2]);}
  File h=helper(c);
  if(args.startsWith("light-ring "))restoreStockColors(c,h);
  if(args.startsWith("light-segments "))SegmentSession.captureStock(c);
  // Retain logical frames in Android; the hardware helper retains the aligned
  // output. Replaying after wake therefore never rotates an already rotated frame.
  String outputArgs=args;
  if(args.startsWith("light-segments ")){String[] fields=args.split(" ");outputArgs=segmentOutputArgs(c,fields[1],fields[2]);}
  String command="sh "+q(h.getPath())+" "+outputArgs;
  // The OEM command bridge returns only one stdout line. Encode the structured
  // performance readout through the existing read path to retain every field.
    String previous=SegmentSession.packed(c);
  String previousMask=DeviceState.get(c,"joystick_light_enabled");
  boolean led=args.startsWith("light")||args.equals("restore-light");
  if(led)SegmentSession.writing=true;
  String result;
  try{
   result=args.equals("performance-status")?read(command):call(command);
   if(result.startsWith("OK")&&args.startsWith("light-ring-restore "))SystemClock.sleep(300);
   if(result.startsWith("OK")&&led){
    if(args.startsWith("light-segments "))SegmentSession.remember(c,args.split(" ")[1]);
    else if(!previous.isEmpty()&&(args.startsWith("light-ring-enable ")||args.equals("light-off"))){
     String mask=DeviceState.get(c,"joystick_light_enabled");
     if(!mask.equals(previousMask)&&!mask.equals("0,0"))SystemClock.sleep(250);
     String replay=call("sh "+q(h.getPath())+" "+segmentOutputArgs(c,previous,mask));
     if(!replay.startsWith("OK"))throw new IOException(replay);
     SegmentSession.remember(c,previous);
    }else if(!args.equals("light-segments-probe")&&!args.equals("light-segments-sleep"))SegmentSession.forget(c);
   }
  }catch(Exception e){
   if(!retainFailedSession&&args.startsWith("light-segments ")){try{restoreStockColors(c,h);SegmentSession.forget(c);}catch(Exception recovery){e.addSuppressed(recovery);}}
   throw e;
  }finally{if(led)SegmentSession.writing=false;}
  if(!retainFailedSession&&!result.startsWith("OK")&&args.startsWith("light-segments ")){restoreStockColors(c,h);SegmentSession.forget(c);}
  if(!result.startsWith("OK"))throw new IOException(result.isEmpty()?"No helper response; privileged access may be restricted":result);
  return result;
 }
 // Restore only our dark fallback; never replace an explicit stock color change.
 static void restoreStockColors(Context c,File h)throws Exception {
  String colors=c.getSharedPreferences("profile",0).getString("segmentStockColors",null);
  if(colors==null)return;
  String result=call("sh "+q(h.getPath())+" light-stock-colors "+q(colors));
  if(!result.startsWith("OK"))throw new IOException(result);
 }
 static synchronized void releaseSegments(Context c){
  if(SegmentSession.owned(c))return;
  SegmentSession.writing=true;
  try{restoreStockColors(c,helper(c));SegmentSession.forget(c);DeviceState.refreshTiles(c);}
  catch(Exception e){android.util.Log.e("RavenSegments","Cannot restore stock color; original retained",e);ControlNotifications.recovery(c,ControlNotifications.LED_ALERT,"Raven · LED recovery","Stock lighting could not be restored. The original settings are retained; check LEDs.");}
  finally{SegmentSession.writing=false;}
 }
 static synchronized void resumeSegments(Context c)throws Exception {resumeSegments(c,false);}
 static synchronized void resumeSegments(Context c,boolean retainFailedSession)throws Exception {
  if(!c.getSystemService(PowerManager.class).isInteractive())return;
  String packed=SegmentSession.packed(c),mask=DeviceState.get(c,"joystick_light_enabled");
  if(!packed.isEmpty()&&mask.matches("[01],[01]")&&!mask.equals("0,0"))runDirect(c,"light-segments "+packed+" "+mask,retainFailedSession);
 }
 static synchronized void sleepSegments(Context c)throws Exception {
  if(!c.getSystemService(PowerManager.class).isInteractive()&&SegmentSession.owned(c))run(c,"light-segments-sleep");
 }
 static String read(String command)throws Exception {
  String s=call("("+command+") 2>&1 | head -c 24000 | base64 -w 0");
  return new String(android.util.Base64.decode(s,android.util.Base64.DEFAULT),StandardCharsets.UTF_8);
 }
}



