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

/** One scoped, time-limited action per copy. No copied text or URL in the request. */
public final class IslandReceiver extends BroadcastReceiver {
    static String channel(int style){
        return RouteOptions.island(style)?"copy_island":"copy_actions";
    }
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
    // Both endpoints serialize admission, posting and cancellation on the same
    // looper. A busy dashboard cannot stall the live receiver. Scoped hosts do
    // not initialize this worker, and it has no periodic work.
    static final class Dispatch {
        static final Handler handler;
        static {
            HandlerThread thread=new HandlerThread("LinkChoice focus");
            thread.start();
            handler=new Handler(thread.getLooper());
        }
    }
    private static final Tickets tickets=new Tickets();
    static void listen(Application app){
        try{
            app.registerReceiver(new IslandReceiver(),new IntentFilter(ACTION),null,Dispatch.handler,Context.RECEIVER_EXPORTED);
        }catch(RuntimeException unavailable){debug("listen failed");}
    }
    private static Bundle broadcastOptions(){
        // Before Android 14 only the bound service can authenticate the sender.
        if(Build.VERSION.SDK_INT<34)return null;
        BroadcastOptions options=BroadcastOptions.makeBasic();
        options.setShareIdentityEnabled(true);
        options.setDeferralPolicy(BroadcastOptions.DEFERRAL_POLICY_NONE);
        return options.toBundle();
    }
    static Boolean supported(Context ctx){
        try{
            Bundle query=new Bundle();
            query.putString("package",ctx.getPackageName());
            Bundle result=ctx.getContentResolver().call(Uri.parse("content://miui.statusbar.notification.public"),
                    "canShowFocus",null,query);
            if(result==null || !result.containsKey("canShowFocus"))return null;
            return result.getBoolean("canShowFocus",false);
        }catch(RuntimeException ignored){return null;}
    }
    // Only the notification's one-shot action carries the short URL. The module
    // receives an opaque key until the user actually taps the island.
    private static String linkKey,linkTarget;
    private static long linkUntil;
    private static synchronized void remember(String grant,String target,int seconds){
        linkKey=grant;
        linkTarget=target;
        linkUntil=SystemClock.elapsedRealtime()+seconds*1000L+1500L;
    }
    static synchronized boolean consume(String key,String pkg){
        if(key==null || !key.equals(linkKey) || !pkg.equals(linkTarget)
                || SystemClock.elapsedRealtime()>linkUntil)return false;
        linkKey=null;
        return true;
    }
    // Each delivery path can fail independently. Only an explicit policy refusal
    // is final. A malformed parcel must not defeat the other channel's success.
    static final int POSTED=1, DENIED=0, STALE=-1, TRANSIENT=-2, PERMISSION=-3;
    static final long RETRY_MS=350;
    static final class Delivery {
        boolean done,retried;
        boolean retry(long ageMs){
            if(done || retried || ageMs<0 || ageMs>=DELIVERY_MS)return false;
            retried=true;
            return true;
        }
        boolean finish(int result){
            if(done || result==TRANSIENT)return false;
            done=true;
            return true;
        }
    }

