package dev.local.linkchoice;

import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import java.util.Locale;

final class WebRoute {
    static final String WECHAT = "com.tencent.mm";
    static final String QQ = "com.tencent.mobileqq";
    static final String TELEGRAM = "org.telegram.messenger";
    static final String COOLAPK = "com.coolapk.market";

    static boolean keepInApp(String pkg, Uri url) {
        if (url == null || url.getHost() == null) return false;
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (COOLAPK.equals(pkg)) return domain(host, "coolapk.com");
        if (TELEGRAM.equals(pkg)) return domain(host, "t.me");
        if (WECHAT.equals(pkg)) return wechatArticle(url) || domain(host, "tenpay.com")
                || domain(host, "pay.weixin.qq.com") || domain(host, "payapp.weixin.qq.com")
                || domain(host, "wechatpay.cn") || domain(host, "wechatpay.com.cn");
        String path = url.getPath();
        return QQ.equals(pkg) && domain(host, "qun.qq.com") && path != null
                && (path.equals("/mannounce") || path.startsWith("/mannounce/")
                    || path.startsWith("/cgi-bin/announce/"));
    }

    private static boolean domain(String host, String name) {
        return host.equals(name) || host.endsWith("." + name);
    }

    static boolean wechatChat(ComponentName activity) {
        if (activity == null || !WECHAT.equals(activity.getPackageName())) return false;
        String name = activity.getClassName();
        return name.equals(WECHAT + ".ui.LauncherUI") || name.startsWith(WECHAT + ".ui.chatting.");
    }

    static boolean wechatLinkSource(ComponentName activity) {
        if (wechatChat(activity)) return true;
        if (activity == null || !WECHAT.equals(activity.getPackageName())) return false;
        String name = activity.getClassName();
        return name.startsWith(WECHAT + ".plugin.sns.ui.") || name.startsWith(WECHAT + ".plugin.fav.ui.");
    }

    static boolean wechatArticle(Uri uri) {
        if (uri == null || !"mp.weixin.qq.com".equalsIgnoreCase(uri.getHost())) return false;
        String path = uri.getPath();
        return path != null && (path.equals("/s") || path.startsWith("/s/")
                || path.equals("/mp/appmsg/show") || path.equals("/mp/appmsgalbum"));
    }

    static boolean articlePage(ComponentName target) {
        if (target == null || !WECHAT.equals(target.getPackageName())) return false;
        return target.getClassName().startsWith(WECHAT + ".plugin.brandservice.ui.timeline.preload.ui.TmplWebView");
    }
    private static final String[] URL_KEYS = {
        "rawUrl", "url", "web_url", "webUrl", "webview_url", "targetUrl", "target_url", "loadUrl"
    };

    static Uri webUri(String text) {
        return webUri(null, text);
    }

    static boolean bareAddress(String pkg, String text) {
        if (text == null) return false;
        if (text.regionMatches(true, 0, "www.", 0, 4)) return true;
        if (!(QQ.equals(pkg) || WECHAT.equals(pkg)) || text.isEmpty()
                || !Character.isLetterOrDigit(text.charAt(0))) return false;
        int dot = text.indexOf('.');
        if (dot < 1) return false;
        for (int i = 0; i < dot; i++) {
            char c = text.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '-') return false;
        }
        return true;
    }

    static Uri webUri(String pkg, String text) {
        if (text == null) return null;
        boolean bare = bareAddress(pkg, text);
        Uri uri = Uri.parse(bare ? "https://" + text : text).normalizeScheme();
        String scheme = uri.getScheme();
        if (!"http".equals(scheme) && !"https".equals(scheme)) return null;
        String host = uri.getHost();
        if (host == null || host.isEmpty() || text.indexOf('\\') >= 0) return null;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i)) || Character.isWhitespace(text.charAt(i))
                    || Character.isSpaceChar(text.charAt(i))) return null;
        }
        if (bare) {
            String authority = uri.getEncodedAuthority();
            if (host.indexOf('.') < 1 || !android.util.Patterns.DOMAIN_NAME.matcher(host).matches()
                    || host.matches("[0-9.]+")) return null;
            if (!authority.equalsIgnoreCase(host)) {
                if (!authority.regionMatches(true, 0, host + ":", 0, host.length() + 1)) return null;
                String port = authority.substring(host.length() + 1);
                if (!port.matches("[0-9]{1,5}") || Integer.parseInt(port) > 65535) return null;
            }
        }
        return uri;
    }

    static Uri read(String hostPackage, Intent intent) {
        ComponentName target = intent.getComponent();
        if (articlePage(target)) return null;
        String data = intent.getDataString();
        if (Intent.ACTION_VIEW.equals(intent.getAction()) && bareAddress(hostPackage, data)) return webUri(hostPackage, data);
        if (target == null || !hostPackage.equals(target.getPackageName())) return null;
        String className = target.getClassName();
        String page = className.substring(className.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!(page.contains("webview") || page.contains("browser")
                || page.endsWith("webactivity") || page.endsWith("h5activity")
                || page.endsWith("webpageactivity"))) return null;

        // Read only the address used by the web page, never a share payload or referrer.
        for (String key : URL_KEYS) {
            Uri uri = webUri(hostPackage, intent.getStringExtra(key));
            if (uri != null) return uri;
        }
        return webUri(hostPackage, data);
    }
}
