package dev.odin.controls;
import android.content.Context;import android.graphics.*;import android.view.*;

/** Draft-only curve editor. Hardware and protected stock references are never changed here. */
final class FanGraph extends View {
 interface Changed{void set(String points);} Changed changed;
 private int[][] points;private final Paint paint=new Paint(3);private final int accent,text,grid;private final boolean extended;
 private int selected=-1,minTemp=30,maxTemp=80,minSpeed,maxSpeed;private boolean enabled=true,reference=false,stockScale=false,dragging;
 private float downX,downY;
 private final Runnable insertHold=()->{if(!enabled||reference||dragging)return;addPoint(downX,downY);};
 FanGraph(Context c,String curve,int accent,int text,int grid){this(c,curve,accent,text,grid,false);}
 FanGraph(Context c,String curve,int accent,int text,int grid,boolean extended){super(c);points=CurvePoints.parse(curve,true);this.accent=accent;this.text=text;this.grid=grid;this.extended=extended;setFocusable(true);range();describe();}
 private void range(){minSpeed=stockScale?0:extended?10:50;maxSpeed=stockScale||extended?100:70;}
 void setCurve(String data){removeCallbacks(insertHold);points=CurvePoints.parse(data,true);reference=false;stockScale=false;selected=-1;minTemp=30;maxTemp=80;range();describe();invalidate();}
 void reference(int[][] data){points=data;reference=true;stockScale=true;selected=-1;minTemp=data[0][0]<30?0:30;maxTemp=Math.max(80,((data[data.length-1][0]+9)/10)*10);range();describe();invalidate();}
 void manual(int speed){points=new int[][]{{35,speed},{78,speed}};reference=true;stockScale=false;selected=-1;minTemp=30;maxTemp=80;range();describe();invalidate();}
 float dp(float n){return n*getResources().getDisplayMetrics().density;}
 float bottom(){return getHeight()-dp(stockScale?30:56);}
 float x(int t){return dp(40)+(getWidth()-dp(58))*(t-minTemp)/(float)(maxTemp-minTemp);}
 float y(int speed){if(!stockScale&&speed==0)return getHeight()-dp(34);return bottom()-(bottom()-dp(24))*(Math.max(minSpeed,Math.min(maxSpeed,speed))-minSpeed)/(float)(maxSpeed-minSpeed);}
 int temperature(float px){return Math.max(35,Math.min(78,Math.round(minTemp+(px-dp(40))*(maxTemp-minTemp)/(getWidth()-dp(58)))));}
 int speed(float py){if(!stockScale&&py>bottom()+dp(10))return 0;return Math.max(minSpeed,Math.min(maxSpeed,Math.round(minSpeed+(bottom()-py)*(maxSpeed-minSpeed)/(bottom()-dp(24)))));}
 void active(boolean on){enabled=on;if(!on)removeCallbacks(insertHold);setAlpha(on?1:.35f);invalidate();}
 void describe(){setContentDescription((reference?"Fan output reference. ":"Fan curve. Drag points, or hold to add a point. Off or "+minSpeed+"–"+maxSpeed+" percent. ")+CurvePoints.encode(points));}
 private void gridLine(Canvas c,int speed,String label){paint.setColor(grid);paint.setStrokeWidth(dp(1));c.drawLine(x(minTemp),y(speed),x(maxTemp),y(speed),paint);paint.setColor(text);paint.setTextAlign(Paint.Align.RIGHT);c.drawText(label,dp(34),y(speed)+dp(3),paint);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);paint.setTextSize(dp(10));
  int step=stockScale||extended?10:5;for(int s=minSpeed;s<=maxSpeed;s+=step)gridLine(c,s,s+"%");if(!stockScale)gridLine(c,0,"0%");
  for(int t=minTemp;t<=maxTemp;t+=maxTemp>80?20:10){paint.setColor(grid);c.drawLine(x(t),y(stockScale?minSpeed:0),x(t),y(maxSpeed),paint);paint.setColor(text);paint.setTextAlign(Paint.Align.CENTER);c.drawText(t+"°C",x(t),getHeight()-dp(10),paint);}
  Path line=new Path();line.moveTo(x(minTemp),y(points[0][1]));for(int i=0;i<points.length;i++){int[] p=points[i];if(!reference&&(i==0||points[i-1][1]==0)&&p[1]>0)line.lineTo(x(p[0]),y(0));line.lineTo(x(p[0]),y(p[1]));}line.lineTo(x(maxTemp),y(points[points.length-1][1]));
  Path fill=new Path(line);fill.lineTo(x(maxTemp),y(stockScale?minSpeed:0));fill.lineTo(x(minTemp),y(stockScale?minSpeed:0));fill.close();paint.setColor(accent);paint.setAlpha(35);paint.setStyle(Paint.Style.FILL);c.drawPath(fill,paint);paint.setAlpha(255);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));c.drawPath(line,paint);paint.setStyle(Paint.Style.FILL);
  for(int i=0;i<points.length;i++)c.drawCircle(x(points[i][0]),y(points[i][1]),dp(i==selected?7:5),paint);
  if(selected>=0){paint.setColor(text);paint.setTextAlign(Paint.Align.LEFT);c.drawText(points[selected][0]+"°C · "+(points[selected][1]==0?"Off":points[selected][1]+"%"),dp(42),dp(14),paint);}
 }
 private void publish(){describe();invalidate();if(changed!=null)changed.set(CurvePoints.encode(points));}
 int pointCount(){return points.length;}
 boolean canAddPoint(){return enabled&&!reference&&points.length<8;}
 void addPoint(){
  if(!canAddPoint())return;
  try{
   int[][] previous=points;points=CurvePoints.parse(CurvePoints.addPoint(CurvePoints.encode(points),extended),extended);
   for(int i=0;i<points.length;i++){boolean existing=false;for(int[] old:previous)if(old[0]==points[i][0])existing=true;if(!existing){selected=i;break;}}
   publish();announceForAccessibility("Point added. "+points[selected][0]+" degrees, "+points[selected][1]+" percent. Drag to adjust.");
  }catch(IllegalArgumentException e){announceForAccessibility(e.getMessage());android.widget.Toast.makeText(getContext(),e.getMessage(),android.widget.Toast.LENGTH_SHORT).show();}
 }
 void addPoint(float px,float py){if(!enabled||reference)return;try{int t=temperature(px);points=CurvePoints.parse(CurvePoints.insert(CurvePoints.encode(points),t,speed(py),extended),extended);for(int n=0;n<points.length;n++)if(points[n][0]==t)selected=n;dragging=true;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);publish();}catch(IllegalArgumentException e){announceForAccessibility(e.getMessage());android.widget.Toast.makeText(getContext(),e.getMessage(),android.widget.Toast.LENGTH_SHORT).show();}}
 void move(int t,int speed){if(selected<0||reference)return;int i=selected;t=Math.max(i==0?35:points[i-1][0]+1,Math.min(i==points.length-1?78:points[i+1][0]-1,t));speed=speed==0?0:Math.max(minSpeed,Math.min(maxSpeed,speed));speed=Math.max(i==0?0:points[i-1][1],Math.min(i==points.length-1?maxSpeed:points[i+1][1],speed));if(i==points.length-1)speed=Math.max(minSpeed,speed);points[i][0]=t;points[i][1]=speed;publish();}
 @Override public boolean onTouchEvent(MotionEvent e){if(!enabled||reference)return false;int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){removeCallbacks(insertHold);downX=e.getX();downY=e.getY();float nearest=dp(22)*dp(22);selected=-1;for(int i=0;i<points.length;i++){float dx=x(points[i][0])-downX,dy=y(points[i][1])-downY;float distance=dx*dx+dy*dy;if(distance<nearest){nearest=distance;selected=i;}}dragging=selected>=0;if(dragging)getParent().requestDisallowInterceptTouchEvent(true);else if(downX>=x(minTemp)&&downX<=x(maxTemp)&&downY>=dp(20)&&downY<=y(0)+dp(10))postDelayed(insertHold,ViewConfiguration.getLongPressTimeout());invalidate();return true;}
  if(action==MotionEvent.ACTION_MOVE){if(dragging)move(temperature(e.getX()),speed(e.getY()));else if(Math.hypot(e.getX()-downX,e.getY()-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop())removeCallbacks(insertHold);return true;}
  if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){removeCallbacks(insertHold);if(action==MotionEvent.ACTION_UP){if(dragging)move(temperature(e.getX()),speed(e.getY()));performClick();}dragging=false;getParent().requestDisallowInterceptTouchEvent(false);return true;}return true;}
 @Override protected void onDetachedFromWindow(){removeCallbacks(insertHold);super.onDetachedFromWindow();}
 @Override public boolean performClick(){super.performClick();return true;}
 @Override public boolean onKeyDown(int key,android.view.KeyEvent e){if(!enabled||reference)return false;if(selected<0)selected=0;if(key==KeyEvent.KEYCODE_DPAD_CENTER){selected=(selected+1)%points.length;invalidate();return true;}if(key>=19&&key<=22){int s=points[selected][1];move(points[selected][0]+(key==21?-1:key==22?1:0),key==19&&s==0?minSpeed:key==20&&s==minSpeed?0:s+(key==19?1:key==20?-1:0));return true;}return super.onKeyDown(key,e);}
}
