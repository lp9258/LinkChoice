package io.github.lp9258.linkchoice;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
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
    static volatile boolean english;
    static String t(String cn,String en){return english?en:cn;}
    static void options(SharedPreferences prefs) {
        english="en".equals(prefs.getString("language","zh"));
        RouteOptions.read(prefs);
    }

    static final class Rule {
        final String host, path, pkg, literal;
        String launcher, label, handler, thumbnail;
        boolean copy,cloud;
        final boolean enabled;
        final String[] terms;
        boolean composite(){return terms.length>1;}
        boolean containsTerms(String text){
            if(!composite() || text==null)return false;
            for(String term:terms){
                if(!text.contains(term))return false;
            }
            return true;
        }

        Rule(String pattern, String pkg, boolean enabled) {
            this(pattern, pkg, enabled, false);
        }

        Rule(String pattern, String pkg, boolean enabled, boolean exact) {
            if (pattern.trim().isEmpty()) throw new IllegalArgumentException(t("请输入要匹配的内容","Enter a link or text"));
            String input = pattern.trim();
            if (!input.contains("://")) input = "https://" + input;
            URI uri = null;
            try { uri = URI.create(input); } catch (IllegalArgumentException ignored) { }
            boolean domain = !exact && uri != null && uri.getHost() != null && uri.getHost().contains(".")
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost().equalsIgnoreCase(uri.getRawAuthority())
                    && uri.getRawQuery() == null && uri.getRawFragment() == null;
            literal = domain ? null : pattern;
            // Multiple consecutive spaces (or &&) explicitly join keywords. Keep single spaces literal.
            terms=literal==null?new String[0]:pattern.trim().split("(?:[ \\t\\u3000]{2,}|\\s+&&\\s+)");
            if(terms.length>16)throw new IllegalArgumentException(t("最多填写 16 个关键词","Use up to 16 keywords"));
            host = domain ? normalizeHost(uri.getHost()) : "";
            String p = domain ? uri.getRawPath() : "";
            while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
            path = p;
            this.pkg = pkg.trim();
            if (!this.pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")
                    || BrowserActivity.PACKAGE.equals(this.pkg))
                throw new IllegalArgumentException(t("请输入目标应用的 Android 包名","Enter an Android package name"));
            this.enabled = enabled;
        }

        String pattern() { return literal == null ? host + path : literal; }
        Rule mode(boolean copying,boolean managed) { copy=copying; cloud=managed; return this; }
        String key() {return (copy?"C:":"T:")+pattern();}
        Rule toggled() {return new Rule(pattern(),pkg,!enabled,literal!=null).mode(copy,cloud);}
        Rule enabled(boolean value) {return enabled==value?this:toggled();}
    }

    static String normalizeHost(String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.endsWith(".") ? lower.substring(0, lower.length() - 1) : lower;
    }

    static Rule match(List<Rule> rules, String content, Uri address) {
        return match(rules,content,address,false);
    }
    static Rule match(List<Rule> rules, String content, Uri address,boolean copy) {
        boolean web = address != null && address.getHost() != null && address.getEncodedUserInfo() == null
                && ("http".equals(address.getScheme()) || "https".equals(address.getScheme()));
        String host = web ? normalizeHost(address.getHost()) : "";
        String path = web && address.getEncodedPath()!=null ? address.getEncodedPath() : "";
        Rule best = null;
        for (Rule rule : rules) {
            if (!rule.enabled || rule.copy!=copy) continue;
            if (rule.literal != null) {
                if (rule.literal.equals(content) || rule.containsTerms(content)) return rule;
                continue;
            }
            if (!web || !(host.equals(rule.host) || host.endsWith("." + rule.host))) continue;
            if (!rule.path.isEmpty() && !path.equals(rule.path) && !path.startsWith(rule.path + "/")) continue;
            if (best == null || rule.host.length() > best.host.length()
                    || rule.host.length() == best.host.length() && rule.path.length() > best.path.length()) best = rule;
        }
        return best;
    }

    static List<Rule> decode(String json) throws JSONException {
        return decode(new JSONArray(json));
    }

    private static List<Rule> decode(JSONArray array) throws JSONException {
        java.util.Map<String,String> icons=new java.util.HashMap<>();
        List<Rule> rules = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.getJSONObject(i);
            Rule rule = new Rule(row.getString("url"), row.getString("package"), row.getBoolean("on"),row.optBoolean("exact"));
            rule.mode(row.optBoolean("copy"),row.optBoolean("cloud"));
            rule.handler=row.optString("handler","");
            rule.launcher = row.optString("launcher","");
            rule.label = row.optString("label","");
            if(row.has("thumbnail"))icons.put(rule.pkg,row.optString("thumbnail",""));
            rules.add(rule);
        }
        for(Rule rule:rules)rule.thumbnail=icons.get(rule.pkg);
        return rules;
    }

    private static JSONObject row(Rule rule) throws JSONException {
        return new JSONObject().put("url",rule.pattern()).put("package",rule.pkg)
                .put("on",rule.enabled).put("exact",rule.literal!=null).put("copy",rule.copy);
    }

    static String encode(List<Rule> rules) {
        return encode(rules, null);
    }

    static String encode(List<Rule> rules, Context ctx) {
        java.util.Set<String> included=new java.util.HashSet<>();
        java.util.Map<String,Boolean> installed=new java.util.HashMap<>();
        java.util.Map<String,String> launchers=new java.util.HashMap<>(),labels=new java.util.HashMap<>(),handlers=new java.util.HashMap<>();
        int remaining=TargetIcon.BUDGET;
        JSONArray array = new JSONArray();
        try {
            for (Rule rule : rules) {
                JSONObject row = row(rule).put("cloud",rule.cloud);
                if (ctx!=null) {
                    if(!installed.computeIfAbsent(rule.pkg,pkg->available(ctx,pkg)))continue;
                    if(rule.enabled && remaining>0 && included.add(rule.pkg)){
                        String icon=TargetIcon.make(ctx,rule.pkg);
                        if(icon!=null && icon.length()<=remaining){
                            row.put("thumbnail",icon);remaining-=icon.length();
                        }
                    }
                    android.content.pm.PackageManager pm=ctx.getPackageManager();
                    if(!launchers.containsKey(rule.pkg)){
                        android.content.Intent main=pm.getLaunchIntentForPackage(rule.pkg);
                        launchers.put(rule.pkg,main!=null && main.getComponent()!=null?main.getComponent().flattenToString():null);
                        try{labels.put(rule.pkg,pm.getApplicationInfo(rule.pkg,0).loadLabel(pm).toString());}
                        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
                    }
                    if(rule.literal==null){
                        String key=rule.pkg+"|"+rule.pattern();
                        if(!handlers.containsKey(key)){
                            android.content.Intent view=new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    Uri.parse("https://"+rule.host+(rule.path.isEmpty()?"/":rule.path))).setPackage(rule.pkg);
                            android.content.pm.ResolveInfo ri=pm.resolveActivity(view,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
                            handlers.put(key,ri!=null && ri.activityInfo!=null && ri.activityInfo.exported
                                    && rule.pkg.equals(ri.activityInfo.packageName)?ri.activityInfo.name:null);
                        }
                        row.put("handler",handlers.get(key));
                    }
                    row.put("launcher",launchers.get(rule.pkg)).put("label",labels.get(rule.pkg));
                }
                array.put(row);
            }
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return array.toString();
    }

    // The private original also works before activation. LSPosed may relocate its own
    // preferences directory when enabled, so the editor does not depend on that directory.
    private static AtomicFile file(Context ctx) {
        return new AtomicFile(new File(ctx.getFilesDir(), "link-routes.json"));
    }

    static List<Rule> local(Context ctx) {
        try {
            return load(ctx);
        } catch (IOException | JSONException | IllegalArgumentException invalid) {
            return new ArrayList<>();
        }
    }

    // Both sections are committed together. The position belongs to the combined
    // list so that switching between local and cloud entries never reorders them.
    private static final int SCHEMA = 16;
    static synchronized List<Rule> load(Context ctx) throws IOException, JSONException {
        AtomicFile file = file(ctx);
        String json;
        try {
            json = new String(file.readFully(), StandardCharsets.UTF_8).trim();
        } catch (java.io.FileNotFoundException missing) {
            if (file.getBaseFile().exists()) throw missing;
            return new ArrayList<>();
        }
        if (json.startsWith("[")) return decode(json);
        JSONObject stored = new JSONObject(json);
        if (stored.optInt("schema") < SCHEMA) return decode(stored.getJSONArray("rules"));
        if (stored.getInt("schema") != SCHEMA) throw new JSONException("Unsupported rule format");
        JSONArray custom = stored.getJSONArray("custom"), cloud = stored.getJSONArray("cloud");
        JSONArray ordered = new JSONArray();
        int size = custom.length() + cloud.length();
        for (JSONArray group : new JSONArray[]{custom,cloud}) {
            for (int i = 0; i < group.length(); i++) {
                JSONObject row = group.getJSONObject(i);
                int position = row.getInt("position");
                if (position < 0 || position >= size || !ordered.isNull(position))
                    throw new JSONException("Invalid rule order");
                ordered.put(position,row.put("cloud",group == cloud));
            }
        }
        return decode(ordered);
    }

    static boolean available(Context ctx,String pkg) {
        try {return ctx.getPackageManager().getApplicationInfo(pkg,0).enabled;}
        catch (android.content.pm.PackageManager.NameNotFoundException unavailable){return false;}
    }

    static SharedPreferences bridge(Context ctx) {
        try { return ModuleApp.service==null?null:ModuleApp.service.getRemotePreferences(FILE); }
        catch (RuntimeException unavailable) { return null; }
    }

    static boolean publish(Context ctx, SharedPreferences bridge, List<Rule> rules) {
        if (bridge == null) return false;
        try {
            String json=encode(rules,ctx);
            String language=english?"en":"zh";
            SharedPreferences local=ctx.getSharedPreferences("dashboard",Context.MODE_PRIVATE);
            boolean nativeIsland=local.getBoolean("nativeIsland",false);
            String popup=local.getString(RouteOptions.POPUP,RouteOptions.STANDARD);
            String order=local.getString(RouteOptions.ORDER,RouteOptions.DEFAULT);
            String skips=local.getString(RouteOptions.SKIP,"{}");
            String sources=local.getString(RouteOptions.SOURCES,"");
            if (json.equals(bridge.getString(KEY,null)) && language.equals(bridge.getString("language",""))
                    && !bridge.contains("theme")
                    && nativeIsland==bridge.getBoolean("nativeIsland",false)
                    && popup.equals(bridge.getString(RouteOptions.POPUP,null))
                    && order.equals(bridge.getString(RouteOptions.ORDER,null))
                    && skips.equals(bridge.getString(RouteOptions.SKIP,null))
                    && sources.equals(bridge.getString(RouteOptions.SOURCES,null))) return true;
            return bridge.edit().putBoolean("nativeIsland",nativeIsland).putString(RouteOptions.POPUP,popup).putString(RouteOptions.ORDER,order).putString(RouteOptions.SKIP,skips)
                    .putString(RouteOptions.SOURCES,sources).putString(KEY,json).putString("language",language).remove("theme").commit();
        } catch (RuntimeException serviceLost) {return false;}
    }

    // Only the module process owns this file. Keep the authorization index
    // independent of mutable editor rows and rebuild after each successful save.
    private static java.util.Set<String> copyTargets;
    static synchronized boolean copyAllowed(Context ctx,String pkg){
        if(copyTargets==null){
            List<Rule> rules;
            try{rules=load(ctx);}
            catch(IOException | JSONException | IllegalArgumentException invalid){return false;}
            copyTargets=new java.util.HashSet<>();
            for(Rule r:rules)if(r.copy && r.enabled)copyTargets.add(r.pkg);
        }
        return copyTargets.contains(pkg);
    }
    static synchronized boolean save(Context ctx, List<Rule> rules) {
        AtomicFile file = file(ctx);
        FileOutputStream stream = null;
        try {
            JSONArray custom = new JSONArray(), cloud = new JSONArray();
            int position = 0;
            for (Rule rule : rules) {
                (rule.cloud ? cloud : custom).put(row(rule).put("position",position++));
            }
            JSONObject data = new JSONObject().put("schema",SCHEMA).put("custom",custom).put("cloud",cloud);
            stream = file.startWrite();
            stream.write(data.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
            copyTargets=null;
            return true;
        } catch (IOException | JSONException failure) {
            if (stream != null) file.failWrite(stream);
            return false;
        }
    }
}
