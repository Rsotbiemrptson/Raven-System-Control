package dev.odin.controls;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.widget.Switch;

/** December 12 family surface roles; no hardware or profile policy. */
final class RavenVisual {
 private RavenVisual(){}
 static int page(boolean light){return light?0xffF5F5F8:0xff131519;}
 static int surface(boolean light){return light?0xffE9EAF0:0xff1F2228;}
 static int secondary(boolean light){return light?0xffFFFFFF:0xff272B32;}
 static int text(boolean light){return light?0xff20232B:0xffF1F2F6;}
 static GradientDrawable popup(Context c,boolean light,int accent){GradientDrawable b=new GradientDrawable();b.setColor(surface(light));float d=c.getResources().getDisplayMetrics().density;b.setCornerRadius(22*d);b.setStroke(Math.max(1,Math.round(d)),accent);return b;}
 static void toggle(Switch view,boolean light,int accent){view.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{accent,secondary(light)}));view.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{AppearanceColors.readable(accent,surface(light)),light?0xff586171:0xffA9B0BC}));view.setSplitTrack(false);}
}
