package io.github.lp9258.linkchoice;

import android.app.AppOpsManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.function.Consumer;

/** Snapshot of notification access and verified settings routes for this ROM. */
final class IslandAccess {
    final boolean notifications,channelOpen;
    final Boolean focus,autostart;
    final StartupPage startup;
    final int style;

    private IslandAccess(Context app,int mode) {
        style=mode;
        android.app.NotificationManager nm=app.getSystemService(android.app.NotificationManager.class);
        notifications=nm.areNotificationsEnabled();
        android.app.NotificationChannel channel=nm.getNotificationChannel(IslandReceiver.channel(mode));
        channelOpen=channel==null || channel.getImportance()!=android.app.NotificationManager.IMPORTANCE_NONE;
        focus=RouteOptions.island(mode)?IslandReceiver.supported(app)
                :mode==RouteOptions.LIVE?CopySurface.liveAllowed(app):Boolean.TRUE;
        startup=StartupPage.find(app);
        autostart=startup!=null && CopySurface.miui()?readAutostart(app):null;
    }

    boolean ready(){
        return notifications && channelOpen && Boolean.TRUE.equals(focus) && !Boolean.FALSE.equals(autostart);
    }

    static void check(Context context,int style,Consumer<IslandAccess> result) {
        Context app=context.getApplicationContext();
        new Thread(()->{
            try{
                IslandAccess access=new IslandAccess(app,style);
                IslandReceiver.debug("notifications="+access.notifications+" channel="+access.channelOpen+
                        " focus="+access.focus+" autostart="+access.autostart);
                new Handler(Looper.getMainLooper()).post(()->result.accept(access));
            }catch(RuntimeException unavailable){IslandReceiver.debug("notification settings unavailable");}
        },"LinkChoice notification access").start();
    }

    private static Boolean readAutostart(Context app){
        // MIUI's app op is not guaranteed to be readable on every release.
        // An unavailable check must never be presented as permission granted.
        final int autoStartOp=10008;
        try{
            int mode=(Integer)AppOpsManager.class.getMethod("checkOpNoThrow",
                    int.class,int.class,String.class).invoke(app.getSystemService(AppOpsManager.class),
                    autoStartOp,app.getApplicationInfo().uid,app.getPackageName());
            if(mode==AppOpsManager.MODE_ALLOWED)return true;
            if(mode==AppOpsManager.MODE_IGNORED || mode==AppOpsManager.MODE_ERRORED)return false;
        }catch(ReflectiveOperationException | RuntimeException unavailable){ /* manual check */ }
        return null;
    }
}
