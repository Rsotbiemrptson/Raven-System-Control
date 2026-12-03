package dev.odin.controls;
import java.util.Locale;
/** Pure color operations shared by live segment switching and profile requests. */
final class SegmentColors {
 static boolean multipleColors(String[] colors,int[] levels,boolean[] enabled){
  if(colors==null||levels==null||enabled==null||colors.length!=4||levels.length!=4||enabled.length!=4)throw new IllegalArgumentException("Invalid ring colors");
  String first=null;boolean different=false;
  for(int n=0;n<4;n++){if(colors[n]==null||!colors[n].matches("[A-Fa-f0-9]{6}")||levels[n]<0||levels[n]>100)throw new IllegalArgumentException("Invalid ring colors");if(!enabled[n]||levels[n]==0||colors[n].equals("000000"))continue;String color=colors[n].toUpperCase(Locale.ROOT);if(first==null)first=color;else different|=!first.equals(color);}
  return different;
 }
 static int nextEffect(int phase,boolean counterclockwise){
  if(phase<0||phase>11)throw new IllegalArgumentException("Invalid ring animation phase");
  return (phase+(counterclockwise?11:1))%12;
 }
 /** Modes: -1 static, 0 per-segment color chase, 1 full color rotation. Zero sections stay off. */
 static String animate(String packed,int leftMode,int rightMode,int leftPhase,int rightPhase){
  if(packed==null||!packed.matches("[A-Fa-f0-9]{48}")||leftMode< -1||leftMode>1||rightMode< -1||rightMode>1||leftPhase<0||leftPhase>11||rightPhase<0||rightPhase>11)throw new IllegalArgumentException("Invalid ring animation");
  StringBuilder out=new StringBuilder(48);
  for(int ring=0;ring<2;ring++){
   int mode=ring==0?leftMode:rightMode,phase=ring==0?leftPhase:rightPhase;
   int[] lit=new int[4];int count=0;
   for(int pos=0;pos<4;pos++)if(!packed.substring((ring*4+pos)*6,(ring*4+pos+1)*6).equals("000000"))lit[count++]=pos;
   for(int pos=0;pos<4;pos++){
    int at=(ring*4+pos)*6,source=pos,index=-1;
    for(int n=0;n<count;n++)if(lit[n]==pos)index=n;
    if(mode<0){out.append(packed,at,at+6);continue;}
    if(index<0||mode==0&&pos!=phase%4){out.append("000000");continue;}
    source=mode==0?pos:lit[(index-phase%count+count)%count];
    out.append(packed,(ring*4+source)*6,(ring*4+source+1)*6);
   }
  }
  return out.toString();
 }
 /** The head stays full; its previous physical neighbor fades 50%, 33%, 16%, 0%. */
 static String animateSoft(String packed,int leftMode,int rightMode,int leftPhase,int rightPhase,boolean leftReverse,boolean rightReverse,int fadeStep){
  if(fadeStep<0||fadeStep>3)throw new IllegalArgumentException("Invalid chase fade step");
  String base=animate(packed,leftMode,rightMode,leftPhase,rightPhase);StringBuilder out=new StringBuilder(base);
  int percent=50*(3-fadeStep)/3;
  for(int ring=0;ring<2;ring++){
   if((ring==0?leftMode:rightMode)!=0)continue;
   int phase=ring==0?leftPhase:rightPhase,tail=(phase%4+((ring==0?leftReverse:rightReverse)?1:3))%4,at=(ring*4+tail)*6;
   if(packed.substring(at,at+6).equals("000000"))continue;
   String color=packed.substring(at,at+6);
   out.replace(at,at+6,rgb(color,percent,true));
  }
  return out.toString();
 }
 static int nextChase(int position,boolean counterclockwise){
  if(position<0||position>3)throw new IllegalArgumentException("Invalid chase position");
  return (position+(counterclockwise?3:1))%4;
 }
 static String chase(String packed,int position){
  if(position<0||position>3)throw new IllegalArgumentException("Invalid chase frame");
  return chase(packed,position,position);
 }
 // -1 leaves that ring's complete saved pattern static.
 static String chase(String packed,int left,int right){
  if(packed==null||!packed.matches("[A-Fa-f0-9]{48}")||left< -1||left>3||right< -1||right>3)throw new IllegalArgumentException("Invalid chase frame");
  StringBuilder out=new StringBuilder(48);
  for(int n=0;n<8;n++){int position=n<4?left:right;out.append(position<0||n%4==position?packed.substring(n*6,n*6+6):"000000");}
  return out.toString();
 }
 // Logical positions remain TL, TR, BR, BL. Only output moves clockwise.
 static String rotate(String packed,int left,int right){
  if(packed==null||!packed.matches("[A-Fa-f0-9]{48}")||left<0||left>3||right<0||right>3)throw new IllegalArgumentException("Invalid ring rotation");
  StringBuilder out=new StringBuilder(48);
  for(int ring=0;ring<2;ring++)for(int pos=0;pos<4;pos++){int source=ring*4+(pos-(ring==0?left:right)+4)%4;out.append(packed,source*6,source*6+6);}
  return out.toString();
 }
 static String rgb(String hex,int brightness,boolean enabled){
  if(hex==null||!hex.matches("[A-Fa-f0-9]{6}")||brightness<0||brightness>100)throw new IllegalArgumentException("Invalid segment color or brightness");
  int color=Integer.parseInt(hex,16),level=enabled?brightness:0;
  return String.format(Locale.ROOT,"%02X%02X%02X",((color>>16)&255)*level/100,((color>>8)&255)*level/100,(color&255)*level/100);
 }
 static String replace(String packed,int index,String hex,int brightness,boolean enabled){
  if(packed==null||!packed.matches("[A-Fa-f0-9]{48}")||index<0||index>=8)throw new IllegalArgumentException("Invalid segment position or current lighting");
  return packed.substring(0,index*6)+rgb(hex,brightness,enabled)+packed.substring(index*6+6);
 }
 static String effectiveMask(String packed,String requested){
  if(packed==null||!packed.matches("[A-Fa-f0-9]{48}")||requested==null||!requested.matches("[01],[01]"))throw new IllegalArgumentException("Invalid segment output or ring mask");
  return (requested.charAt(0)=='1'&&!packed.substring(0,24).equals("000000000000000000000000")?"1":"0")+","+(requested.charAt(2)=='1'&&!packed.substring(24).equals("000000000000000000000000")?"1":"0");
 }
}
