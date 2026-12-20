package io.github.lp9258.linkchoice;

import android.content.SharedPreferences;
import android.net.Uri;
import java.util.*;
import org.json.*;
import static io.github.lp9258.linkchoice.RuleBook.t;

/** The same immutable snapshot is used by the dashboard, previews and scoped apps. */
final class RouteOptions {
    static final String ORDER="menuOrder", SKIP="tapExceptions", SOURCES="scopePackages";
    static final String DEFAULT="APP,INTERNAL,EXTERNAL,COPY";
    static volatile List<LinkMenu.Choice> order=parseOrder(DEFAULT);
    static volatile Set<String> sources=Collections.emptySet();
    static final String POPUP="popup15", STANDARD="0,44,5,0,0,0";
    // Preserve stored mode numbers. Old compact islands (1) now open expanded (2).
    static final int ICON=0, NATIVE_ISLAND=2, NOTIFICATION=3, LIVE=4;
    static boolean island(int style){return style==NATIVE_ISLAND;}
    static volatile Popup popup=new Popup(STANDARD);
    static final class Popup {
        final int style,size,seconds,x,y;
        final boolean custom;
        Popup(String value){
            String[] a=value.split(",");
            int mode=part(a,0,ICON,ICON,LIVE);
            style=mode==1?NATIVE_ISLAND:mode;
            size=part(a,1,44,28,80);seconds=part(a,2,5,2,15);
            custom=part(a,5,0,0,1)==1;
            // The visible window, not a fixed phone size, sets the usable offset range.
            x=part(a,3,0,-4096,4096);y=part(a,4,0,-4096,4096);
        }
        String withStyle(int mode){
            return mode+","+size+","+seconds+","+x+","+y+","+(custom?1:0);
        }
        private static int part(String[] a,int i,int fallback,int min,int max){
            try{return Math.max(min,Math.min(max,Integer.parseInt(a[i])));}
            catch(RuntimeException ignored){return fallback;}
        }
    }
    private static final String PREVIOUS="cloudSkips", REMOVED="removedSkips";
    static volatile Map<String,List<String>> exclusions=Collections.emptyMap();

    private static Map<String,List<String>> parse(String raw){
        Map<String,List<String>> values=new HashMap<>();
        try{
            JSONObject obj=new JSONObject(raw);
            Iterator<String> keys=obj.keys();
            while(keys.hasNext()){
                String pkg=keys.next();
                JSONArray a=obj.getJSONArray(pkg);
                List<String> items=new ArrayList<>();
                for(int i=0;i<a.length();i++)items.add(a.getString(i));
                values.put(pkg,items);
            }
        }catch(JSONException ignored){}
        return values;
    }
    static SharedPreferences.Editor prepareExclusions(SharedPreferences p,String cloud,CloudRules.Changes changes){
        Map<String,List<String>> old=parse(p.getString(PREVIOUS,"{}"));
        Map<String,List<String>> removed=parse(p.getString(REMOVED,"{}"));
        Map<String,List<String>> current=parse(p.getString(SKIP,"{}"));
        Map<String,List<String>> defaults=parse(cloud);
        for(String pkg:old.keySet()){
            List<String> list=current.get(pkg);
            if(list!=null)list.removeAll(old.get(pkg));
        }
        Map<String,List<String>> managed=new HashMap<>();
        for(String pkg:defaults.keySet()){
            List<String> list=current.computeIfAbsent(pkg,k->new ArrayList<>());
            for(String item:defaults.get(pkg)){
                if(removed.getOrDefault(pkg,Collections.emptyList()).contains(item)||list.contains(item))continue;
                list.add(item);
                managed.computeIfAbsent(pkg,k->new ArrayList<>()).add(item);
            }
        }
        current.values().removeIf(List::isEmpty);
        Map<String,List<String>> before=parse(p.getString(SKIP,"{}"));
        Set<String> packages=new HashSet<>(before.keySet());
        packages.addAll(current.keySet());
        for(String pkg:packages){
            Set<String> previous=new HashSet<>(before.getOrDefault(pkg,Collections.emptyList()));
            for(String item:current.getOrDefault(pkg,Collections.emptyList()))
                if(!previous.remove(item))changes.added++;
            changes.removed+=previous.size();
        }
        String merged=new JSONObject(current).toString();
        if(merged.length()>65536)throw new IllegalArgumentException("Exclusions too large");
        return p.edit().putString(SKIP,merged).putString(PREVIOUS,new JSONObject(managed).toString());
    }

