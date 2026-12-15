package io.github.lp9258.linkchoice;

import android.content.SharedPreferences;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

final class CloudRules {
    static final String HOME="https://github.com/lp9258/LinkChoice";
    private static final String RAW="https://raw.githubusercontent.com/lp9258/LinkChoice/main/rules/linkchoice.json";
    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] block=new byte[8192];
        int n;
        while ((n=in.read(block))!=-1) {
            if (out.size()+n>196608) throw new IOException("Oversize response");
            out.write(block,0,n);
        }
        return out.toString("UTF-8");
    }
    static List<RuleBook.Rule> parse(String data) throws JSONException {
        return parse(new JSONObject(data));
    }
    private static List<RuleBook.Rule> parse(JSONObject top) throws JSONException {
        if (top.getInt("schema")!=1) throw new JSONException("Unknown format");
        Map<String,RuleBook.Rule> unique=new LinkedHashMap<>();
        for (String kind:new String[]{"click","copy"}) {
            JSONArray group=top.getJSONArray(kind);
            if (group.length()>400) throw new JSONException("Too many rules");
            for (int i=0;i<group.length();i++) {
                JSONObject row=group.getJSONObject(i);
                if(!(row.opt("match") instanceof String) || !(row.opt("package") instanceof String))
                    throw new JSONException("Expected a pattern and package");
                String pattern=row.getString("match"),pkg=row.getString("package");
                if (pattern.length()>512 || pkg.length()>210 || pattern.trim().isEmpty() ||
                        pattern.contains("\u0000") || pattern.contains("://") && !pattern.matches("(?i)https?://.*"))
                    throw new JSONException("Bad rule");
                RuleBook.Rule rule=new RuleBook.Rule(pattern,pkg,true).mode("copy".equals(kind),true);
                unique.putIfAbsent(rule.key(),rule);
            }
        }
        // Both typed arrays are mandatory. Two explicit empty arrays withdraw all cloud rules.
        return new ArrayList<>(unique.values());
    }
    static List<RuleBook.Rule> merge(List<RuleBook.Rule> local,List<RuleBook.Rule> remote) {
        // Keep insertion order across syncs. Only genuinely new rules are appended.
        Map<String,RuleBook.Rule> updates=new LinkedHashMap<>(),result=new LinkedHashMap<>();
        for(RuleBook.Rule rule:remote)updates.putIfAbsent(rule.key(),rule);
        for(RuleBook.Rule rule:local){
            RuleBook.Rule current=updates.remove(rule.key());
            if(!rule.cloud)result.put(rule.key(),rule);
            else if(current!=null)result.putIfAbsent(rule.key(),current.enabled(rule.enabled));
        }
        for(RuleBook.Rule rule:updates.values())result.putIfAbsent(rule.key(),rule);
        return new ArrayList<>(result.values());
    }
    static final class Changes {
        int added, updated, removed;
        void compare(List<RuleBook.Rule> before,List<RuleBook.Rule> after){
            Map<String,String> old=new HashMap<>();
            for(RuleBook.Rule r:before)if(r.cloud)old.put(r.key(),r.pkg);
            for(RuleBook.Rule r:after)if(r.cloud){
                String previous=old.remove(r.key());
                if(previous==null)added++;
                else if(!previous.equals(r.pkg))updated++;
            }
            removed+=old.size();
        }
        String message(){
            if(added+updated+removed==0)return RuleBook.t("规则已是最新","Rules are up to date");
            return RuleBook.t("新增 "+added+" · 更新 "+updated+" · 移除 "+removed,
                    added+" added · "+updated+" updated · "+removed+" removed");
        }
    }

    // Merge against the latest saved state, not the state at download start.
    static Changes apply(android.content.Context context,SharedPreferences prefs,Download remote)
            throws IOException,JSONException {
        List<RuleBook.Rule> local=RuleBook.load(context);
        List<RuleBook.Rule> next=merge(local,remote.rules);
        Changes changes=new Changes();
        changes.compare(local,next);
        SharedPreferences.Editor exclusions=remote.exclude==null?null:
                RouteOptions.prepareExclusions(prefs,remote.exclude,changes);
        if(!RuleBook.save(context,next))throw new IOException("Cannot store rules");
        if(exclusions!=null)exclusions.apply();
        return changes;
    }

    static HttpURLConnection connect(String url) throws IOException {
        HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();
        h.setUseCaches(false); h.setConnectTimeout(7500); h.setReadTimeout(9000);
        h.setInstanceFollowRedirects(false); h.setRequestProperty("User-Agent","LinkChoice-Android/1.7");
        return h;
    }
    static final class Download {
        final List<RuleBook.Rule> rules;
        final String exclude;
        Download(String json)throws JSONException{
            JSONObject top=new JSONObject(json);
            rules=parse(top);
            // Older feeds omit exclusions. An explicit empty object clears managed entries.
            JSONObject entries=top.has("exclude")?top.getJSONObject("exclude"):null;
            exclude=entries==null?null:entries.toString();
            if(entries==null)return;
            if(exclude.length()>24576)throw new JSONException("Too many exclusions");
            Iterator<String> keys=entries.keys();
            while(keys.hasNext()){
                String pkg=keys.next();
                if(!pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))throw new JSONException("Invalid source");
                JSONArray terms=entries.getJSONArray(pkg);
                for(int i=0;i<terms.length();i++){
                    if(!(terms.opt(i) instanceof String))throw new JSONException("Expected exclusion text");
                    String v=terms.getString(i);
                    if(v.trim().isEmpty()||v.length()>512)throw new JSONException("Invalid exclusion");
                }
            }
        }
    }
    static Download download(boolean accelerated) throws Exception {
        // Raw and accelerator caches can keep serving a broken or superseded revision.
        String fresh=RAW+"?v="+System.currentTimeMillis()/60000;
        String[] urls=accelerated?new String[]{"https://gh-proxy.com/"+fresh,fresh,RAW}:new String[]{fresh,RAW};
        JSONException format=null;
        IOException network=null;
        for(String url:urls){
            HttpURLConnection h=null;
            try {
                h=connect(url);
                int status=h.getResponseCode();
                if(status!=200)throw new IOException("HTTP "+status);
                try(InputStream in=h.getInputStream()){return new Download(read(in));}
            }catch(JSONException|IllegalArgumentException invalid){
                format=new JSONException("Invalid rule file");
            }catch(IOException failure){
                network=failure;
                if(url.equals(fresh) && failure instanceof java.net.UnknownHostException)break;
            }finally {if(h!=null)h.disconnect();}
        }
        if(format!=null)throw format;
        throw network==null?new IOException():network;
    }
    // A manual check uses just the latest stable release redirect. No GitHub token or API polling.
    static String latest(SharedPreferences prefs) throws IOException {
        long age=System.currentTimeMillis()-prefs.getLong("checked",0);
        if (age>=0 && age<3600000 && prefs.contains("release")) return prefs.getString("release","");
        HttpURLConnection h=connect(HOME+"/releases/latest");
        try {
            h.setRequestMethod("HEAD"); int code=h.getResponseCode();
            String where=h.getHeaderField("Location");
            if (code<300 || code>399 || where==null || !where.contains("/releases/tag/")) throw new IOException();
            String tag=where.substring(where.lastIndexOf('/')+1);
            if (!tag.matches("[vV]?[0-9]{1,6}(\\.[0-9]{1,6}){1,3}")) throw new IOException();
            prefs.edit().putLong("checked",System.currentTimeMillis()).putString("release",tag).apply();
            return tag;
        } finally {h.disconnect();}
    }
    static boolean newer(String tag,String installed) {
        String[] a=tag.replaceFirst("^[vV]","").split("\\."), b=installed.split("\\.");
        for(int i=0;i<Math.max(a.length,b.length);i++) {
            int x=i<a.length?Integer.parseInt(a[i]):0,y=i<b.length?Integer.parseInt(b[i]):0;
            if(x!=y) return x>y;
        }
        return false;
    }
}
