package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class TelegramLinks {
    // Telegram draws its chat messages itself and routes taps through this static dispatcher.
    static void install(Context host, LinkHook owner) {
        ClassLoader loader = host.getClassLoader();
        Method route = find(loader, "org.telegram.messenger.browser.Browser", "openUrl",
                "org.telegram.messenger.browser.Browser$Progress");
        if (route == null) {
            try {
                int build = host.getPackageManager().getPackageInfo(host.getPackageName(), 0).versionCode;
                if (build == 74211) route = find(loader, "nx0", "t", "mx0");
                if (build == 74071) route = find(loader, "jx0", "t", "ix0");
                // Distribution splits can have a different build number. Require the full signature.
                if(route==null)route=find(loader,"nx0","t","mx0");
                if(route==null)route=find(loader,"jx0","t","ix0");
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        if (route == null) {
            Hooks.log("LinkChoice: Telegram dispatcher unavailable");
            return;
        }
        Hooks.hookMethod(route, new Hooks.Callback() {
            @Override protected void before(Hooks.Call call) {
                Uri original = (Uri) call.args[1];
                if (original == null || owner.recentTap() == null) return;
                Uri url = WebRoute.webUri(original.toString());
                Activity activity = call.args[0] instanceof Activity ? (Activity) call.args[0]
                        : owner.lastTouchedActivity();
                if (activity == null || activity != owner.lastTouchedActivity() || url == null
                        || WebRoute.keepInApp(WebRoute.TELEGRAM, url) || owner.continuing(url)) return;
                Object[] args = call.args.clone();
                args[1] = url;
                Method target = call.method;
                if (owner.chooseSpan(activity.getWindow().getDecorView(), url, () -> {
                    try { Hooks.invokeOriginalMethod(target, null, args); }
                    catch (Throwable failure) { throw new IllegalStateException(failure); }
                })) call.setResult(null);
            }
        });
    }

    private static Method find(ClassLoader loader, String type, String name, String progress) {
        try {
            Class<?> page = Class.forName(type, false, loader);
            Class<?> progressType = Class.forName(progress, false, loader);
            Method method = page.getDeclaredMethod(name, Context.class, Uri.class, boolean.class,
                    boolean.class, boolean.class, progressType, String.class,
                    boolean.class, boolean.class, boolean.class, boolean.class);
            return Modifier.isStatic(method.getModifiers()) && method.getReturnType() == void.class
                    ? method : null;
        } catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }
}
