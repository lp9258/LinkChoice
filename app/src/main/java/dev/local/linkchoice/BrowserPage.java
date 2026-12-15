package dev.local.linkchoice;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Point;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import java.util.WeakHashMap;

/** Offers a choice in a known browser window when the chat didn't expose the link before launch. */
final class BrowserPage {
    static final String INTERNAL = "dev.local.linkchoice.internal";
    private static final String X = "dev.local.linkchoice.tapX", Y = "dev.local.linkchoice.tapY";
    private static final String WECHAT_LINK_TAP = "dev.local.linkchoice.wechatLinkTap";
    private final String host;
    // Only coalesce successive launches from the same screen to the same internal page.
    // Use a transient fingerprint, never keep the address in a field or in logs.
    private java.lang.ref.WeakReference<Activity> lastSource=new java.lang.ref.WeakReference<>(null);
    private long lastInternalAt;
    private int lastPage;
    static boolean qqRepeatCandidate(Uri url){
        if(url==null || !WebRoute.keepInApp(WebRoute.QQ,url))return false;
        String host=url.getHost();
        if(host==null)return false;
        host=host.toLowerCase(java.util.Locale.ROOT);
        for(String own:new String[]{"qun.qq.com","mail.qq.com","exmail.qq.com","mail.foxmail.com"})
            if(host.equals(own)||host.endsWith("."+own))return true;
        return false;
    }
    private boolean duplicate(Activity from,Intent target){
        if(from==null || delegate(from) || browser(from.getComponentName()))return false;
        Uri url=WebRoute.read(host,target);
        if(!qqRepeatCandidate(url))return false;
        long now=SystemClock.uptimeMillis();
        int key=31*target.getComponent().hashCode()+url.hashCode();
        if(from==lastSource.get() && key==lastPage && now-lastInternalAt<1200)return true;
        lastPage=key;lastInternalAt=now;lastSource=new java.lang.ref.WeakReference<>(from);
        return false;
    }
    private final WeakHashMap<Activity, Intent> scheduled = new WeakHashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private static final String DELEGATE = WebRoute.QQ + ".activity.QQBrowserDelegationActivity";
    private static final int QQ_INTERNAL_CHOICE = 0x6c430103;
    private final ThreadLocal<Intent> creatingDelegate = new ThreadLocal<>();

    BrowserPage(String host) { this.host = host; }

    static boolean supports(String pkg) { return WebRoute.QQ.equals(pkg) || WebRoute.WECHAT.equals(pkg); }

    static boolean delegate(Activity a) {
        return a != null && DELEGATE.equals(a.getComponentName().getClassName());
    }

    static void rememberQqInternal(Activity chat) {
        if (WebRoute.QQ.equals(chat.getPackageName()))
            chat.getWindow().getDecorView().setTag(QQ_INTERNAL_CHOICE, SystemClock.uptimeMillis() + 6000);
    }

    static void clearQqInternal(Activity chat) {
        if (WebRoute.QQ.equals(chat.getPackageName()))
            chat.getWindow().getDecorView().setTag(QQ_INTERNAL_CHOICE, null);
    }

    // QQ may add a scheme, wrap the address or pass it only to the destination process.
    // Bind the decision to one chat gesture and the next known QQ browser launch.
    static void markQqLaunch(Activity chat, Intent target) {
        ComponentName to = target.getComponent();
        if (chat == null || to == null || !WebRoute.QQ.equals(to.getPackageName())
                || !WebRoute.QQ.equals(chat.getPackageName())) return;
        String type = to.getClassName();
        if (!type.equals(DELEGATE) && !type.equals(WebRoute.QQ + ".activity.QQBrowserActivity")
                && !type.equals(WebRoute.QQ + ".activity.QQBrowserActivityInMain")) return;
        View root = chat.getWindow().getDecorView();
        Object expires = root.getTag(QQ_INTERNAL_CHOICE);
        if (!(expires instanceof Long)) return;
        root.setTag(QQ_INTERNAL_CHOICE, null);
        if (SystemClock.uptimeMillis() <= (Long) expires) target.putExtra(INTERNAL, true);
    }

    static boolean wechatBrowser(ComponentName target) {
        if (target == null || !WebRoute.WECHAT.equals(target.getPackageName())) return false;
        String c = target.getClassName();
        return c.equals(WebRoute.WECHAT + ".plugin.webview.ui.tools.MMWebViewUI")
                || c.equals(WebRoute.WECHAT + ".plugin.webview.ui.tools.WebViewUI");
    }

