package io.github.lp9258.linkchoice;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import static io.github.lp9258.linkchoice.RouteOptions.*;

/** Only LinkChoice probes capabilities. Hosts get the resolved style over the
 * existing preferences bridge, without reading ROM settings on each copy. */
enum CopySurface {
    STANDARD_ONLY, XIAOMI, LIVE_UPDATE;

    static boolean miui(){
        return "xiaomi".equalsIgnoreCase(Build.MANUFACTURER) || "xiaomi".equalsIgnoreCase(Build.BRAND)
                || "redmi".equalsIgnoreCase(Build.BRAND) || "poco".equalsIgnoreCase(Build.BRAND);
    }
    static CopySurface detect(Context ctx){
        if(Build.VERSION.SDK_INT>=34 && (miui() || RuleBook.available(ctx,MiuiSuggestion.PACKAGE))){
            try{
                if(Settings.System.getInt(ctx.getContentResolver(),"notification_focus_protocol",0)>=3)
                    return XIAOMI;
            }catch(RuntimeException ignored){ /* use public Android capability below */ }
        }
        if(liveAllowed(ctx)!=null)return LIVE_UPDATE;
        return STANDARD_ONLY;
    }
    // Compile SDK 35. Probe the public Android 16 APIs without raising the
    // minimum SDK or treating a manufacturer's brand as a live-update grant.
    static Boolean liveAllowed(Context ctx){
        if(Build.VERSION.SDK_INT<36)return null;
        try{
            android.app.Notification.class.getField("EXTRA_REQUEST_PROMOTED_ONGOING");
            return (Boolean)NotificationManager.class.getMethod("canPostPromotedNotifications")
                    .invoke(ctx.getSystemService(NotificationManager.class));
        }catch(ReflectiveOperationException | RuntimeException unavailable){return null;}
    }
    static Intent promotionSettings(Context ctx){
        return new Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
                .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.getPackageName());
    }
    int preferred(){
        return this==XIAOMI?NATIVE_ISLAND:this==LIVE_UPDATE?LIVE:NOTIFICATION;
    }
    int resolve(int style){
        if(style==ICON || style==NOTIFICATION)return style;
        return preferred();
    }
    int initial(){
        return this==STANDARD_ONLY?ICON:preferred();
    }
    // Default to a supported system surface. Never replace a saved icon
    // or standard notification choice when a new OS capability appears.
    void prepare(SharedPreferences prefs){
        String stored=prefs.getString(POPUP,STANDARD);
        RouteOptions.Popup prior=new RouteOptions.Popup(stored);
        int selected=prefs.contains(POPUP)?resolve(prior.style):initial();
        String resolved=prior.withStyle(selected);
        if(!stored.equals(resolved))prefs.edit().putString(POPUP,resolved).apply();
    }
}
