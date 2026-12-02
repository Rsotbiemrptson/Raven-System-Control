package dev.odin.controls;
public final class RoutineNotificationPolicyTest {
 public static void main(String[] args){
  for(String id:new String[]{"fan","ring-segments","performance"}){
   if(!RoutineNotificationPolicy.shouldHide(id,false))throw new AssertionError("Untouched status stays visible");
   if(RoutineNotificationPolicy.shouldHide(id,true))throw new AssertionError("User choice overwritten");
  }
  for(String id:new String[]{"recovery-alerts","",null,"other-app","fan-alert"})for(boolean selected:new boolean[]{false,true})if(RoutineNotificationPolicy.shouldHide(id,selected))throw new AssertionError("Category outside routine scope changed");
  System.out.println("PASS hidden routine defaults, explicit-choice preservation and recovery/unknown-category isolation");
 }
}
