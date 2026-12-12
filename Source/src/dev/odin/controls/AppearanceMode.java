package dev.odin.controls;

import android.content.Context;
import android.content.res.Configuration;

final class AppearanceMode {
 private AppearanceMode(){}
 static String value(Context context){return context.getSharedPreferences("profile",0).getString("appearanceMode","dark");}
 static boolean isLight(Context context){String mode=value(context);return mode.equals("light")||(mode.equals("system")&&(context.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES);}
 static int index(Context context){String mode=value(context);return mode.equals("light")?0:mode.equals("system")?2:1;}
 static String label(Context context){return new String[]{"Light mode","Dark mode","Follow system"}[index(context)];}
}
