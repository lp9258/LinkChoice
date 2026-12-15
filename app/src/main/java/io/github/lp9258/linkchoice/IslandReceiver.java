package io.github.lp9258.linkchoice;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.*;
import org.json.JSONObject;
import java.util.Arrays;

/** Optional, permission-checked Xiaomi notification. No copied text or URL in the request. */
public final class IslandReceiver extends BroadcastReceiver {
    private static final String CHANNEL="copy_island";
    private static final int ID=150;
    private static final String ACTION=BrowserActivity.PACKAGE+".SHOW_FOCUS";
    // The receiver can be frozen in the background. Both delivery paths carry
    // the same monotonic ticket. Leave a little time for the success reply.
    static final long DELIVERY_MS=2200;
    static final class Tickets {
        private final java.util.Map<String,Long> cancelled=new java.util.HashMap<>();
        private String owner;
        private long active;
        boolean current(String sender,long stamp){return stamp==active && sender.equals(owner);}
        boolean accepts(String sender,long stamp,long now){
            long age=now-stamp;
            return stamp>active && stamp>cancelled.getOrDefault(sender,0L)
                    && age>=0 && age<DELIVERY_MS*1000000L;
        }
        void posted(String sender,long stamp){active=stamp;owner=sender;}
        boolean cancel(String sender,long stamp){
            if(stamp>cancelled.getOrDefault(sender,0L))cancelled.put(sender,stamp);
            if(!current(sender,stamp))return false;
            owner=null;
            return true;
        }
    }
    // Mutated on the main thread by both the service and receiver.
    private static final Tickets tickets=new Tickets();
    static void listen(Application app){
        try{
            app.registerReceiver(new IslandReceiver(),new IntentFilter(ACTION),Context.RECEIVER_EXPORTED);
        }catch(RuntimeException unavailable){ /* the on-demand service is still available */ }
    }
    private static boolean supported(Context ctx){
        try{
            if(!ctx.getSystemService(NotificationManager.class).areNotificationsEnabled())return false;
            Bundle query=new Bundle();
            query.putString("package",ctx.getPackageName());
            Bundle result=ctx.getContentResolver().call(Uri.parse("content://miui.statusbar.notification.public"),
                    "canShowFocus",null,query);
            return result!=null && result.getBoolean("canShowFocus",false);
        }catch(RuntimeException ignored){return false;}
    }
    static void probe(Context ctx){
        if(Build.VERSION.SDK_INT<34)return;
        Context app=ctx.getApplicationContext();
        new Thread(()->{
            boolean ready=supported(app);
            android.content.SharedPreferences prefs=app.getSharedPreferences("dashboard",0);
            if(prefs.getBoolean("nativeIsland",false)==ready)return;
            prefs.edit().putBoolean("nativeIsland",ready).apply();
            new Handler(Looper.getMainLooper()).post(()->{
                RuleBook.options(prefs);
                RuleBook.publish(app,RuleBook.bridge(app),RuleBook.local(app));
            });
        },"LinkChoice notification access").start();
    }
    // Only the notification's one-shot action carries the short URL. The module
    // receives an opaque key until the user actually taps the island.
    private static String linkKey,linkTarget;
    private static long linkUntil;
    static boolean consume(String key,String pkg){
        if(key==null || !key.equals(linkKey) || !pkg.equals(linkTarget)
                || SystemClock.elapsedRealtime()>linkUntil)return false;
        linkKey=null;
        return true;
    }
    static Runnable request(Activity source,String pkg,AppRoute route,Runnable posted,Runnable fallback){
        String key=java.util.UUID.randomUUID().toString();
        PendingIntent intent=null;
        try{intent=route.islandAction(source,key);}catch(RuntimeException ignored){ /* use the verified launcher */ }
        final PendingIntent action=intent;
        long stamp=SystemClock.elapsedRealtimeNanos();
        Handler ui=new Handler(Looper.getMainLooper());
        Context app=source.getApplicationContext();
        BroadcastOptions options=BroadcastOptions.makeBasic();
        options.setShareIdentityEnabled(true);
        Intent live=new Intent(ACTION).setPackage(BrowserActivity.PACKAGE)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND|Intent.FLAG_RECEIVER_REGISTERED_ONLY)
                .putExtra("stamp",stamp);
        class Request implements ServiceConnection {
            boolean bound,done;
            Messenger remote;
            final ResultReceiver reply=new ResultReceiver(ui){
                @Override protected void onReceiveResult(int code,Bundle data){
                    if(done)return;
                    done=true;
                    unbind();
                    if(code==1)posted.run();
                    else if(code==0)fallback.run();
                }
            };
            final Intent offer=new Intent(live).putExtra("open",action).putExtra("pkg",pkg).putExtra("reply",reply).putExtra("grant",key);
            boolean send(Intent data){
                if(remote==null)return false;
                Message msg=Message.obtain();
                msg.obj=data;
                try{remote.send(msg);return true;}catch(RemoteException unavailable){return false;}
            }
            @Override public void onServiceConnected(ComponentName name,IBinder endpoint){
                if(!bound || done){unbind();return;}
                remote=new Messenger(endpoint);
                send(offer);
            }
            @Override public void onServiceDisconnected(ComponentName name){remote=null;}
            void unbind(){
                if(!bound)return;
                bound=false;
                remote=null;
                try{app.unbindService(this);}catch(RuntimeException ignored){}
            }
            void cancel(){
                done=true;
                Intent stop=new Intent(live).putExtra("cancel",true);
                if(!send(stop))try{app.sendBroadcast(stop,null,options.toBundle());}catch(RuntimeException ignored){}
                unbind();
            }
        }
        Request request=new Request();
        // Wake the module right away. Whichever channel arrives first posts once.
        Intent endpoint=new Intent().setClassName(BrowserActivity.PACKAGE,IslandService.class.getName());
        try{request.bound=app.bindService(endpoint,request,Context.BIND_AUTO_CREATE);}
        catch(RuntimeException unavailable){request.bound=false;}
        try{app.sendBroadcast(request.offer,null,options.toBundle());}catch(RuntimeException ignored){}
        ui.postDelayed(()->{
            if(!request.done){request.cancel();fallback.run();}
        },DELIVERY_MS+200);
        return request::cancel;
    }
    @Override public void onReceive(Context ctx,Intent i){
        if(Build.VERSION.SDK_INT<34)return;
        receive(ctx,i,getSentFromPackage(),getSentFromUid());
    }
    static void receive(Context ctx,Intent i,String sender,int uid){
        try{
            SharedPreferences p=ctx.getSharedPreferences("dashboard",0);
            if(sender==null || !Arrays.asList(p.getString(RouteOptions.SOURCES,"").split(",")).contains(sender))return;
            ApplicationInfo caller=ctx.getPackageManager().getApplicationInfo(sender,0);
            if(!caller.enabled || caller.uid!=uid)return;
            long stamp=i.getLongExtra("stamp",0);
            long now=SystemClock.elapsedRealtimeNanos();
            if(stamp<=0 || stamp>now)return;
            NotificationManager nm=ctx.getSystemService(NotificationManager.class);
            if(i.getBooleanExtra("cancel",false)){
                if(tickets.cancel(sender,stamp))nm.cancel(ID);
                return;
            }
            ResultReceiver report=i.getParcelableExtra("reply",ResultReceiver.class);
            if(report==null)return;
            String target=i.getStringExtra("pkg");
            if(tickets.current(sender,stamp)){report.send(1,null);return;}
            if(!tickets.accepts(sender,stamp,now)){report.send(-1,null);return;}
            if(!p.getBoolean("nativeIsland",false) || !nm.areNotificationsEnabled()){
                report.send(0,null);return;
            }
            RuleBook.options(p);
            RouteOptions.Popup settings=RouteOptions.popup;
            boolean allowed=false;
            for(RuleBook.Rule r:RuleBook.local(ctx))if(r.copy && r.enabled && r.pkg.equals(target)){allowed=true;break;}
            if(!allowed || settings.style==0){report.send(0,null);return;}
            PackageManager pm=ctx.getPackageManager();
            Intent launch=pm.getLaunchIntentForPackage(target);
            PendingIntent open=i.getParcelableExtra("open",PendingIntent.class);
            // Only the scoped foreground app can supply its own one-shot activity action.
            if(open!=null && (!open.isImmutable() || !open.isActivity() || !sender.equals(open.getCreatorPackage())
                    || uid!=open.getCreatorUid())){report.send(0,null);return;}
            if(open==null && launch==null){report.send(0,null);return;}
            ApplicationInfo app=pm.getApplicationInfo(target,0);
            String name=app.loadLabel(pm).toString();
            String label=RuleBook.t("打开 "+name,"Open "+name);
            Drawable icon=app.loadIcon(pm);
            Bitmap image=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
            icon.setBounds(0,0,96,96);icon.draw(new Canvas(image));
            String key="miui.focus.pic_target";
            JSONObject pic=new JSONObject().put("type",1).put("pic",key);
            JSONObject caption=new JSONObject().put("title",label);
            JSONObject big=new JSONObject().put("imageTextInfoLeft",new JSONObject().put("type",1).put("picInfo",pic).put("textInfo",caption));
            JSONObject island=new JSONObject().put("islandProperty",1).put("islandTimeout",settings.seconds).put("bigIslandArea",big)
                    .put("smallIslandArea",new JSONObject().put("picInfo",pic));
            JSONObject param=new JSONObject().put("protocol",3).put("business","linkchoice")
                    .put("ticker",label).put("tickerPic",key).put("tickerPicDark",key)
                    .put("iconTextInfo",new JSONObject().put("title",label)
                            .put("animIconInfo",new JSONObject().put("type",0).put("src",key).put("srcDark",key))
                            .put("picInfo",pic))
                    .put("enableFloat",settings.style==2).put("updatable",true).put("reopen","reopen")
                    .put("param_island",island).put("islandFirstFloat",settings.style==2)
                    .put("timeout",1);
            Bundle extras=new Bundle(),pics=new Bundle();
            pics.putParcelable(key,android.graphics.drawable.Icon.createWithBitmap(image));
            extras.putBundle("miui.focus.pics",pics);
            extras.putString("miui.focus.param",new JSONObject().put("param_v2",param).toString());
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,RuleBook.t("复制跳转","Copy actions"),NotificationManager.IMPORTANCE_LOW));
            if(nm.getNotificationChannel(CHANNEL).getImportance()==0){report.send(0,null);return;}
            if(open==null)open=PendingIntent.getActivity(ctx,ID,launch,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            // The expanded focus card has its own layout, independent of the small/large summaries.
            int layout=ctx.getResources().getIdentifier("focus_target","layout",ctx.getPackageName());
            if(layout!=0){
                android.widget.RemoteViews expanded=new android.widget.RemoteViews(ctx.getPackageName(),layout);
                expanded.setImageViewBitmap(android.R.id.icon,image);
                expanded.setTextViewText(android.R.id.text1,label);
                expanded.setOnClickPendingIntent(android.R.id.content,open);
                extras.putParcelable("miui.focus.rv.island.expand",expanded);
            }
            Notification notice=new Notification.Builder(ctx,CHANNEL).setContentTitle(label).setContentIntent(open)
                    .setAutoCancel(true).setOnlyAlertOnce(true).setLocalOnly(true).setVisibility(Notification.VISIBILITY_SECRET)
                    .setSmallIcon(ctx.getApplicationInfo().icon).setLargeIcon(image).addExtras(extras)
                    .setTimeoutAfter(settings.seconds*1000L).build();
            if(!tickets.accepts(sender,stamp,SystemClock.elapsedRealtimeNanos())){report.send(0,null);return;}
            nm.notify(ID,notice);
            tickets.posted(sender,stamp);
            linkKey=i.getStringExtra("grant");
            linkTarget=target;
            linkUntil=SystemClock.elapsedRealtime()+settings.seconds*1000L+1500L;
            report.send(1,null);
        }catch(Exception failure){
            android.util.Log.d("LinkChoiceUI","Focus unavailable: "+failure.getClass().getSimpleName());
            try{
                ResultReceiver reply=i.getParcelableExtra("reply",ResultReceiver.class);
                if(reply!=null)reply.send(0,null);
            }catch(RuntimeException ignored){}
        }
    }
}
