package dev.odin.controls;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Presentation only. Profile identity and apply/ownership policy stay with the caller. */
final class ProfileGrid extends ScrollView {
 interface Selection { void select(String name); }
 private final LinearLayout rows;
 private final ArrayList<String> names=new ArrayList<>();
 private final ArrayList<RadioButton> cells=new ArrayList<>();
 private final boolean light;
 private final int accent;
 private final Selection selection;
 private String active="";
 private int columns=3;
 private int viewportLimit=Integer.MAX_VALUE;

 ProfileGrid(Context context,boolean light,int accent,Selection selection){
  super(context);this.light=light;this.accent=accent;this.selection=selection;
  setContentDescription("Profile grid");setFillViewport(false);
  rows=new LinearLayout(context);rows.setOrientation(LinearLayout.VERTICAL);
  addView(rows,new ScrollView.LayoutParams(-1,-2));
 }
 void setProfiles(List<String> values,String selected){
  if(!names.equals(values)){names.clear();names.addAll(values);rebuild();}
  setSelection(selected);
 }
 void setSelection(String selected){
  active=selected==null?"":selected;
  for(int i=0;i<cells.size();i++)cells.get(i).setChecked(names.get(i).equals(active));
 }
 @Override public void setEnabled(boolean enabled){
  super.setEnabled(enabled);
  // Leave the scroll container usable while an asynchronous apply is in flight.
  for(RadioButton cell:cells)cell.setEnabled(enabled);
 }
 void setViewportLimit(int pixels){viewportLimit=Math.max(0,pixels);}
 @Override protected void onMeasure(int widthSpec,int heightSpec){
  int width=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
  float density=getResources().getDisplayMetrics().density;
  int next=ProfileGridLayout.columns(Math.round(width/density),getResources().getConfiguration().fontScale);
  if(next!=columns){columns=next;rebuild();}
  int mode=MeasureSpec.getMode(heightSpec);
  int height=mode==MeasureSpec.UNSPECIFIED?viewportLimit:Math.min(viewportLimit,MeasureSpec.getSize(heightSpec));
  super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(height,mode==MeasureSpec.EXACTLY?mode:MeasureSpec.AT_MOST));
 }
 private void rebuild(){
  rows.removeAllViews();cells.clear();
  if(names.isEmpty()){
   TextView empty=new TextView(getContext());empty.setText("No saved profiles");empty.setTextColor(RavenVisual.text(light));empty.setPadding(0,dp(12),0,dp(12));rows.addView(empty);return;
  }
  for(int start=0;start<names.size();start+=columns){
   LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.TOP);
   LinearLayout.LayoutParams rowSize=new LinearLayout.LayoutParams(-1,-2);rowSize.bottomMargin=dp(8);rows.addView(row,rowSize);
   for(int column=0;column<columns;column++){
    int index=start+column;View cell;
    if(index<names.size()){
     final String name=names.get(index);RadioButton button=new RadioButton(getContext());
     button.setText(ProfileActions.displayName(name));button.setContentDescription(ProfileActions.displayName(name));
     button.setTextColor(RavenVisual.text(light));button.setTextSize(14);button.setMaxLines(2);button.setEllipsize(TextUtils.TruncateAt.END);
     button.setGravity(Gravity.CENTER_VERTICAL);button.setMinHeight(dp(64));button.setMinimumWidth(0);
     button.setPadding(dp(8),dp(4),dp(8),dp(4));button.setCompoundDrawablePadding(dp(4));
     int mark=AppearanceColors.readable(accent,RavenVisual.secondary(light));
     button.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{mark,light?0xff586171:0xffA9B0BC}));
     GradientDrawable background=new GradientDrawable();background.setColor(RavenVisual.secondary(light));background.setCornerRadius(dp(8));button.setBackground(background);
     button.setChecked(name.equals(active));button.setEnabled(isEnabled());
     button.setOnClickListener(v->{if(isEnabled())selection.select(name);});cells.add(button);cell=button;
    }else cell=new View(getContext());
    LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-1,1);if(column>0)size.setMarginStart(dp(8));row.addView(cell,size);
   }
  }
 }
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
