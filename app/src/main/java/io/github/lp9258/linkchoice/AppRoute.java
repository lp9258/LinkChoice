package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;

final class AppRoute {
    private final Intent intent;
    private final String payload;
    private final Intent launcher;
    final String label;
    final Drawable icon;
    final String name;
    private final String pkg;
    private final Uri url;

    private AppRoute(Intent direct, Intent launcher, String payload, String name, Drawable icon, String pkg, Uri url) {
        this.name=name; this.pkg=pkg; this.url=url;
        this.intent=direct;
        this.launcher=launcher;
        this.payload=payload;
        this.label=direct==null?RuleBook.t("复制并打开 ","Copy and open ")+name:RuleBook.t("用 "+name+" 打开","Open in "+name);
        this.icon=icon;
    }

    // Only the latest selection from a still-visible source can launch an app.
    // All access is on the main thread. Never retain an Activity or URL in this map.
    private static final java.util.Map<Activity,Object> pending=new java.util.WeakHashMap<>();
    static boolean cancelPending(Activity source){return pending.remove(source)!=null;}
    void open(Activity source,boolean copied) {open(source,copied,ok->{});}

    void open(Activity source,boolean copied,java.util.function.Consumer<Boolean> completed) {
        java.util.function.Consumer<Uri> finish=page->{
            if(source.isDestroyed() || source.isFinishing())return;
            try {launch(source,copied,page);}
            catch(RuntimeException unavailable){
                android.widget.Toast.makeText(source,RuleBook.t("未能启动目标应用","Cannot open app"),
                        android.widget.Toast.LENGTH_SHORT).show();
                completed.accept(false);
                return;
            }
            completed.accept(true);
        };
        cancelPending(source);
        if(!NativeLinks.shortLink(pkg,url)){
            finish.accept(NativeLinks.target(pkg,url));
            return;
        }
        Object ticket=new Object();
        pending.put(source,ticket);
        new Thread(()->{
            Uri destination=NativeLinks.resolve(pkg,url);
            source.runOnUiThread(()->{
                if(pending.get(source)!=ticket)return;
                pending.remove(source);
                finish.accept(destination);
            });
        },"LinkChoice short link").start();
    }

