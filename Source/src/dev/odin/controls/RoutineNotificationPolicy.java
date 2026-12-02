package dev.odin.controls;
/** Only untouched routine categories receive the new default. */
final class RoutineNotificationPolicy {
 static final String[] CHANNELS={"fan","ring-segments","performance"};
 static boolean shouldHide(String id,boolean userSelected){
  if(userSelected)return false;
  for(String allowed:CHANNELS)if(allowed.equals(id))return true;
  return false;
 }
}
