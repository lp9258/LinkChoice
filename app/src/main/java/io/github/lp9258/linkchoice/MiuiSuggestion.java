package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.app.Application;
import android.app.BroadcastOptions;
import android.content.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.ImageView;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Optional HyperOS adapter. Only an existing browser suggestion in Xiaomi's bubble
 * process can be updated. The source keeps the URL, clipboard text and launch action. */
final class MiuiSuggestion {
    static final String PACKAGE="com.xiaomi.aicr";
    private static final String OFFER="io.github.lp9258.linkchoice.action.COPY_TARGET";
    private static final String ONLINE=OFFER+".ONLINE";
    private static final int LIFETIME=30000;
    private static final int JOIN_WINDOW=7000;
    private static final int OPEN=1, RECEIVED=2, READY=3, CONFIRM=4, CANCEL=5, SHOWN=6, HIDDEN=7;

    // No clipboard payload leaves the source. A reply is usable for just one foreground copy.
    static Runnable offer(Activity source,String target,BooleanSupplier valid,Runnable action,
                          Runnable shown,Runnable hidden){
        long created=SystemClock.elapsedRealtime();
        boolean[] acknowledged={false};
        Messenger[] remote={null};
        boolean[] cancelled={false};
        Context app=source.getApplicationContext();
        BroadcastReceiver[] startup={null};
        Handler retries=new Handler(Looper.getMainLooper());
        Runnable unregister=()->{
            retries.removeCallbacksAndMessages(null);
            if(startup[0]==null)return;
            try{app.unregisterReceiver(startup[0]);}catch(RuntimeException ignored){}
            startup[0]=null;
        };
        Runnable cancel=()->{
            if(cancelled[0])return;
            cancelled[0]=true;
            unregister.run();
            if(remote[0]!=null)send(remote[0],CANCEL,created,0,null);
        };
        Handler callback=new Handler(Looper.getMainLooper(),message->{
            if(message.what==RECEIVED || message.what==READY){
                if(message.replyTo==null)return true;
                remote[0]=message.replyTo;
                if(cancelled[0] || !valid.getAsBoolean()){
                    send(remote[0],CANCEL,created,0,null);
                    return true;
                }
                acknowledged[0]=true;
                unregister.run();
                if(message.what==READY && SystemClock.elapsedRealtime()-created<=JOIN_WINDOW)
                    send(remote[0],CONFIRM,created,message.arg1,null);
            }else if(message.what==SHOWN && !cancelled[0] && valid.getAsBoolean()){
                shown.run();
            }else if(message.what==HIDDEN && !cancelled[0]){
                cancelled[0]=true;
                hidden.run();
            }else if(message.what==OPEN && !cancelled[0] && valid.getAsBoolean()
                    && SystemClock.elapsedRealtime()-created<LIFETIME){
                cancelled[0]=true;
                action.run();
            }
            return true;
        });
        Intent offer=new Intent(OFFER).setPackage(PACKAGE)
                .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY|Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra("target",target).putExtra("created",created)
                .putExtra("action",new Messenger(callback));
        BroadcastOptions options=BroadcastOptions.makeBasic();
        options.setShareIdentityEnabled(true);
        Runnable deliver=()->{
            if(acknowledged[0] || cancelled[0] || !valid.getAsBoolean()
                    || SystemClock.elapsedRealtime()-created>JOIN_WINDOW)return;
            try {source.sendBroadcast(offer,null,options.toBundle());}
            catch(RuntimeException ignored){}
        };
        // On cold start the adapter announces readiness as soon as its scope is loaded.
        // Listen only during this request, so a late service does not need a polling loop.
        startup[0]=new BroadcastReceiver(){
            @Override public void onReceive(Context context,Intent intent){
                if(PACKAGE.equals(getSentFromPackage()))deliver.run();
            }
        };
        try{app.registerReceiver(startup[0],new IntentFilter(ONLINE),Context.RECEIVER_EXPORTED);}
        catch(RuntimeException ignored){startup[0]=null;}
        deliver.run();
        for(int ms:new int[]{450,1200,2100,3100,4900,6300})retries.postDelayed(deliver,ms);
        retries.postDelayed(unregister,JOIN_WINDOW);
        return cancel;
    }

    private static boolean send(Messenger to,int what,long time,int view,Messenger reply){
        Message msg=Message.obtain(null,what,view,0);
        msg.replyTo=reply;
        msg.getData().putLong("time",time);
        try{to.send(msg);return true;}
        catch(RemoteException | RuntimeException ignored){return false;}
    }

