package dev.odin.controls;
public final class SegmentColorsTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  String original="7F0000007F0000007F7F4000FFFFFF101010202020303030";
  for(int index=0;index<8;index++){
   String off=SegmentColors.replace(original,index,"ABCDEF",75,false);
   check(off.substring(index*6,index*6+6).equals("000000"));
   check(off.substring(0,index*6).equals(original.substring(0,index*6)));
   check(off.substring(index*6+6).equals(original.substring(index*6+6)));
   check(SegmentColors.replace(off,index,"ABCDEF",75,true).substring(index*6,index*6+6).equals("8099B3"));
  }
  String rapid=original;for(int i=0;i<8;i++)rapid=SegmentColors.replace(rapid,i,"FFFFFF",50,false);
  check(rapid.equals("000000000000000000000000000000000000000000000000"));
  check(SegmentColors.rgb("FF0000",0,true).equals("000000"));
  check(SegmentColors.effectiveMask(rapid,"1,1").equals("0,0"));
  check(SegmentColors.effectiveMask(original,"0,0").equals("0,0"));
  check(SegmentColors.effectiveMask(original,"1,1").equals("1,1"));
  check(SegmentColors.effectiveMask("000000000000000000000000"+original.substring(24),"1,1").equals("0,1"));
  check(SegmentColors.effectiveMask(original.substring(0,24)+"000000000000000000000000","1,1").equals("1,0"));
  String positions="FF000000FF000000FF000000112233445566778899AABBCC";
  check(SegmentColors.rotate(positions,0,0).equals(positions));
  check(SegmentColors.rotate(positions,1,0).equals("000000FF000000FF000000FF"+positions.substring(24)));
  check(SegmentColors.rotate(positions,0,1).equals(positions.substring(0,24)+"AABBCC112233445566778899"));
  String rotated=positions;for(int n=0;n<4;n++)rotated=SegmentColors.rotate(rotated,1,1);
  check(rotated.equals(positions));
  for(int left=0;left<4;left++)for(int right=0;right<4;right++){
   String frame=SegmentColors.rotate(positions,left,right);
   check(SegmentColors.rotate(frame,(4-left)%4,(4-right)%4).equals(positions));
   check(SegmentColors.effectiveMask(frame,"1,1").equals("1,1"));
   check(SegmentColors.rotate(rapid,left,right).equals(rapid));
  }
  for(int turns:new int[]{-1,4}){boolean failed=false;try{SegmentColors.rotate(positions,turns,0);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  for(int phase=0;phase<4;phase++){
   String frame=SegmentColors.chase(positions,phase);
   for(int n=0;n<8;n++)check(frame.substring(n*6,n*6+6).equals(n%4==phase?positions.substring(n*6,n*6+6):"000000"));
   check(SegmentColors.chase(rapid,phase).equals(rapid));
   for(int l=0;l<4;l++)for(int r=0;r<4;r++){
    String output=SegmentColors.rotate(frame,l,r);
    for(int ring=0;ring<2;ring++)for(int pos=0;pos<4;pos++){
     int offset=ring==0?l:r,source=ring*4+phase,at=(ring*4+pos)*6;
     check(output.substring(at,at+6).equals(pos==(phase+offset)%4?positions.substring(source*6,source*6+6):"000000"));
    }
   }
  }
  for(int phase:new int[]{-1,4}){boolean failed=false;try{SegmentColors.chase(positions,phase);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  for(int start=0;start<4;start++){
   int cw=start,ccw=start;
   for(int n=1;n<=4;n++){cw=SegmentColors.nextChase(cw,false);ccw=SegmentColors.nextChase(ccw,true);check(cw==(start+n)%4);check(ccw==(start+4-n)%4);}
   check(cw==start&&ccw==start);
   check(SegmentColors.nextChase(SegmentColors.nextChase(start,false),true)==start);
  }
  for(int phase:new int[]{-1,4}){boolean failed=false;try{SegmentColors.nextChase(phase,true);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  for(int l=-1;l<4;l++)for(int r=-1;r<4;r++){
   String frame=SegmentColors.chase(positions,l,r);
   for(int n=0;n<8;n++){int phase=n<4?l:r;check(frame.substring(n*6,n*6+6).equals(phase<0||phase==n%4?positions.substring(n*6,n*6+6):"000000"));}
  }
  int l=0,r=0;for(int n=0;n<4;n++){check(l==n&&r==(4-n)%4);String frame=SegmentColors.chase(positions,l,r);check(frame.length()==48);l=SegmentColors.nextChase(l,false);r=SegmentColors.nextChase(r,true);}
  for(int phase:new int[]{-2,4}){boolean failed=false;try{SegmentColors.chase(positions,phase,-1);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  String full=String.join("","FF0000","00FF00","0000FF","7F007F","111111","222222","333333","444444");
  for(int phase=0;phase<12;phase++){
   check(SegmentColors.animate(full,1,-1,phase,0).equals(SegmentColors.rotate(full,phase%4,0)));
   check(SegmentColors.animate(full,-1,1,0,phase).equals(SegmentColors.rotate(full,0,phase%4)));
   String chase=SegmentColors.animate(full,0,-1,phase,0);
   for(int pos=0;pos<4;pos++)check(chase.substring(pos*6,pos*6+6).equals(pos==phase%4?full.substring(pos*6,pos*6+6):"000000"));
   check(chase.substring(24).equals(full.substring(24)));
   check(SegmentColors.animate(rapid,1,0,phase,phase).equals(rapid));
  }
  String disabled="000000"+full.substring(6,36)+"000000"+full.substring(42);
  for(int phase=0;phase<12;phase++){
   String frame=SegmentColors.animate(disabled,1,1,phase,phase);
   check(frame.substring(0,6).equals("000000")&&frame.substring(36,42).equals("000000"));
   for(int ring=0;ring<2;ring++){
    java.util.ArrayList<String> before=new java.util.ArrayList<>(),after=new java.util.ArrayList<>();
    for(int pos=0;pos<4;pos++){int at=(ring*4+pos)*6;before.add(disabled.substring(at,at+6));after.add(frame.substring(at,at+6));}
    java.util.Collections.sort(before);java.util.Collections.sort(after);check(before.equals(after));
   }
  }
  for(int lm=-1;lm<2;lm++)for(int rm=-1;rm<2;rm++)for(int lp=0;lp<12;lp++)for(int rp=0;rp<12;rp++){
   String combined=SegmentColors.animate(full,lm,rm,lp,rp);
   check(combined.substring(0,24).equals(SegmentColors.animate(full,lm,-1,lp,0).substring(0,24)));
   check(combined.substring(24).equals(SegmentColors.animate(full,-1,rm,0,rp).substring(24)));
  }
  int cw=0,ccw=0;for(int n=0;n<12;n++){check(cw==n&&ccw==(12-n)%12);cw=SegmentColors.nextEffect(cw,false);ccw=SegmentColors.nextEffect(ccw,true);}check(cw==0&&ccw==0);
  for(int phase:new int[]{-1,12}){boolean failed=false;try{SegmentColors.nextEffect(phase,false);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  for(boolean reverse:new boolean[]{false,true})for(int phase=0;phase<12;phase++)for(int fade=0;fade<4;fade++){
   String frame=SegmentColors.animateSoft(full,0,1,phase,phase,reverse,!reverse,fade);
   int head=phase%4,tail=(head+(reverse?1:3))%4;
   for(int pos=0;pos<4;pos++){String color=full.substring(pos*6,pos*6+6);String expected=pos==head?color:pos==tail?SegmentColors.rgb(color,50*(3-fade)/3,true):"000000";check(frame.substring(pos*6,pos*6+6).equals(expected));}
   check(frame.substring(24).equals(SegmentColors.animate(full,-1,1,0,phase).substring(24)));
   String masked=SegmentColors.animateSoft(disabled,0,0,phase,phase,reverse,!reverse,fade);
   check(masked.substring(0,6).equals("000000")&&masked.substring(36,42).equals("000000"));
   check(SegmentColors.animateSoft(rapid,0,0,phase,phase,reverse,!reverse,fade).equals(rapid));
  }
  for(int fade=0;fade<4;fade++){
   check(SegmentColors.animateSoft(full,-1,-1,0,0,false,true,fade).equals(full));
   check(SegmentColors.animateSoft(full,1,1,1,2,false,true,fade).equals(SegmentColors.animate(full,1,1,1,2)));
  }
  String dim=String.join("","804020","804020","804020","804020","804020","804020","804020","804020");
  check(SegmentColors.animateSoft(dim,0,-1,1,0,false,false,0).startsWith("402010804020"));
  for(int fade:new int[]{-1,4}){boolean failed=false;try{SegmentColors.animateSoft(full,0,0,0,0,false,false,fade);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  String[] same={"FF0000","ff0000","FF0000","FF0000"},different={"FF0000","00FF00","FF0000","FF0000"};int[] levels={100,50,10,75};boolean[] all={true,true,true,true};
  check(!SegmentColors.multipleColors(same,levels,all));check(SegmentColors.multipleColors(different,levels,all));
  check(!SegmentColors.multipleColors(different,new int[]{100,0,10,75},all));check(!SegmentColors.multipleColors(different,levels,new boolean[]{true,false,true,true}));
  for(int phase=0;phase<12;phase++)for(int fade=0;fade<4;fade++)for(boolean rev:new boolean[]{false,true}){String frame=SegmentColors.animateSoft(full,0,0,phase,phase,rev,!rev,fade);for(int ring=0;ring<2;ring++){int lit=0;for(int pos=0;pos<4;pos++)if(!frame.substring((ring*4+pos)*6,(ring*4+pos+1)*6).equals("000000"))lit++;check(lit<=2);}}
  for(int index:new int[]{-1,8}){boolean failed=false;try{SegmentColors.replace(original,index,"FFFFFF",50,true);}catch(IllegalArgumentException e){failed=true;}check(failed);}
  System.out.println("PASS segment policy: fading chase in both directions, proportional trail brightness, full multicolor rotation, independent effects, fixed disabled positions and phase cycles");
 }
}