    static void read(SharedPreferences prefs) {
        order=parseOrder(prefs.getString(ORDER,DEFAULT));
        sources=new HashSet<>(Arrays.asList(prefs.getString(SOURCES,"").split(",")));
        popup=new Popup(prefs.getString(POPUP,STANDARD));
        exclusions=Collections.unmodifiableMap(parse(prefs.getString(SKIP,"{}")));
    }
    static boolean saveExclusions(SharedPreferences prefs,String pkg,List<String> list) {
        Map<String,List<String>> next=new HashMap<>(exclusions);
        if(list.isEmpty()) next.remove(pkg);
        else next.put(pkg,list);
        String json=new JSONObject(next).toString();
        if(json.length()>65536)return false;
        Map<String,List<String>> removed=parse(prefs.getString(REMOVED,"{}"));
        List<String> skips=removed.computeIfAbsent(pkg,k->new ArrayList<>());
        for(String value:parse(prefs.getString(PREVIOUS,"{}")).getOrDefault(pkg,Collections.emptyList()))
            if(!list.contains(value)&&!skips.contains(value))skips.add(value);
        skips.removeAll(list);
        prefs.edit().putString(SKIP,json).putString(REMOVED,new JSONObject(removed).toString()).apply();
        read(prefs);
        return true;
    }
    private static final java.util.regex.Pattern HOST=java.util.regex.Pattern.compile("(?:[a-z0-9-]+\\.)+[a-z]{2,63}");
    static boolean excluded(String pkg,String text,Uri url) {
        List<String> values=exclusions.get(pkg);
        if(values==null)return false;
        String host=url==null || url.getHost()==null || url.getEncodedUserInfo()!=null?null:url.getHost().toLowerCase(Locale.ROOT);
        if(host!=null && host.endsWith("."))host=host.substring(0,host.length()-1);
        for(String value:values){
            int slash=value.indexOf('/');
            String domain=(slash<0?value:value.substring(0,slash)).toLowerCase(Locale.ROOT);
            if(domain.indexOf('.')>0 && HOST.matcher(domain).matches()){
                if(host==null || !(host.equals(domain)||host.endsWith("."+domain)))continue;
                if(slash<0)return true;
                String path=url.getPath(),prefix=value.substring(slash);
                if(path!=null && (path.equals(prefix)||path.startsWith(prefix+"/")))return true;
            }else if(text!=null && text.contains(value) ||
                    url!=null && (url.toString().contains(value)||Uri.decode(url.toString()).contains(value)))return true;
        }
        return false;
    }
    static List<LinkMenu.Choice> parseOrder(String data) {
        LinkedHashSet<LinkMenu.Choice> items=new LinkedHashSet<>();
        for(String key:(data+","+DEFAULT).split(",")){
            try{
                LinkMenu.Choice item=LinkMenu.Choice.valueOf(key);
                if(item!=LinkMenu.Choice.CANCEL)items.add(item);
            }catch(IllegalArgumentException ignored){}
        }
        return Collections.unmodifiableList(new ArrayList<>(items));
    }
    static String label(LinkMenu.Choice type){
        switch(type){
            case APP:return t("应用打开","Open in app");
            case INTERNAL:return t("内置打开","Open here");
            case EXTERNAL:return t("默认浏览器打开","Open in browser");
            case COPY:return t("复制链接","Copy link");
            default:throw new IllegalArgumentException();
        }
    }
}