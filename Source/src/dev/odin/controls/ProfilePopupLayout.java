package dev.odin.controls;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Caps the whole chooser; only its weighted ProfileGrid scrolls. */
class ProfilePopupLayout extends LinearLayout {
 ProfilePopupLayout(Context context){
  super(context);setOrientation(VERTICAL);float d=getResources().getDisplayMetrics().density;
  setPadding(Math.round(24*d),Math.round(16*d),Math.round(24*d),Math.round(8*d));
 }
 @Override protected void onMeasure(int widthSpec,int heightSpec){
  int max=Math.max(1,getResources().getDisplayMetrics().heightPixels-Math.round(64*getResources().getDisplayMetrics().density));
  int available=MeasureSpec.getMode(heightSpec)==MeasureSpec.UNSPECIFIED?max:Math.min(max,MeasureSpec.getSize(heightSpec));
  // Reserve natural footer/title height before the grid can consume the body.
  // This also protects wrap-content footer rows from being measured at zero.
  int fixed=getPaddingTop()+getPaddingBottom();
  ProfileGrid grid=null;
  for(int i=0;i<getChildCount();i++){
   View child=getChildAt(i);if(child.getVisibility()==GONE)continue;
   if(child instanceof ProfileGrid){grid=(ProfileGrid)child;continue;}
   measureChildWithMargins(child,widthSpec,0,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED),0);
   LinearLayout.LayoutParams size=(LinearLayout.LayoutParams)child.getLayoutParams();
   fixed+=child.getMeasuredHeight()+size.topMargin+size.bottomMargin;
  }
  if(grid!=null)grid.setViewportLimit(available-fixed);
  super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(available,MeasureSpec.AT_MOST));
 }
}