    static void install(){
        Hooks.findAndHookMethod(Application.class,"attach",Context.class,new Hooks.Callback(){
            @Override protected void after(Hooks.Call call){
                Context context=(Context)call.args[0];
                LiveScope.listen(context);
                new MiuiSuggestion().listen(context);
            }
        });
    }

    private WeakReference<ViewGroup> current=new WeakReference<>(null);
    private long attached,created;
    private String target;
    private Messenger callback;
    private TextView title;
    private ImageView icon;
    private CharSequence originalTitle;
    private Drawable originalIcon;
    private String applied;
    private float startX,startY;
    private boolean tracking;

    private int windowId;
    private boolean confirmed,requested,consumed,presented;
    private long requestTime;
    private final HostRuleSync sync=new HostRuleSync();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Messenger replies=new Messenger(new Handler(Looper.getMainLooper(),msg->{
        if(msg.getData().getLong("time")!=created || callback==null)return true;
        if(msg.what==CANCEL)clearOffer();
        else if(msg.what==CONFIRM && msg.arg1==windowId && requested && fresh()){
            confirmed=true;
            ViewGroup group=current.get();
            if(group!=null)apply(group);
        }
        return true;
    }));

    private boolean fresh(){
        return SystemClock.elapsedRealtime()-created<=JOIN_WINDOW;
    }
    private void clearOffer(){
        if(presented && callback!=null){
            send(callback,HIDDEN,created,windowId,null);
        }
        presented=false;
        restore();
        callback=null;
        requested=confirmed=consumed=false;
    }

