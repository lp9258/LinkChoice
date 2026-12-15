package io.github.lp9258.linkchoice;

import android.net.Uri;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;

/** Only routes public content identifiers. Never load a URL-supplied intent or component. */
final class NativeLinks {
    static final String XHS="com.xingin.xhs", BILI="tv.danmaku.bili", GITHUB="com.github.android";
    static final String MUSIC="com.netease.cloudmusic";
    private static final String DOUYIN="com.ss.android.ugc.aweme", XIAOMI="com.xiaomi.vipaccount";
    private static final String JD="com.jingdong.app.mall", TAOBAO="com.taobao.taobao";
    private static boolean domain(Uri uri,String host) {
        if (uri==null || uri.getHost()==null || uri.getEncodedUserInfo()!=null) return false;
        String name=uri.getHost().toLowerCase(Locale.ROOT);
        return name.equals(host)||name.endsWith("."+host);
    }
    // Exactly these HTTPS sites may be contacted, and only after the user taps.
    // Confirm the entire authority before passing an Android Uri to java.net.URL.
    static boolean shortLink(String pkg,Uri url) {
        if(url==null || url.getHost()==null || !url.getHost().equalsIgnoreCase(url.getEncodedAuthority())
                || !("https".equals(url.getScheme()) || "http".equals(url.getScheme())))return false;
        String host=url.getHost().toLowerCase(Locale.ROOT);
        switch(host){
            case "163cn.tv":case "www.163cn.tv":return MUSIC.equals(pkg);
            case "xhslink.com":case "www.xhslink.com":case "xhslink.cn":case "www.xhslink.cn":return XHS.equals(pkg);
            case "b23.tv":case "bili2233.cn":return BILI.equals(pkg);
            case "v.douyin.com":return DOUYIN.equals(pkg);
            case "s.xiaomi.cn":return XIAOMI.equals(pkg);
            case "e.tb.cn":case "m.tb.cn":return TAOBAO.equals(pkg);
            case "3.cn":case "u.jd.com":return JD.equals(pkg);
            default:return false;
        }
    }
    static boolean known(String pkg,Uri url) {
        return shortLink(pkg,url) || MUSIC.equals(pkg) && domain(url,"music.163.com") || GITHUB.equals(pkg)&&domain(url,"github.com")
            || XHS.equals(pkg)&&domain(url,"xiaohongshu.com") || BILI.equals(pkg)&&domain(url,"bilibili.com") || target(pkg,url)!=null;
    }
    private static boolean number(String value){
        return value!=null && value.matches("[0-9]{1,20}");
    }
    // Both the share pages and the desktop site's #/ routes carry a resource type and a numeric ID.
    private static Uri musicPage(Uri uri){
        if(!domain(uri,"music.163.com") || uri.getPort()!=-1)return null;
        String fragment=uri.getEncodedFragment();
        if(fragment!=null && fragment.startsWith("/") && !fragment.startsWith("//"))
            uri=Uri.parse("https://music.163.com"+fragment);
        List<String> path=uri.getPathSegments();
        int start=!path.isEmpty() && ("m".equals(path.get(0)) || "mobile".equals(path.get(0)))?1:0;
        if(path.size()<=start || path.size()>start+2)return null;
        String kind=path.get(start);
        if(!("song".equals(kind)||"playlist".equals(kind)||"album".equals(kind)
                ||"artist".equals(kind)||"mv".equals(kind)))return null;
        String id=path.size()==start+2?path.get(start+1):uri.getQueryParameter("id");
        if(id==null || !id.matches("[1-9][0-9]{0,17}"))return null;
        return Uri.parse("orpheus://"+kind+"/"+id);
    }
    static Uri target(String pkg,Uri uri) {
        if (uri==null || uri.getEncodedUserInfo()!=null || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))) return null;
        if(uri.getPort()!=-1)return null;
        if(MUSIC.equals(pkg))return musicPage(uri);
        if("com.baidu.netdisk".equals(pkg))return baiduShare(uri);
        List<String> s=uri.getPathSegments();
        if("com.taobao.idlefish".equals(pkg) && (domain(uri,"goofish.com")||"2.taobao.com".equalsIgnoreCase(uri.getHost()))){
            String id=uri.getQueryParameter("itemId");
            if(id==null && "2.taobao.com".equalsIgnoreCase(uri.getHost()))id=uri.getQueryParameter("id");
            if(number(id))return Uri.parse("fleamarket://item?id="+id);
        }
        if(XIAOMI.equals(pkg) && domain(uri,"vip.miui.com")){
            String id=uri.getQueryParameter("postId");
            if(number(id))return Uri.parse("mio://web.vip.miui.com/page/info/mio/mio/detail?postId="+id);
        }
        if (s.isEmpty()) return null;
        String first=s.get(0);
        if(WebRoute.COOLAPK.equals(pkg) && domain(uri,"coolapk.com") && s.size()==2
                && first.equals("feed") && number(s.get(1)))
            return Uri.parse("coolmarket://feed/"+s.get(1));
        if(WebRoute.TELEGRAM.equals(pkg) && ("t.me".equalsIgnoreCase(uri.getHost())
                || "telegram.me".equalsIgnoreCase(uri.getHost())) && s.size()==2
                && first.matches("[a-zA-Z][a-zA-Z0-9_]{3,31}") && number(s.get(1))
                && uri.getEncodedQuery()==null && uri.getEncodedFragment()==null)
            return Uri.parse("tg://resolve?domain="+first+"&post="+s.get(1));
        if("com.twitter.android".equals(pkg) && (domain(uri,"x.com")||domain(uri,"twitter.com"))){
            int pos=s.size()==3 && first.matches("[a-zA-Z0-9_]{1,15}")?1:
                    s.size()==4 && first.equals("i") && "web".equals(s.get(1))?2:-1;
            if(pos>0 && "status".equals(s.get(pos)) && number(s.get(pos+1)))
                return Uri.parse("twitter://status?id="+s.get(pos+1));
        }
        if("com.sina.weibo".equals(pkg) && (domain(uri,"weibo.cn")||domain(uri,"weibo.com"))
                && s.size()==2 && number(s.get(1))){
            if("u".equals(first))return Uri.parse("sinaweibo://userinfo?uid="+s.get(1));
            if("detail".equals(first)||"status".equals(first))
                return Uri.parse("sinaweibo://detail?mblogid="+s.get(1));
        }
        if(JD.equals(pkg))return jdProduct(uri,s);
        if(TAOBAO.equals(pkg) && ("item.taobao.com".equalsIgnoreCase(uri.getHost())
                || "detail.tmall.com".equalsIgnoreCase(uri.getHost()) || "detail.m.tmall.com".equalsIgnoreCase(uri.getHost())
                || "h5.m.taobao.com".equalsIgnoreCase(uri.getHost()) || "item.m.taobao.com".equalsIgnoreCase(uri.getHost()))
                && ("item.htm".equals(s.get(s.size()-1)) || "detail.htm".equals(s.get(s.size()-1)))){
            String id=uri.getQueryParameter("id");
            if(number(id))return Uri.parse("taobao://item.taobao.com/item.htm?id="+id);
        }
        if(DOUYIN.equals(pkg) && (domain(uri,"douyin.com")||domain(uri,"iesdouyin.com"))){
            int start="share".equals(first)?1:0;
            if(s.size()==start+2 && "video".equals(s.get(start)) && number(s.get(start+1)))
                return Uri.parse("snssdk1128://aweme/detail/"+s.get(start+1));
        }
        if("com.mfcloudcalculate.networkdisk".equals(pkg) && (domain(uri,"123pan.com") || domain(uri,"123pan.cn")
                || domain(uri,"123864.com") || domain(uri,"123865.com"))
                && s.size()==2 && (first.equals("s") || first.equals("123pan")) && s.get(1).matches("[a-zA-Z0-9_-]{1,128}")){
            String pwd=uri.getQueryParameter("pwd");
            if(pwd!=null && !pwd.matches("[a-zA-Z0-9_-]{1,32}"))return null;
            return Uri.parse("pan://umeng.com/share/list").buildUpon().appendQueryParameter("sharePwd",pwd==null?"":pwd)
                    .appendQueryParameter("_sdk_","umeng").appendQueryParameter("action","share_list")
                    .appendQueryParameter("shareKey",s.get(1)).build();
        }
        if("com.guangshanyun.pan".equals(pkg) && domain(uri,"guangyapan.com") && s.size()==2 && first.equals("s")
                && s.get(1).matches("[a-zA-Z0-9_-]{1,128}"))
            return Uri.parse("gyp://pan?scene=share_download&action=restore&shareId="+s.get(1));
        if("com.dianping.v1".equals(pkg) && domain(uri,"m.dianping.com") && s.size()==2){
            if((first.equals("shopshare") || first.equals("shopinfo")) && s.get(1).matches("[a-zA-Z0-9]{1,64}"))
                return Uri.parse("dianping://shopinfo?shopuuid="+s.get(1));
            String type=uri.getQueryParameter("bizType");
            if(first.equals("feeddetail") && number(s.get(1)) && number(type))
                return Uri.parse("dianping://feeddetail?type="+type+"&mainid="+s.get(1)+"&styletype=1");
        }
        if (XHS.equals(pkg) && domain(uri,"xiaohongshu.com")) {
            String type=null,id=null;
            if (s.size()>=3 && first.equals("user") && "profile".equals(s.get(1))) {type="user";id=s.get(2);}
            else if (s.size()>=2 && (first.equals("explore")||first.equals("discovery")&&s.size()>=3&&"item".equals(s.get(1)))) {
                type="item"; id=s.get(first.equals("explore")?1:2);
            }
            if (id!=null && id.matches("[0-9a-fA-F]{24}")) {
                Uri.Builder b=Uri.parse("xhsdiscover://"+type+"/"+id).buildUpon();
                for (String k:new String[]{"xsec_token","xsec_source","source"}) {
                    String value=uri.getQueryParameter(k);
                    if (value!=null) b.appendQueryParameter(k,value);
                }
                return b.build();
            }
        }
        if (BILI.equals(pkg)&&domain(uri,"bilibili.com")) {
            if(domain(uri,"live.bilibili.com")){
                String room=first.equals("h5") && s.size()==2?s.get(1):first;
                if(number(room))return Uri.parse("bilibili://live/"+room);
            }
            if((domain(uri,"t.bilibili.com") || domain(uri,"m.bilibili.com")) && number(first))
                return Uri.parse("bilibili://following/detail/"+first);
            if((first.equals("opus") || first.equals("dynamic")) && s.size()==2 && number(s.get(1)))
                return Uri.parse("bilibili://following/detail/"+s.get(1));
            if (domain(uri,"space.bilibili.com") && first.matches("[0-9]{1,20}")) return Uri.parse("bilibili://space/"+first);
            if (s.size()>=2 && first.equals("space") && s.get(1).matches("[0-9]{1,20}")) return Uri.parse("bilibili://space/"+s.get(1));
            if (s.size()>=2 && first.equals("video") && s.get(1).matches("BV[0-9a-zA-Z]{10}|av[0-9]{1,19}")) {
                Uri.Builder b=Uri.parse("bilibili://video/"+s.get(1).replaceFirst("^av","")).buildUpon();
                String part=uri.getQueryParameter("p");
                if (part!=null && part.matches("[1-9][0-9]{0,4}")) b.appendQueryParameter("p",part);
                return b.build();
            }
        }
        return null;
    }

    private static Uri jdProduct(Uri uri,List<String> path){
        boolean desktop="item.jd.com".equalsIgnoreCase(uri.getHost()) && path.size()==1;
        boolean mobile="item.m.jd.com".equalsIgnoreCase(uri.getHost()) && path.size()==2
                && "product".equals(path.get(0));
        if(!desktop && !mobile)return null;
        String file=path.get(path.size()-1);
        if(!file.matches("[0-9]{1,20}[.]html"))return null;
        String sku=file.substring(0,file.length()-5);
        String data="{\"category\":\"jump\",\"des\":\"productDetail\",\"skuId\":\""+sku+"\"}";
        return Uri.parse("openapp.jdmobile://virtual").buildUpon().appendQueryParameter("params",data).build();
    }

    static Uri baiduShare(Uri url) {
        if (!("pan.baidu.com".equalsIgnoreCase(url.getHost()) || "yun.baidu.com".equalsIgnoreCase(url.getHost())) || url.getUserInfo()!=null) return null;
        List<String> parts=url.getPathSegments();
        String key=null;
        if (parts.size()==2 && "s".equals(parts.get(0)) && parts.get(1).startsWith("1"))
            key=parts.get(1).substring(1);
        else if ("/share/init".equals(url.getPath())) key=url.getQueryParameter("surl");
        if (key==null || !key.matches("[A-Za-z0-9_-]+")) return null;
        Uri.Builder builder=Uri.parse("bdnetdisk://n/action.SHARE_LINK").buildUpon()
                .appendQueryParameter("m_n_v","8.3.0").appendQueryParameter("behavior","save_view")
                .appendQueryParameter("surl",key);
        String pwd=url.getQueryParameter("pwd");
        if (pwd!=null && !pwd.isEmpty()) builder.appendQueryParameter("pwd",pwd);
        return builder.build();
    }

    // Called only after the user taps a target. Read Location, never scrape the landing page.
    static Uri resolve(String pkg,Uri original) {
        Uri url=original;
        try {
            for(int i=0;i<3 && shortLink(pkg,url);i++) {
                if ("http".equals(url.getScheme())) url=url.buildUpon().scheme("https").build();
                HttpURLConnection c=(HttpURLConnection)new URL(url.toString()).openConnection();
                c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Mobile Safari/537.36");
                c.setUseCaches(false); c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(1700); c.setReadTimeout(1800);
                try {
                    int status=c.getResponseCode();
                    String location=c.getHeaderField("Location");
                    if (status<300 || status>=400 || location==null) break;
                    Uri next=WebRoute.webUri(new URL(c.getURL(),location).toString());
                    // A redirect can provide a content ID, never an executable intent.
                    // The next iteration rechecks the exact short host before any more network I/O.
                    if (next==null || next.getPort()!=-1) break;
                    Uri nativePage=target(pkg,next);
                    if (nativePage!=null) return nativePage;
                    url=next;
                } finally {c.disconnect();}
            }
        } catch(Exception ignored) { }
        return null;
    }
}
