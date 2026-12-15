package dev.local.linkchoice;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.Point;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.lang.reflect.Member;
import java.util.WeakHashMap;


final class LinkHook {
    private WeakReference<Activity> touched = new WeakReference<>(null);
    private long touchedAt;
    private long lastDown;
    private Point point;
    private final ThreadLocal<Intent> replaying = new ThreadLocal<>();
    private Uri internalUrl;
    private long internalUntil;
    private boolean resumingSpan;
    private boolean loggedMatch;
    private QqWebWarmup qqWarmup;
    private HostRuleSync rules;
    private final WeakHashMap<View, WeakReference<Activity>> qqWindows = new WeakHashMap<>();

    void install(String pkg,String process) {
        if(MiuiSuggestion.PACKAGE.equals(pkg)){
            if(android.os.Build.VERSION.SDK_INT>=34 && process.equals(pkg+":aibubble"))MiuiSuggestion.install();
            return;
        }
        if ("android".equals(pkg)
                || BrowserActivity.PACKAGE.equals(pkg)) return;
        if (WebRoute.WECHAT.equals(pkg) && !WebRoute.WECHAT.equals(process)
                && !process.startsWith(WebRoute.WECHAT + ":tools")) return;
        Hooks.log("LinkChoice: loaded " + process);
        if (WebRoute.QQ.equals(pkg) && WebRoute.QQ.equals(process)) qqWarmup = new QqWebWarmup();
        LinkSpans spans = new LinkSpans(this);
        Hooks.findAndHookMethod(Application.class, "attach", Context.class, new Hooks.Callback() {
            @Override protected void after(Hooks.Call call) {
                Context host = (Context) call.args[0];
                rules = new HostRuleSync();
                LiveScope.listen(host);
                try { CopyJump.install((Application)call.thisObject); }
                catch (RuntimeException | LinkageError unsupported) { Hooks.log("Copy hook unavailable"); }
                spans.install(host.getPackageName(), host.getClassLoader());
                if (WebRoute.TELEGRAM.equals(host.getPackageName())) TelegramLinks.install(host, LinkHook.this);
            }
        });
        spans.watchTextClicks();
        ExactTextTap textTap=new ExactTextTap();
        if (BrowserPage.supports(pkg)) new BrowserPage(pkg).install(this);
        if (WebRoute.QQ.equals(pkg)) {
            QqWebTap webTap=new QqWebTap();
            // Channel pages may handle the event without calling Activity.dispatchTouchEvent.
            try {
                Hooks.findAndHookMethod("com.android.internal.policy.DecorView", null,
                        "dispatchTouchEvent", MotionEvent.class, new Hooks.Callback() {
                    @Override protected void before(Hooks.Call call) throws Throwable {
                        LinkAnchor.record((View) call.thisObject, (MotionEvent) call.args[0]);
                        WeakReference<Activity> window = qqWindows.get(call.thisObject);
                        Activity a = window == null ? null : window.get();
                        if (a == null) return;
                        MotionEvent event=(MotionEvent)call.args[0];
                        trackTouch(a,event);
                        if(webTap.handle(a,event,LinkHook.this)){
                            MotionEvent cancel=MotionEvent.obtain(event);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            try { Hooks.invokeOriginalMethod(call.method,call.thisObject,new Object[]{cancel}); }
                            finally { cancel.recycle(); }
                            call.setResult(true);
                        }
                    }
                });
            } catch (NoSuchMethodError | Hooks.MissingType ignored) { }
        }
        Hooks.findAndHookMethod(Activity.class, "dispatchTouchEvent", MotionEvent.class,
                new Hooks.Callback() {
                    @Override protected void before(Hooks.Call call) throws Throwable {
                        Activity activity=(Activity)call.thisObject;
                        MotionEvent event=(MotionEvent)call.args[0];
                        trackTouch(activity,event);
                        if (textTap.handle(activity,event)) {
                            MotionEvent cancel=MotionEvent.obtain(event);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            try { Hooks.invokeOriginalMethod(call.method,activity,new Object[]{cancel}); }
                            finally { cancel.recycle(); }
                            call.setResult(true);
                        }
                    }
                });

        Hooks.findAndHookMethod(Activity.class, "startActivityForResult", Intent.class,
                int.class, Bundle.class, intercept(0, 1));
        // Android's platform Fragment overload preserves its "who" routing token.
        try {
            Hooks.findAndHookMethod(Activity.class, "startActivityForResult", String.class,
                    Intent.class, int.class, Bundle.class, intercept(1, 2));
        } catch (NoSuchMethodError ignored) { }
        try {
            Hooks.findAndHookMethod("android.app.ContextImpl", null, "startActivity",
                    Intent.class, Bundle.class, intercept(0, -1));
        } catch (NoSuchMethodError | Hooks.MissingType ignored) { }
    }

    private void match(String route) {
        if (!loggedMatch) {
            loggedMatch = true;
            Hooks.log("LinkChoice: menu " + route);
        }
    }

    Point recentTap() {
        return SystemClock.uptimeMillis() - touchedAt < 3500 ? point : null;
    }