    private boolean browser(ComponentName target) {
        if (target == null || !host.equals(target.getPackageName())) return false;
        String c = target.getClassName();
        if (WebRoute.WECHAT.equals(host)) return wechatBrowser(target);
        return c.equals(host + ".activity.QQBrowserActivity")
                || c.equals(host + ".activity.QQBrowserActivityInMain");
    }

    void install(LinkHook owner) {
        if (WebRoute.QQ.equals(host)) {
            // The delegation Activity can forward using an application context from onCreate.
            Hooks.Callback forwarding = new Hooks.Callback() {
                @Override protected void before(Hooks.Call call) {
                    Activity a = (Activity) call.args[0];
                    if (!delegate(a)) return;
                    Intent incoming = call.args[1] instanceof Intent ? (Intent) call.args[1] : a.getIntent();
                    creatingDelegate.set(incoming);
                }
                @Override protected void after(Hooks.Call call) {
                    if (delegate((Activity) call.args[0])) creatingDelegate.remove();
                }
            };
            Hooks.hookAllMethods(Instrumentation.class, "callActivityOnCreate", forwarding);
            Hooks.hookAllMethods(Instrumentation.class, "callActivityOnNewIntent", forwarding);
        }
        Hooks.hookAllMethods(Instrumentation.class, "execStartActivity", new Hooks.Callback() {
            @Override protected void before(Hooks.Call call) {
                Activity from = null;
                Intent target = null;
                for (Object arg : call.args) {
                    if (arg instanceof Activity) from = (Activity) arg;
                    if (arg instanceof Intent) target = (Intent) arg;
                }
                if (target == null || target.getComponent() == null) return;
                ComponentName to = target.getComponent();
                if (!host.equals(to.getPackageName()) || !(browser(to) || DELEGATE.equals(to.getClassName()))) return;
                boolean noResult = call.args.length > 5 && Integer.valueOf(-1).equals(call.args[5]);
                if(WebRoute.QQ.equals(host)){
                    Activity source=from==null?owner.lastTouchedActivity():from;
                    if(owner.freshBrowserTap(source) && !owner.resuming(target)){
                        target.removeExtra(INTERNAL);
                    }
                }
                if (WebRoute.QQ.equals(host) && (WebRoute.qqInternalIntent(target)
                        || from != null && (WebRoute.qqMailPage(from.getComponentName()) || WebRoute.qqForward(from.getIntent()) && !owner.freshBrowserTap(from)))){
                    // An exclusion applies only to this destination. QQ clones extras into the next launch.
                    if(!WebRoute.qqInternalIntent(target))target.putExtra(INTERNAL,true);
                    if(noResult && Looper.myLooper()==Looper.getMainLooper() && duplicate(from,target))call.setResult(null);
                    return;
                }
                if (WebRoute.WECHAT.equals(host)) {
                    Activity source = from != null ? from : owner.lastTouchedActivity();
                    if (!noResult || !owner.wechatChatTap(source)) return;
                    target.putExtra(WECHAT_LINK_TAP, true);
                }
                Intent forwarding = creatingDelegate.get();
                if (delegate(from) || forwarding != null) {
                    Intent prior = forwarding != null ? forwarding : from.getIntent();
                    if (prior != null) {
                        if (prior.getBooleanExtra(INTERNAL, false) || WebRoute.qqInternalIntent(prior) && WebRoute.read(host,target)==null) target.putExtra(INTERNAL, true);
                        if (prior.hasExtra(X)) {
                            target.putExtra(X, prior.getIntExtra(X, 0));
                            target.putExtra(Y, prior.getIntExtra(Y, 0));
                        }
                    }
                } else {
                    if (WebRoute.QQ.equals(host)) markQqLaunch(from != null ? from : owner.lastTouchedActivity(), target);
                    Point tap = owner.tapFor(from != null ? from : owner.lastTouchedActivity(), null);
                    if (tap != null) {
                        target.putExtra(X, tap.x);
                        target.putExtra(Y, tap.y);
                    }
                    if (owner.alreadyChoseInternal(target)) target.putExtra(INTERNAL, true);
                    if (!target.getBooleanExtra(INTERNAL, false) && noResult
                            && tap != null && Looper.myLooper() == Looper.getMainLooper()) {
                        Activity chat = from != null ? from : owner.lastTouchedActivity();
                        if (chat == null || chat.getWindow() == null || browser(chat.getComponentName()) && !owner.freshBrowserTap(chat)) return;
                        Uri url = WebRoute.read(host, target);
                        if (url == null || WebRoute.keepInApp(host, url)) return;
                        Intent internal = new Intent(target).putExtra(INTERNAL, true);
                        Object[] args = call.args.clone();
                        for (int i = 0; i < args.length; i++) if (args[i] == target) args[i] = internal;
                        if (owner.chooseSpan(chat.getWindow().getDecorView(), url, () -> {
                            try { Hooks.invokeOriginalMethod(call.method, call.thisObject, args); }
                            catch (Throwable failed) { throw new IllegalStateException(failed); }
                        })) call.setResult(null);
                    }
                }
            }
        });
        // Hook Instrumentation, which dispatches resume even when the host overrides Activity methods.
        Hooks.hookAllMethods(Instrumentation.class, "callActivityOnResume", new Hooks.Callback() {
            @Override protected void after(Hooks.Call call) {
                Activity a = (Activity) call.args[0];
                owner.afterResume(a);
                Intent intent = a.getIntent();
                if (!scheduled.containsKey(a)) schedule(a, intent);
            }
        });
        Hooks.hookAllMethods(Instrumentation.class, "callActivityOnNewIntent", new Hooks.Callback() {
            @Override protected void after(Hooks.Call call) {
                if (call.args.length >= 2 && call.args[0] instanceof Activity && call.args[1] instanceof Intent) {
                    schedule((Activity) call.args[0], (Intent) call.args[1]);
                }
            }
        });
    }

