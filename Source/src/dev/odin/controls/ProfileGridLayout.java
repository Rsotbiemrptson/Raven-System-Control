package dev.odin.controls;

/** Shared sizing contract for the Fan/LED chooser and firmware-hosted equivalent. */
final class ProfileGridLayout {
 private ProfileGridLayout(){}
 static int columns(int availableDp,float fontScale){
  float scale=Float.isNaN(fontScale)||Float.isInfinite(fontScale)?1:Math.max(1,fontScale);
  return Math.max(1,Math.min(3,(int)((Math.max(0,availableDp)+8)/(104*scale+8))));
 }
}