    static Runnable request(Activity source,String pkg,AppRoute route,Runnable posted,java.util.function.IntConsumer hint){
        String key=route.needsGrant()?java.util.UUID.randomUUID().toString():null;
        PendingIntent intent=null;
        try{intent=route.islandAction(source,key);}catch(RuntimeException ignored){ /* use the verified launcher */ }
        final PendingIntent action=intent;
        long stamp=SystemClock.elapsedRealtimeNanos();
        Handler ui=new Handler(Looper.getMainLooper());
        Context app=source.getApplicationContext();
        Bundle options=broadcastOptions();
        Intent endpoint=new Intent().setClassName(BrowserActivity.PACKAGE,IslandService.class.getName());
        Intent live=new Intent(ACTION).setPackage(BrowserActivity.PACKAGE)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND|Intent.FLAG_RECEIVER_REGISTERED_ONLY)
                .putExtra("stamp",stamp);
        class Request implements ServiceConnection {
            boolean bound;
            final Delivery delivery=new Delivery();
            // Reuse the original ticket and action. A lost acknowledgement
            // can be recovered without re-opening an island or extending its life.
            final Runnable retry=()->{
                if(!delivery.retry((SystemClock.elapsedRealtimeNanos()-stamp)/1000000L))return;
                trace("retry",stamp);
                dispatch();
            };
            final Runnable timeout=()->{
                if(delivery.done)return;
                cancel();
                trace("timeout",stamp);
                hint.accept(TRANSIENT);
            };
            Messenger remote;
            // Send a platform binder rather than an anonymous ResultReceiver
            // subclass whose class loader belongs to the hooked application.
            final Messenger ack=new Messenger(new Handler(Looper.getMainLooper(),msg->{
                int code=msg.what;
                trace("ack "+code,stamp);
                if(!delivery.finish(code))return true;
                clearTimers();
                // On older systems a bound Messenger is the only authenticated
                // path for dismissal. Keep it until expiry or the host leaves.
                if(options!=null || code!=POSTED)unbind();
                if(code==POSTED)posted.run();
                else if(code==DENIED || code==PERMISSION)hint.accept(code);
                return true;
            }));
            final Intent offer=offer();
            Intent offer(){
                Bundle data=new Bundle();
                data.putBinder("ack",ack.getBinder());
                return new Intent(live).putExtras(data).putExtra("open",action)
                        .putExtra("pkg",pkg).putExtra("grant",key);
            }
            void clearTimers(){
                ui.removeCallbacks(retry);
                ui.removeCallbacks(timeout);
            }
            void dispatch(){
                if(!bound){
                    try{bound=app.bindService(endpoint,this,Context.BIND_AUTO_CREATE);}
                    catch(RuntimeException unavailable){bound=false;}
                    if(!bound)trace("bind-rejected",stamp);
                }else if(remote!=null)send(offer);
                if(options!=null)try{app.sendBroadcast(offer,null,options);}
                catch(RuntimeException unavailable){trace("broadcast-rejected",stamp);}
            }
            boolean send(Intent data){
                if(remote==null)return false;
                Message msg=Message.obtain();
                msg.replyTo=ack;
                msg.setData(new Bundle(data.getExtras()));
                try{remote.send(msg);return true;}catch(RemoteException unavailable){return false;}
            }
            @Override public void onServiceConnected(ComponentName name,IBinder endpoint){
                if(!bound || delivery.done){unbind();return;}
                remote=new Messenger(endpoint);
                trace(send(offer)?"sent":"send failed",stamp);
            }
            @Override public void onServiceDisconnected(ComponentName name){remote=null;}
            @Override public void onBindingDied(ComponentName name){unbind();}
            @Override public void onNullBinding(ComponentName name){unbind();}
            void unbind(){
                if(!bound)return;
                bound=false;
                remote=null;
                try{app.unbindService(this);}catch(RuntimeException ignored){}
            }
            void cancel(){
                delivery.done=true;
                clearTimers();
                Intent stop=new Intent(live).putExtra("cancel",true);
                if(!send(stop) && options!=null)try{app.sendBroadcast(stop,null,options);}catch(RuntimeException ignored){}
                unbind();
            }
        }
        Request request=new Request();
        request.dispatch();
        ui.postDelayed(request.retry,RETRY_MS);
        ui.postDelayed(request.timeout,DELIVERY_MS+200);
        return request::cancel;
    }
    static void debug(String event){
        if(android.util.Log.isLoggable("LinkChoiceFocus",android.util.Log.DEBUG))
            android.util.Log.d("LinkChoiceFocus",event);
    }
    private static void trace(String event,long stamp){
        if(android.util.Log.isLoggable("LinkChoiceFocus",android.util.Log.DEBUG))
            android.util.Log.d("LinkChoiceFocus",event+" "+((SystemClock.elapsedRealtimeNanos()-stamp)/1000000L)+"ms");
    }
    private static final class Reply {
        final Messenger ack;
        final ResultReceiver legacy;
        Reply(Intent i,Messenger serviceReply){
            IBinder endpoint=serviceReply==null?i.getExtras().getBinder("ack"):null;
            ack=serviceReply!=null?serviceReply:(endpoint==null?null:new Messenger(endpoint));
            // Hosts that have not restarted since the APK update still send v1.8 offers.
            legacy=ack==null && Build.VERSION.SDK_INT>=34?i.getParcelableExtra("reply",ResultReceiver.class):null;
        }
        void send(int code){
            if(code!=POSTED)debug("reply "+code);
            if(ack!=null){
                try{ack.send(Message.obtain(null,code));}catch(RemoteException ignored){debug("reply failed");}
            }else if(legacy!=null && code!=TRANSIENT)legacy.send(code,null);
        }
    }
    @Override public void onReceive(Context ctx,Intent i){
        if(Build.VERSION.SDK_INT<34)return;
        receive(ctx,i,getSentFromPackage(),getSentFromUid(),"broadcast",null);
    }
    static void receive(Context ctx,Intent i,String sender,int uid,String via,Messenger serviceReply){
        String stage="sender";
        Reply report=null;
        try{
            SharedPreferences p=ctx.getSharedPreferences("dashboard",0);
            if(sender==null){debug(via+" no sender");return;}
            if(!Arrays.asList(p.getString(RouteOptions.SOURCES,"").split(",")).contains(sender)){
                debug(via+" outside scope");return;
            }
            ApplicationInfo caller=ctx.getPackageManager().getApplicationInfo(sender,0);
            if(!caller.enabled || caller.uid!=uid){debug(via+" invalid uid");return;}
            long stamp=i.getLongExtra("stamp",0);
            long now=SystemClock.elapsedRealtimeNanos();
            if(stamp<=0 || stamp>now){debug(via+" invalid stamp");return;}
            trace(via+" received",stamp);
            NotificationManager nm=ctx.getSystemService(NotificationManager.class);
            if(i.getBooleanExtra("cancel",false)){
                if(tickets.cancel(sender,stamp))nm.cancel(ID);
                return;
            }
            stage="reply";
            report=new Reply(i,serviceReply);
            if(report.ack==null && report.legacy==null){debug(via+" no reply");return;}
            String target=i.getStringExtra("pkg");
            if(tickets.current(sender,stamp)){report.send(POSTED);return;}
            if(!tickets.accepts(sender,stamp,now)){report.send(STALE);return;}
            stage="access";
            RouteOptions.Popup settings=new RouteOptions.Popup(p.getString(RouteOptions.POPUP,RouteOptions.STANDARD));
            if(settings.style==0 || !RuleBook.copyAllowed(ctx,target)){
                trace("unavailable",stamp);report.send(DENIED);return;
            }
            if(!nm.areNotificationsEnabled()){report.send(PERMISSION);return;}
            int style=settings.style;
            if(RouteOptions.island(style)){
                if(CopySurface.detect(ctx)!=CopySurface.XIAOMI)style=RouteOptions.NOTIFICATION;
                else if(!p.getBoolean("nativeIsland",false)){
                    Boolean ready=supported(ctx);
                    if(ready==null){trace("focus-unknown",stamp);report.send(TRANSIENT);return;}
                    if(!ready){trace("focus-disabled",stamp);report.send(PERMISSION);return;}
                    p.edit().putBoolean("nativeIsland",true).apply();
                }
            }
            if(style==RouteOptions.LIVE && !Boolean.TRUE.equals(CopySurface.liveAllowed(ctx)))
                style=RouteOptions.NOTIFICATION;
            boolean english="en".equals(p.getString("language","zh"));
            stage="action";
            PackageManager pm=ctx.getPackageManager();
            PendingIntent open=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("open",PendingIntent.class):i.getParcelableExtra("open");
            Intent launch=open==null?pm.getLaunchIntentForPackage(target):null;
            // Only the scoped foreground app can supply its own one-shot activity action.
            if(open!=null && (!sender.equals(open.getCreatorPackage()) || uid!=open.getCreatorUid()
                    || (Build.VERSION.SDK_INT>=31 && (!open.isImmutable() || !open.isActivity())))){
                report.send(DENIED);return;
            }
            if(open==null && launch==null){report.send(DENIED);return;}
            stage="artwork";
            ApplicationInfo app=pm.getApplicationInfo(target,0);
            if(!app.enabled){report.send(DENIED);return;}
            String name=app.loadLabel(pm).toString();
            String label=english?"Open "+name:"打开 "+name;
            Drawable icon=app.loadIcon(pm);
            Bitmap image=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
            icon.setBounds(0,0,96,96);icon.draw(new Canvas(image));
            stage="channel";
            boolean island=RouteOptions.island(style);
            String channelId=channel(style);
            NotificationChannel channel=nm.getNotificationChannel(channelId);
            if(channel==null){
                String title=island?(english?"Copy actions":"复制跳转"):(english?"Copy notifications":"复制通知");
                channel=new NotificationChannel(channelId,title,island?NotificationManager.IMPORTANCE_LOW:NotificationManager.IMPORTANCE_DEFAULT);
                if(!island){channel.setSound(null,null);channel.enableVibration(false);}
                nm.createNotificationChannel(channel);
            }else if(channel.getImportance()==NotificationManager.IMPORTANCE_NONE){report.send(PERMISSION);return;}
            if(open==null)open=PendingIntent.getActivity(ctx,ID,launch,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder builder=new Notification.Builder(ctx,channelId).setContentTitle(label).setContentIntent(open)
                    .setAutoCancel(true).setOnlyAlertOnce(true).setLocalOnly(true).setVisibility(Notification.VISIBILITY_SECRET)
                    .setSmallIcon(island?ctx.getApplicationInfo().icon:ctx.getResources().getIdentifier("ic_link_foreground","drawable",ctx.getPackageName()))
                    .setLargeIcon(image).setTimeoutAfter(settings.seconds*1000L);
            if(island)builder.addExtras(xiaomiExtras(ctx,image,label,open,settings.seconds));
            else if(style==RouteOptions.LIVE){
                // Real, user-selected confirmation countdown. Android renders
                // the timer without updates, a foreground service or polling.
                Bundle extras=new Bundle();
                extras.putBoolean("android.requestPromotedOngoing",true);
                builder.setContentText(english?"Time left to open":"剩余确认时间")
                        .setWhen(System.currentTimeMillis()+settings.seconds*1000L)
                        .setUsesChronometer(true).setChronometerCountDown(true)
                        .setOngoing(true).addExtras(extras);
            }else builder.setContentText(english?"Tap to open the copied item":"轻点处理刚复制的内容");
            Notification notice=builder.build();
            if(!tickets.accepts(sender,stamp,SystemClock.elapsedRealtimeNanos())){report.send(DENIED);return;}
            stage="notify";
            String grant=i.getStringExtra("grant");
            nm.notify(ID,notice);
            tickets.posted(sender,stamp);
            remember(grant,target,settings.seconds);
            trace(via+" posted "+style,stamp);
            report.send(POSTED);
        }catch(Exception failure){
            if(android.util.Log.isLoggable("LinkChoiceFocus",android.util.Log.DEBUG))
                android.util.Log.d("LinkChoiceFocus",via+" "+stage+" "+failure.getClass().getSimpleName());
            if(report!=null)report.send(TRANSIENT);
        }
    }

    static Bundle xiaomiExtras(Context ctx,Bitmap image,String label,PendingIntent open,int seconds)
            throws org.json.JSONException {
        String key="miui.focus.pic_target";
        JSONObject pic=new JSONObject().put("type",1).put("pic",key);
        JSONObject caption=new JSONObject().put("title",label);
        JSONObject big=new JSONObject().put("imageTextInfoLeft",new JSONObject().put("type",1).put("picInfo",pic).put("textInfo",caption));
        // The OS still needs artwork for its collapsed state when the expanded card closes.
        JSONObject island=new JSONObject().put("islandProperty",1).put("islandTimeout",seconds).put("bigIslandArea",big)
                .put("smallIslandArea",new JSONObject().put("picInfo",pic));
        JSONObject param=new JSONObject().put("protocol",3).put("business","linkchoice")
                .put("ticker",label).put("tickerPic",key).put("tickerPicDark",key)
                .put("iconTextInfo",new JSONObject().put("title",label)
                        .put("animIconInfo",new JSONObject().put("type",0).put("src",key).put("srcDark",key))
                        .put("picInfo",pic))
                .put("enableFloat",true).put("updatable",true).put("reopen","reopen")
                .put("param_island",island).put("islandFirstFloat",true)
                .put("timeout",1);
        Bundle extras=new Bundle(),pics=new Bundle();
        pics.putParcelable(key,android.graphics.drawable.Icon.createWithBitmap(image));
        extras.putBundle("miui.focus.pics",pics);
        extras.putString("miui.focus.param",new JSONObject().put("param_v2",param).toString());
        // The expanded focus card has its own layout, independent of the small/large summaries.
        int layout=ctx.getResources().getIdentifier("focus_target","layout",ctx.getPackageName());
        if(layout!=0){
            android.widget.RemoteViews expanded=new android.widget.RemoteViews(ctx.getPackageName(),layout);
            expanded.setImageViewBitmap(android.R.id.icon,image);
            expanded.setTextViewText(android.R.id.text1,label);
            expanded.setOnClickPendingIntent(android.R.id.content,open);
            extras.putParcelable("miui.focus.rv.island.expand",expanded);
        }
        return extras;
    }
}
