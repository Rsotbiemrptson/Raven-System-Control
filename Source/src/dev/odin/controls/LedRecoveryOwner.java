package dev.odin.controls;
/** A recovery cannot take ownership from unrelated later lighting changes. */
final class LedRecoveryOwner {
 static boolean exact(String signature,String frame,String name,String savedSignature,String savedFrame,String savedName){
  return !savedSignature.isEmpty()&&signature.equals(savedSignature)&&frame.equals(savedFrame)&&name.equals(savedName);
 }
 static boolean partial(String[] live,String[] previous,String[] target,String frame,String oldFrame,String targetFrame,String name,String oldName,String targetName){
  if(live.length!=previous.length||live.length!=target.length)return false;
  for(int n=0;n<live.length;n++)if(!live[n].equals(previous[n])&&!live[n].equals(target[n]))return false;
  return (frame.equals(oldFrame)||frame.equals(targetFrame)||frame.isEmpty())&&(name.equals(oldName)||name.equals(targetName)||name.equals("System LEDs"));
 }
}