    private void listen(Context context){
        context.registerReceiver(new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent offer){
                try{accept(offer,getSentFromPackage());}
                catch(RuntimeException | LinkageError ignored){ /* leave the system suggestion unchanged */ }
            }
            private void accept(Intent offer,String sender){
                if(sender==null)return;
                sync.refresh();
                if(!RouteOptions.sources.contains(sender))return;
                String pkg=offer.getStringExtra("target");
                long time=offer.getLongExtra("created",0);
                long age=SystemClock.elapsedRealtime()-time;
                if(age<0 || age>JOIN_WINDOW || time<=created)return;
                boolean matched=false;
                for(RuleBook.Rule rule:RuleBook.hostRules){
                    if(rule.enabled && rule.copy && rule.pkg.equals(pkg)){matched=true;break;}
                }
                if(!matched)return;
                Messenger action=offer.getParcelableExtra("action",Messenger.class);
                if(action==null || !send(action,RECEIVED,time,0,replies))return;
                clearOffer();
                created=time;
                callback=action;
                target=pkg;
                ViewGroup group=current.get();
                if(group!=null)apply(group);
                main.postDelayed(()->{
                    if(created==time && title==null)clearOffer();
                },JOIN_WINDOW+100-age);
                main.postDelayed(()->{
                    if(created==time)clearOffer();
                },LIFETIME-age);
            }
        },new IntentFilter(OFFER),Context.RECEIVER_EXPORTED);
        sync.afterInitialLoad(()->{
            BroadcastOptions options=BroadcastOptions.makeBasic();
            options.setShareIdentityEnabled(true);
            for(String pkg:RouteOptions.sources){
                if(pkg.isEmpty() || PACKAGE.equals(pkg))continue;
                try{
                    context.sendBroadcast(new Intent(ONLINE).setPackage(pkg)
                            .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY|Intent.FLAG_RECEIVER_FOREGROUND),
                            null,options.toBundle());
                }catch(RuntimeException ignored){}
            }
        });
        Hooks.findAndHookMethod("android.view.WindowManagerImpl",null,"addView",View.class,ViewGroup.LayoutParams.class,new Hooks.Callback(){
            @Override protected void after(Hooks.Call call){
                if(!call.completed || !(call.args[1] instanceof WindowManager.LayoutParams))return;
                WindowManager.LayoutParams lp=(WindowManager.LayoutParams)call.args[1];
                if(!"com.xiaomi.aicr.bubble.collapsed".contentEquals(lp.getTitle()))return;
                View root=(View)call.args[0];
                long now=SystemClock.elapsedRealtime();
                root.post(()->attach(root,now));
            }
        });
        // Only handle a tap inside the identified, currently bound copy button.
        Hooks.findAndHookMethod(ViewGroup.class,"dispatchTouchEvent",MotionEvent.class,new Hooks.Callback(){
            @Override protected void before(Hooks.Call call){
                if(call.thisObject!=current.get() || title==null || callback==null)return;
                if(!applied.contentEquals(title.getText())){restore();return;}
                MotionEvent event=(MotionEvent)call.args[0];
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        tracking=true;startX=event.getX();startY=event.getY();break;
                    case MotionEvent.ACTION_CANCEL:
                        tracking=false;break;
                    case MotionEvent.ACTION_UP:
                        float slop=ViewConfiguration.get(title.getContext()).getScaledTouchSlop();
                        if(tracking && Math.hypot(event.getX()-startX,event.getY()-startY)<slop){
                            if(!consumed)consumed=send(callback,OPEN,created,windowId,null);
                        }
                        tracking=false;break;
                }
                call.setResult(true);
            }
        });
    }
    private View byId(View root,String name){
        int id=root.getResources().getIdentifier(name,"id",PACKAGE);
        return id==0?null:root.findViewById(id);
    }
    private void attach(View root,long time){
        View container=byId(root,"bubble_container");
        if(!(container instanceof ViewGroup) || !root.isAttachedToWindow())return;
        ViewGroup group=(ViewGroup)container;
        if(current.get()==group)return;
        restore();
        windowId++;
        requested=confirmed=false;
        current=new WeakReference<>(group);
        attached=time;
        // HyperOS may set or rewrite the browser caption after the window has appeared.
        ViewTreeObserver.OnPreDrawListener redraw=()->{
            apply(group);
            if(group!=current.get() || callback==null)return true;
            // During confirmation avoid displaying an intermediate browser label for a frame.
            if(requested && !confirmed && SystemClock.elapsedRealtime()-requestTime<85){
                group.postInvalidateOnAnimation();
                return false;
            }
            if(title!=null && !presented && title.isShown() && applied.contentEquals(title.getText())){
                presented=send(callback,SHOWN,created,windowId,null);
            }
            return true;
        };
        group.getViewTreeObserver().addOnPreDrawListener(redraw);
        group.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View view){}
            @Override public void onViewDetachedFromWindow(View view){
                group.removeOnAttachStateChangeListener(this);
                if(group.getViewTreeObserver().isAlive())
                    group.getViewTreeObserver().removeOnPreDrawListener(redraw);
                if(current.get()!=group)return;
                if(title!=null || consumed)clearOffer();
                current.clear();
            }
        });
        apply(group);
    }

    private static boolean browserLabel(CharSequence value){
        String caption=value.toString().trim();
        return (caption.startsWith("在") && caption.endsWith("中打开"))
                || caption.toLowerCase(Locale.ROOT).startsWith("open in ");
    }
    private Drawable replacement;
    private void apply(ViewGroup group){
        if(group!=current.get() || !group.isAttachedToWindow() || callback==null)return;
        if(title!=null){
            if(!applied.contentEquals(title.getText())){
                if(!browserLabel(title.getText()))return;
                originalTitle=title.getText();
                title.setText(applied);
            }
            if(icon.getDrawable()!=replacement){
                originalIcon=icon.getDrawable();
                icon.setImageDrawable(replacement);
            }
            return;
        }
        if(!fresh() || attached<created-350 || attached-created>JOIN_WINDOW || consumed)return;
        View label=byId(group,"bubble_title"),image=byId(group,"bubble_icon");
        if(!(label instanceof TextView) || !(image instanceof ImageView))return;
        TextView text=(TextView)label;
        if(!browserLabel(text.getText()))return;
        if(!confirmed){
            if(!requested){
                requestTime=SystemClock.elapsedRealtime();
                requested=send(callback,READY,created,windowId,replies);
            }
            return;
        }
        try{
            android.content.pm.PackageManager pm=group.getContext().getPackageManager();
            CharSequence name=target;
            replacement=null;
            for(RuleBook.Rule rule:RuleBook.hostRules)if(rule.copy && rule.enabled && target.equals(rule.pkg)){
                if(rule.label!=null && !rule.label.isEmpty())name=rule.label;
                replacement=TargetIcon.get(group.getContext(),rule.thumbnail);
                break;
            }
            if(replacement==null)try{
                android.content.pm.ApplicationInfo app=pm.getApplicationInfo(target,0);
                name=app.loadLabel(pm);replacement=TargetIcon.local(group.getContext(),app);
            }catch(Exception ignored){}
            if(replacement==null)replacement=TargetIcon.letter(group.getContext(),name.toString());
            originalTitle=text.getText();
            icon=(ImageView)image;originalIcon=icon.getDrawable();
            applied=RuleBook.t("在 "+name+" 中打开","Open in "+name);
            title=text;
            title.setText(applied);icon.setImageDrawable(replacement);
        }catch(Exception unavailable){clearOffer();}
    }
    private void restore(){
        if(title!=null && applied.contentEquals(title.getText())){
            title.setText(originalTitle);icon.setImageDrawable(originalIcon);
        }
        tracking=false;title=null;icon=null;originalTitle=null;originalIcon=null;replacement=null;
    }
}