    private void schedule(Activity a, Intent intent) {
        if (intent == null || !browser(a.getComponentName()) || scheduled.get(a) == intent) return;
        scheduled.put(a,intent); // cancel any queued lookup for the previous page
        if (intent.getBooleanExtra(INTERNAL,false) || WebRoute.QQ.equals(host) && WebRoute.qqInternalIntent(intent))return;
        if (WebRoute.WECHAT.equals(host) && !intent.getBooleanExtra(WECHAT_LINK_TAP, false)) return;
        // A secondary QQ browser process has no local touch history. Only
        // offer the late menu when the sender explicitly marked a recent tap.
        if (WebRoute.QQ.equals(host) && !intent.hasExtra(X)) return;
        ui.post(() -> offer(a, intent, 0));
    }

    private void offer(Activity a, Intent intent, int attempt) {
        if (a.isFinishing() || a.isDestroyed() || scheduled.get(a) != intent) return;
        try {
            if(intent.getBooleanExtra(INTERNAL, false))return;
            View root = a.getWindow().getDecorView();
            Uri address = WebRoute.read(host, intent);
            if (address == null && root.hasWindowFocus()) address = pageUrl(root);
            if (WebRoute.keepInApp(host, address)) return;
            if (address != null && root.hasWindowFocus()) {
                Point tap = intent.hasExtra(X) ? new Point(intent.getIntExtra(X, 0), intent.getIntExtra(Y, 0)) : null;
                final Uri url = address;
                if (LinkMenu.show(a, tap, url, choice -> {
                    if (choice == LinkMenu.Choice.INTERNAL) return;
                    try {
                        if (choice == LinkMenu.Choice.EXTERNAL) {
                            BrowserActivity.openDefault(a, url);
                        }
                        a.finish();
                    } catch (RuntimeException e) {
                        Toast.makeText(a, RuleBook.t("无法启动默认浏览器","Could not open the default browser"), Toast.LENGTH_SHORT).show();
                    }
                })) {
                    intent.putExtra(INTERNAL, true);
                    Hooks.log("LinkChoice: menu " + host + " browser");
                    return;
                }
            }
            if (attempt < 16) ui.postDelayed(() -> offer(a, intent, attempt + 1), 250);
            else Hooks.log("LinkChoice: " + host + " browser no menu focus=" + root.hasWindowFocus()
                    + " url=" + (address != null));
        } catch (RuntimeException ignored) {
            Hooks.log("LinkChoice: browser read failed " + ignored.getClass().getSimpleName());
        }
    }

    private Uri pageUrl(View v) {
        if (v.getVisibility() != View.VISIBLE) return null;
        for (Class<?> type = v.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.equals("android.webkit.WebView") || name.equals("com.tencent.smtt.sdk.WebView")
                    || name.equals("com.tencent.xweb.WebView") || name.equals("com.tencent.biz.pubaccount.CustomWebView")) {
                try {
                    Object url = type.getMethod("getUrl").invoke(v);
                    if (url instanceof String) return WebRoute.webUri(host, (String) url);
                } catch (ReflectiveOperationException | RuntimeException ignored) { }
                break;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                Uri found = pageUrl(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
