package io.github.lp9258.linkchoice;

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
        return url!=null && RouteOptions.excluded(pkg,null,url);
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

    static boolean articlePage(ComponentName target) {
        if (target == null || !WECHAT.equals(target.getPackageName())) return false;
        return target.getClassName().startsWith(WECHAT + ".plugin.brandservice.ui.timeline.preload.ui.TmplWebView");
    }

    static boolean qqMailPage(ComponentName name) {
        if (name == null || !QQ.equals(name.getPackageName())) return false;
        String type = name.getClassName().toLowerCase(Locale.ROOT);
        return type.contains(".qqmail.") || type.contains(".mail.") || type.contains(".mailbox.")
                || type.contains("mailactivity") || type.contains("mailboxactivity");
    }

    static boolean qqForward(Intent intent) {
        Uri data=intent==null?null:intent.getData();
        return data!=null && "mqqapi".equalsIgnoreCase(data.getScheme())
                && "forward".equalsIgnoreCase(data.getHost()) && "/url".equals(data.getPath());
    }

    static boolean qqInternalIntent(Intent intent) {
        if (intent==null) return false;
        try {
            if (qqMailPage(intent.getComponent())) return true;
            if (intent.hasExtra("isQQMail")) {
                Object flag=intent.getExtras().get("isQQMail");
                if ("1".equals(String.valueOf(flag)) || "true".equalsIgnoreCase(String.valueOf(flag))) return true;
            }
            Uri url=read(QQ,intent);
            return url!=null && keepInApp(QQ,url);
        } catch (RuntimeException missingHostExtra) { return false; }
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
        if (QQ.equals(pkg) && text.startsWith("//")) text="https:"+text;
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
        // QQ copies the parent extras, including rawUrl, when opening a child browser.
        if (QQ.equals(hostPackage)) {
            Uri child=webUri(QQ,intent.getStringExtra("url"));
            if(child!=null)return child;
        }
        for (String key : URL_KEYS) {
            Uri uri = webUri(hostPackage, intent.getStringExtra(key));
            if (uri != null) return uri;
        }
        return webUri(hostPackage, data);
    }
}