    private void launch(Activity source,boolean copied,Uri nativePage) {
        if(nativePage!=null) {
            try {
                BrowserActivity.openSelected(source,new Intent(Intent.ACTION_VIEW,nativePage).setPackage(pkg));
                return;
            } catch (RuntimeException unavailable) { /* try the original app link */ }
        }
        if (intent!=null) {
            try { BrowserActivity.openSelected(source,intent); return; }
            catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                if (launcher==null) throw unavailable;
            }
        }
        if (!copied) CopyJump.writeFallback(source,payload);
        BrowserActivity.openSelected(source,launcher);
    }

    // A display-only route avoids launcher, label and handler queries on the copy path.
    // Always resolve again on tap. Packages may change while the source stays open.
    static AppRoute preview(Context ctx,String text,Uri url,RuleBook.Rule rule){
        if(rule.label!=null && !rule.label.isEmpty() && rule.thumbnail!=null){
            Drawable logo=TargetIcon.get(ctx,rule.thumbnail);
            if(logo!=null)return new AppRoute(null,null,null,rule.label,logo,rule.pkg,null);
        }
        return find(ctx,text,url,rule);
    }

    // The notification is rendered by the module. No bitmap, app label or
    // launcher lookup is needed in the source process just to offer an island.
    static AppRoute forIsland(Context ctx,Uri url,RuleBook.Rule rule){
        Intent action=null;
        if(url!=null && !NativeLinks.shortLink(rule.pkg,url))
            action=directIntent(ctx.getPackageManager(),url,rule);
        return new AppRoute(action,null,null,rule.pkg,null,rule.pkg,url);
    }
    boolean needsGrant(){return NativeLinks.shortLink(pkg,url);}
    android.app.PendingIntent islandAction(Activity source,String key){
        if(NativeLinks.shortLink(pkg,url)){
            Intent resolve=new Intent(BrowserActivity.SHORT,url).setClassName(BrowserActivity.PACKAGE,BrowserActivity.class.getName())
                    .putExtra("grant",key).putExtra("pkg",pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return android.app.PendingIntent.getActivity(source,key.hashCode(),resolve,
                    android.app.PendingIntent.FLAG_IMMUTABLE|android.app.PendingIntent.FLAG_ONE_SHOT);
        }
        Intent action=intent;
        Uri page=NativeLinks.target(pkg,url);
        if(page!=null){
            Intent nativeIntent=resolved(source.getPackageManager(),new Intent(Intent.ACTION_VIEW,page).setPackage(pkg));
            if(nativeIntent!=null)action=nativeIntent;
        }
        if(action==null || action.getComponent()==null || !pkg.equals(action.getComponent().getPackageName()))return null;
        return android.app.PendingIntent.getActivity(source,150,new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                android.app.PendingIntent.FLAG_IMMUTABLE|android.app.PendingIntent.FLAG_ONE_SHOT);
    }

    static AppRoute find(Context ctx, String content, Uri url, RuleBook.Rule rule) {
        if (rule == null || rule.pkg.equals(ctx.getPackageName())) return null;
        PackageManager pm = ctx.getPackageManager();
        String name = rule.label == null || rule.label.isEmpty() ? rule.pkg : rule.label;
        Drawable icon = TargetIcon.get(ctx,rule.thumbnail);
        try {
            ApplicationInfo app = pm.getApplicationInfo(rule.pkg, 0);
            if (!app.enabled) return null;
            try {name=app.loadLabel(pm).toString();}catch(RuntimeException ignored){}
            if(icon==null)icon=TargetIcon.local(ctx,app);
        } catch (PackageManager.NameNotFoundException | RuntimeException invisible) {
            if (rule.launcher == null || rule.launcher.isEmpty()) return null;
        }
        if(icon==null)icon=TargetIcon.letter(ctx,name);
        Intent direct=directIntent(pm,url,rule);
        String payload=url==null?content:url.toString();
        Intent launcher=null;
        try {launcher=pm.getLaunchIntentForPackage(rule.pkg);}
        catch(RuntimeException unavailable){ /* host cannot query this package */ }
        if (launcher == null && rule.launcher != null) {
            ComponentName known = ComponentName.unflattenFromString(rule.launcher);
            if (known != null && rule.pkg.equals(known.getPackageName()))
                launcher = Intent.makeMainActivity(known);
        }
        return direct==null && launcher==null ? null : new AppRoute(direct,launcher,payload,name,icon,rule.pkg,url);
    }

    private static Intent directIntent(PackageManager pm,Uri url,RuleBook.Rule rule){
        Intent direct=null;
        if (url != null) {
            direct = resolved(pm, new Intent(Intent.ACTION_VIEW, url)
                    .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(rule.pkg));
            if (direct == null) direct = resolved(pm, new Intent(Intent.ACTION_VIEW,url).setPackage(rule.pkg));
            if (direct==null && WebRoute.QQ.equals(rule.pkg) && url.getEncodedUserInfo()==null) {
                String encoded=android.util.Base64.encodeToString(url.toString().getBytes(
                        java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);
                Uri qq=Uri.parse("mqqapi://forward/url").buildUpon().appendQueryParameter("version","1")
                        .appendQueryParameter("src_type","web").appendQueryParameter("url_prefix",encoded).build();
                direct=resolved(pm,new Intent(Intent.ACTION_VIEW,qq).setPackage(rule.pkg));
            }
        }
        if (direct==null && url!=null && url.getEncodedUserInfo()==null) {
            // A host can be unable to query a handler that LinkChoice itself has verified.
            if (rule.handler!=null && !rule.handler.isEmpty() && rule.literal==null
                    && RuleBook.normalizeHost(url.getHost()).equals(rule.host))
                direct=new Intent(Intent.ACTION_VIEW,url).setClassName(rule.pkg,rule.handler);
            else if (NativeLinks.known(rule.pkg,url))
                direct=new Intent(Intent.ACTION_VIEW,url).setPackage(rule.pkg);
        }
        return direct;
    }

    private static Intent resolved(PackageManager pm, Intent intent) {
        ResolveInfo info;
        try {info=pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);}
        catch(RuntimeException unavailable){return null;}
        // Resolution already filters disabled components, including launcher aliases.
        if (info == null || info.activityInfo == null || !info.activityInfo.exported
                || !intent.getPackage().equals(info.activityInfo.packageName)) return null;
        return intent.setClassName(info.activityInfo.packageName,info.activityInfo.name);
    }
}