    Point tapFor(Activity activity, View sender) {
        if (activity == null) return null;
        Point windowTap = LinkAnchor.recent(sender != null ? sender : activity.getWindow().getDecorView());
        return windowTap != null ? windowTap : touched.get() == activity ? recentTap() : null;
    }

    Activity lastTouchedActivity() { return touched.get(); }
    long lastDownTime() { return lastDown; }

    private void trackTouch(Activity a, MotionEvent e) {
        int action = e.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_UP) return;
        if (action == MotionEvent.ACTION_DOWN && (lastDown != e.getDownTime() || touched.get() != a)) {
            if (rules != null) rules.refresh();
            BrowserPage.clearQqInternal(a);
            lastDown = e.getDownTime();
            internalUrl = null;
            LinkMenu.onTouchDown(a, lastDown);
        }
        if (touched.get() != a) touched = new WeakReference<>(a);
        touchedAt = e.getEventTime();
        point = new Point((int) e.getRawX(), (int) e.getRawY());
    }

    boolean resuming(Intent target){
        return target==replaying.get() || alreadyChoseInternal(target);
    }

    boolean freshBrowserTap(Activity a){
        return a!=null && touched.get()==a && QqWebTap.browser(a)
                && SystemClock.uptimeMillis()-lastDown<1000;
    }

    boolean wechatChatTap(Activity a) {
        return a != null && a == touched.get() && recentTap() != null && WebRoute.wechatLinkSource(a.getComponentName());
    }

    void afterResume(Activity activity) {
        if (rules != null) rules.refresh();
        if (WebRoute.QQ.equals(activity.getPackageName()) && activity.getWindow() != null)
            qqWindows.put(activity.getWindow().getDecorView(), new WeakReference<>(activity));
        if (WebRoute.WECHAT.equals(activity.getPackageName())) {
            touched.clear();
            point = null;
        }
    }

    boolean alreadyChoseInternal(Intent target) {
        return resumingSpan || internalUrl != null && SystemClock.uptimeMillis() <= internalUntil
                && target.getComponent() != null
                && internalUrl.equals(WebRoute.read(target.getComponent().getPackageName(), target));
    }

    boolean continuing(Uri url) {
        return resumingSpan || url.equals(internalUrl) && SystemClock.uptimeMillis() <= internalUntil;
    }

    boolean chooseSpan(View view, Uri url, Runnable internal) {
        return chooseSpan(view, url, null, internal);
    }

    boolean chooseSpan(View view, Uri url, Object clickedSpan, Runnable internal) {
        if (resumingSpan || url == null || Looper.myLooper() != Looper.getMainLooper()) return false;
        if (WebRoute.keepInApp(view.getContext().getPackageName(), url)) return false;
        Context ctx = view.getContext();
        while (!(ctx instanceof Activity) && ctx instanceof ContextWrapper) {
            Context next = ((ContextWrapper) ctx).getBaseContext();
            if (next == null || next == ctx) break;
            ctx = next;
        }
        Activity activity = ctx instanceof Activity ? (Activity) ctx : touched.get();
        if (activity == null || !view.isAttachedToWindow() || WebRoute.qqMailPage(activity.getComponentName())) return false;
        if (WebRoute.WECHAT.equals(activity.getPackageName())
                && !WebRoute.wechatLinkSource(activity.getComponentName())) return false;
        Point anchor = tapFor(activity, view);
        boolean shown = LinkMenu.show(activity, view, anchor, url, clickedSpan, choice -> {
            try {
                if (choice == LinkMenu.Choice.EXTERNAL) {
                    BrowserActivity.openDefault(activity, url);
                } else if (choice == LinkMenu.Choice.INTERNAL) {
                    BrowserPage.rememberQqInternal(activity);
                    internalUrl = url;
                    internalUntil = SystemClock.uptimeMillis() + 3500;
                    resumingSpan = true;
                    try { internal.run(); } finally { resumingSpan = false; }
                }
            } catch (RuntimeException error) {
                Toast.makeText(activity, RuleBook.t("打开失败，请重新点按链接。","Could not open. Tap the link to try again."), Toast.LENGTH_SHORT).show();
                Hooks.log("LinkChoice: click failed (" + error.getClass().getSimpleName() + ")");
            }
        });
        if (shown) {
            match("span");
            if (qqWarmup != null) qqWarmup.prepare(activity);
        }
        return shown;
    }

    private Hooks.Callback intercept(final int intentIndex, final int requestIndex) {
        return new Hooks.Callback(Hooks.Callback.PRIORITY_HIGHEST) {
            @Override protected void before(Hooks.Call call) {
                if (Looper.myLooper() != Looper.getMainLooper()) return;
                Intent original = (Intent) call.args[intentIndex];
                if (original == null || original == replaying.get() || resumingSpan) return;
                Context context = (Context) call.thisObject;
                boolean recentTouch = recentTap()!=null;
                // Programmatic navigation (startup, login callbacks, automatic refresh)
                // is not a user link tap. Keep the host's original result flow intact.
                if (!recentTouch) return;
                Activity activity = context instanceof Activity ? (Activity) context
                        : touched.get();
                if (activity == null || BrowserPage.delegate(activity) || WebRoute.qqMailPage(activity.getComponentName())) return;

                try {
                    if (WebRoute.WECHAT.equals(context.getPackageName()) && (!wechatChatTap(activity)
                            || !BrowserPage.wechatBrowser(original.getComponent())
                            || requestIndex >= 0 && (int) call.args[requestIndex] >= 0)) return;
                    if (WebRoute.QQ.equals(context.getPackageName())) {
                        if (WebRoute.qqForward(activity.getIntent()) && !freshBrowserTap(activity) || WebRoute.qqMailPage(original.getComponent())
                                || original.hasExtra("isQQMail") && WebRoute.qqInternalIntent(original)) return;
                        if(freshBrowserTap(activity) && !alreadyChoseInternal(original)
                                && original.getComponent()!=null && WebRoute.QQ.equals(original.getComponent().getPackageName()))
                            original.removeExtra(BrowserPage.INTERNAL);
                        BrowserPage.markQqLaunch(activity, original);
                    }
                    if (BrowserPage.supports(context.getPackageName()) && original.getBooleanExtra(BrowserPage.INTERNAL, false)) return;
                    Uri url = WebRoute.read(context.getPackageName(), original);
                    if (url == null || WebRoute.keepInApp(context.getPackageName(), url)) return;
                    if (url.equals(internalUrl) && SystemClock.uptimeMillis() <= internalUntil) {
                        if (BrowserPage.supports(context.getPackageName())) original.putExtra(BrowserPage.INTERNAL, true);
                        internalUrl = null;
                        return;
                    }
                    Point position = tapFor(activity, null);
                    Member method = call.method;
                    Object[] args = call.args.clone();
                    Intent resumed = new Intent(original);
                    String data = original.getDataString();
                    if (Intent.ACTION_VIEW.equals(original.getAction()) && WebRoute.bareAddress(context.getPackageName(), data))
                        resumed.setDataAndType(url, original.getType());
                    args[intentIndex] = resumed;
                    if (LinkMenu.show(activity, position, url, choice -> {
                        boolean wantsResult = requestIndex >= 0 && (int) args[requestIndex] >= 0;
                        if (choice == LinkMenu.Choice.INTERNAL && BrowserPage.supports(context.getPackageName())) {
                            ((Intent) args[intentIndex]).putExtra(BrowserPage.INTERNAL, true);
                        }
                        if (choice == LinkMenu.Choice.CANCEL || choice == LinkMenu.Choice.COPY || choice == LinkMenu.Choice.APP) {
                            if (wantsResult) returnCanceled(activity, intentIndex == 0 ? null : (String) args[0],
                                    (int) args[requestIndex]);
                            return;
                        }
                        if (choice == LinkMenu.Choice.EXTERNAL && !wantsResult && WebRoute.QQ.equals(context.getPackageName())) {
                            try { BrowserActivity.openDefault(activity, url); }
                            catch (RuntimeException failed) { Toast.makeText(activity, RuleBook.t("无法启动默认浏览器","Could not open the default browser"), Toast.LENGTH_SHORT).show(); }
                            return;
                        }
                        if (choice == LinkMenu.Choice.EXTERNAL) {
                            Intent relay = BrowserActivity.defaultBrowser(context, url);
                            if (!(context instanceof Activity)) relay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            args[intentIndex] = relay;
                        }
                        replaying.set((Intent) args[intentIndex]);
                        try {
                            // Resume the exact overload with its original options and result routing.
                            Hooks.invokeOriginalMethod(method, context, args);
                        } catch (Throwable failure) {
                            Toast.makeText(activity, RuleBook.t("打开失败，请重新点按链接。","Could not open. Tap the link to try again."), Toast.LENGTH_SHORT).show();
                            Hooks.log("LinkChoice: launch failed (" + failure.getClass().getSimpleName() + ")");
                        } finally {
                            replaying.remove();
                        }
                    })) {
                        match("activity");
                        if (qqWarmup != null) qqWarmup.prepare(activity);
                        call.setResult(null);
                    }
                } catch (RuntimeException ignored) {
                    // OEM windows and unparcelable host extras must leave the original call intact.
                }
            }
        };
    }

    private static void returnCanceled(Activity activity, String who, int requestCode) {
        try {
            if (who != null) {
                // Keep the platform fragment's result routing without starting an Activity.
                Hooks.callMethod(activity, "dispatchActivityResult",
                        new Class<?>[]{String.class, int.class, int.class, Intent.class, String.class},
                        who, requestCode, Activity.RESULT_CANCELED, null, "LinkChoice");
            } else {
                android.app.PendingIntent result = activity.createPendingResult(requestCode, new Intent(),
                        android.app.PendingIntent.FLAG_ONE_SHOT | android.app.PendingIntent.FLAG_IMMUTABLE);
                if (result != null) result.send(Activity.RESULT_CANCELED);
            }
        } catch (RuntimeException | android.app.PendingIntent.CanceledException | LinkageError failure) {
            Hooks.log("LinkChoice: cancellation delivery " + failure.getClass().getSimpleName());
        }
    }
}
