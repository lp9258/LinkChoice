package io.github.lp9258.linkchoice;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class ModuleApp extends Application {
    static volatile XposedService service;
    static Runnable onChange;
    static void notifyUi() {
        new Handler(Looper.getMainLooper()).post(()->{ if (onChange!=null) onChange.run(); });
    }
    @Override public void onCreate() {
        super.onCreate();
        if(android.os.Build.VERSION.SDK_INT>=34)IslandReceiver.listen(this);
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override public void onServiceBind(XposedService value) {
                service=value; notifyUi();
            }
            @Override public void onServiceDied(XposedService value) {
                if (service==value) {service=null;notifyUi();}
            }
        });
    }
}
