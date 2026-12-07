package dev.local.linkchoice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

final class RuleBook {
    static final String FILE = "link_routes", KEY = "routes";
    static volatile List<Rule> hostRules = Collections.emptyList();

    static final class Rule {
        final String host, path, pkg;
        final boolean enabled;

        Rule(String pattern, String pkg, boolean enabled) {
            String input = pattern.trim();
            if (!input.contains("://")) input = "https://" + input;
            URI uri;
            try { uri = URI.create(input); }
            catch (IllegalArgumentException bad) { throw new IllegalArgumentException("请输入有效的域名或域名加路径"); }
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || !uri.getHost().contains(".")
                    || !uri.getHost().equalsIgnoreCase(uri.getRawAuthority())
                    || uri.getRawQuery() != null || uri.getRawFragment() != null)
                throw new IllegalArgumentException("请输入域名，可带路径；请去掉账号、端口、参数和片段");
            host = normalizeHost(uri.getHost());
            String p = uri.getRawPath();
            while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
            path = p;
            this.pkg = pkg.trim();
            if (!this.pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")
                    || BrowserActivity.PACKAGE.equals(this.pkg))
                throw new IllegalArgumentException("请输入目标应用的 Android 包名");
            this.enabled = enabled;
        }

        String pattern() { return host + path; }
        Rule toggled() { return new Rule(pattern(), pkg, !enabled); }
    }

    static String normalizeHost(String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.endsWith(".") ? lower.substring(0, lower.length() - 1) : lower;
    }

    static Rule match(List<Rule> rules, Uri address) {
        if (address == null || address.getHost() == null || address.getEncodedUserInfo() != null
                || !("http".equals(address.getScheme()) || "https".equals(address.getScheme()))) return null;
        String host = normalizeHost(address.getHost());
        String path = address.getEncodedPath() == null ? "" : address.getEncodedPath();
        Rule best = null;
        for (Rule rule : rules) {
            if (!rule.enabled || !(host.equals(rule.host) || host.endsWith("." + rule.host))) continue;
            if (!rule.path.isEmpty() && !path.equals(rule.path) && !path.startsWith(rule.path + "/")) continue;
            if (best == null || rule.host.length() > best.host.length()
                    || rule.host.length() == best.host.length() && rule.path.length() > best.path.length()) best = rule;
        }
        return best;
    }

    static Intent targetIntent(Uri url, Rule rule) {
        return new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(rule.pkg);
    }

    static ResolveInfo target(Context ctx, Uri url, Rule rule) {
        if (rule == null || rule.pkg.equals(ctx.getPackageName())) return null;
        try {
            ResolveInfo info = ctx.getPackageManager().resolveActivity(targetIntent(url, rule),
                    android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null && info.activityInfo.exported
                    && rule.pkg.equals(info.activityInfo.packageName) ? info : null;
        } catch (RuntimeException unavailable) { return null; }
    }

    static List<Rule> defaults() {
        return new ArrayList<>(Collections.singletonList(new Rule("github.com", "com.github.android", true)));
    }

    static List<Rule> decode(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<Rule> rules = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.getJSONObject(i);
            rules.add(new Rule(row.getString("url"), row.getString("package"), row.getBoolean("on")));
        }
        return rules;
    }

    static String encode(List<Rule> rules) {
        JSONArray array = new JSONArray();
        try {
            for (Rule rule : rules) array.put(new JSONObject().put("url", rule.pattern())
                    .put("package", rule.pkg).put("on", rule.enabled));
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return array.toString();
    }

    // The private original also works before activation. LSPosed may relocate its own
    // preferences directory when enabled, so the editor does not depend on that directory.
    private static AtomicFile file(Context ctx) {
        return new AtomicFile(new File(ctx.getFilesDir(), "link-routes.json"));
    }

    static List<Rule> local(Context ctx) {
        try (FileInputStream in = file(ctx).openRead()) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buf = new byte[2048];
            int count;
            while ((count = in.read(buf)) != -1) data.write(buf, 0, count);
            return decode(data.toString("UTF-8"));
        } catch (FileNotFoundException fresh) { return defaults(); }
        catch (IOException | JSONException | IllegalArgumentException invalid) { return new ArrayList<>(); }
    }

    @SuppressWarnings("deprecation")
    static SharedPreferences bridge(Context ctx) {
        // Official LSPosed legacy API handshake for targetSdk >= 24.
        try { return ctx.getSharedPreferences(FILE, Context.MODE_WORLD_READABLE); }
        catch (SecurityException unavailable) { return null; }
    }

    static boolean publish(SharedPreferences bridge, List<Rule> rules) {
        if (bridge == null) return false;
        String json = encode(rules);
        return json.equals(bridge.getString(KEY, null)) || bridge.edit().putString(KEY, json).commit();
    }

    static boolean save(Context ctx, List<Rule> rules) {
        AtomicFile file = file(ctx);
        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            stream.write(encode(rules).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
            return true;
        } catch (IOException failure) {
            if (stream != null) file.failWrite(stream);
            return false;
        }
    }
}
