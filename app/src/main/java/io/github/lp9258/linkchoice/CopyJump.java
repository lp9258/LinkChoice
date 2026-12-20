package io.github.lp9258.linkchoice;

import android.app.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Rect;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** React only to this foreground process's successful text copies, never poll the clipboard. */
final class CopyJump implements Application.ActivityLifecycleCallbacks {
    private static final int CLAIM=0x6c430123, WINDOW=0x6c430124;
    private static final ThreadLocal<Boolean> automatic=new ThreadLocal<>();
    private static final Pattern ADDRESS=Pattern.compile(
            "(?i)(?<![a-z0-9_@.\\-])(?:https?://)?(?:[a-z0-9-]{1,63}\\.){1,127}[a-z]{2,63}(?::[0-9]{1,5})?(?:[/?#][^\\s\\p{Z}<>【】「」，。！；、]*)?");
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile WeakReference<Activity> foreground=new WeakReference<>(null);
    private PopupWindow popup;
    private int generation;
    private Runnable cancelSuggestion,cancelIsland;
    private Presentation presentation;
    private long nextIslandHint;

    /** Once paired, only the system window ending (or the host leaving) hides the chip.
     * A fallback timer must never cut the native display short or resurrect a dismissed chip. */
    static final class Presentation {
        private Runnable show,hide;
        private boolean visible,paired,done,pressed,pendingHide;
        Presentation(Runnable show,Runnable hide){this.show=show;this.hide=hide;}
        void display(boolean withSystem){
            if(done)return;
            if(withSystem)paired=true;
            if(visible)return;
            visible=true;
            show.run();
            show=null;
        }
        void press(){if(!done)pressed=true;}
        void release(){
            pressed=false;
            if(pendingHide)end();
        }
        void hideWhenReleased(){
            if(pressed)pendingHide=true;
            else end();
        }
        void expireSolo(){if(!paired)hideWhenReleased();}
        void end(){
            if(done)return;
            done=true;
            if(visible)hide.run();
            show=hide=null;
        }
    }
    private void invalidateCopy(){
        ++generation;
        if(presentation!=null){presentation.end();presentation=null;}
        dismiss();
    }

    static class Match {
        final RuleBook.Rule rule; final Uri url;
        Match(RuleBook.Rule r,Uri u) {rule=r;url=u;}
    }
    static Match match(List<RuleBook.Rule> rules,String value) {
        if (value==null || value.isEmpty() || value.length()>32768) return null;
        RuleBook.Rule keyword=null,combined=null;
        boolean haveDomains=false;
        for(RuleBook.Rule r:rules) {
            if(!r.enabled || !r.copy) continue;
            if (r.literal==null) haveDomains=true;
            else if(r.composite()){
                if(r.containsTerms(value) && (combined==null || r.terms.length>combined.terms.length))combined=r;
            }
            else if(value.contains(r.literal) && (keyword==null || r.literal.length()>keyword.literal.length())) keyword=r;
        }
        if(combined!=null)return new Match(combined,null);
        if (haveDomains) {
            Matcher urls=ADDRESS.matcher(value);
            for(int i=0;i<32 && urls.find();i++){
                String part=urls.group().replaceFirst("[.,!;）)\\]]+$","");
                Uri u=WebRoute.webUri(WebRoute.QQ,part);
                if (u==null || u.getEncodedUserInfo()!=null) continue;
                RuleBook.Rule hit=RuleBook.match(rules,part,u,true);
                if (hit!=null) return new Match(hit,u);
            }
        }
        return keyword==null?null:new Match(keyword,null);
    }

    static void writeFallback(Context context,String payload) {
        automatic.set(true);
        try {context.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("LinkChoice",payload));}
        finally {automatic.remove();}
    }

    static void install(Application app) {
        CopyJump jump=new CopyJump();
        app.registerActivityLifecycleCallbacks(jump);
        Hooks.findAndHookMethod(ClipboardManager.class,"setPrimaryClip",ClipData.class,new Hooks.Callback(){
            @Override protected void after(Hooks.Call c) {
                if (!c.completed || c.args[0]==null) return;
                WeakReference<Activity> session=jump.foreground;
                if(session.get()==null)return;
                boolean enabled=false;
                for(RuleBook.Rule rule:RuleBook.hostRules)if(rule.copy && rule.enabled){enabled=true;break;}
                if(!enabled){jump.ui.post(jump::invalidateCopy);return;}
                ClipData clip=(ClipData)c.args[0];
                if(automatic.get()!=null || clip.getItemCount()!=1){jump.ui.post(jump::invalidateCopy);return;}
                PersistableBundle extra=clip.getDescription().getExtras();
                if (extra!=null && extra.getBoolean("android.content.extra.IS_SENSITIVE",false)){jump.ui.post(jump::invalidateCopy);return;}
                CharSequence text=clip.getItemAt(0).getText();
                if(text==null || text.length()==0 || text.length()>32768){jump.ui.post(jump::invalidateCopy);return;}
                String value=text.toString();
                jump.ui.post(()->{
                    if(jump.foreground!=session)return;
                    try{jump.onCopy(value);}
                    catch(RuntimeException | LinkageError unavailable){jump.invalidateCopy();}
                });
            }
        });
    }
    private void onCopy(String text) {
        Activity a=foreground.get();
        if(a==null || a.isFinishing() || a.isDestroyed()) return;
        View root=a.getWindow().getDecorView();
        long now=SystemClock.elapsedRealtime();
        // Different class loaders in the same host must share a single claim and a single chip.
        Object prior=root.getTag(CLAIM);
        if(prior instanceof long[]){
            long[] event=(long[])prior;
            if(event.length==2 && now-event[0]<700 && event[1]==text.hashCode())return;
        }
        long[] event=new long[]{now,text.hashCode()};
        root.setTag(CLAIM,event);
        root.postDelayed(()->{if(root.getTag(CLAIM)==event)root.setTag(CLAIM,null);},750);
        Object visible=root.getTag(WINDOW);
        if(visible instanceof PopupWindow)((PopupWindow)visible).dismiss();
        invalidateCopy();
        Match hit=match(RuleBook.hostRules,text);
        if(hit==null || hit.rule.pkg.equals(a.getPackageName())) return;
        try {
            RouteOptions.Popup options=RouteOptions.popup;
            boolean notification=options.style!=RouteOptions.ICON;
            AppRoute route=notification?AppRoute.forIsland(a,hit.url,hit.rule):null;
            int ticket=generation;
            Runnable open=()->{
                if(ticket!=generation || foreground.get()!=a || a.isDestroyed() || a.isFinishing())return;
                invalidateCopy();
                AppRoute destination=AppRoute.find(a,text,hit.url,hit.rule);
                if(destination!=null)destination.open(a,true);
                else Toast.makeText(a,RuleBook.t("未能启动目标应用","Cannot open app"),Toast.LENGTH_SHORT).show();
            };
            Presentation pair=new Presentation(()->{
                if(ticket!=generation || foreground.get()!=a)return;
                Presentation shown=presentation;
                Runnable expire=()->ui.postDelayed(shown::expireSolo,options.seconds*1000L);
                Runnable icon=()->{
                    if(shown.done || ticket!=generation || foreground.get()!=a)return;
                    try{
                        AppRoute preview=AppRoute.preview(a,text,hit.url,hit.rule);
                        if(preview!=null){show(a,preview,open,shown);expire.run();}
                    }catch(RuntimeException ignored){}
                };
                if(notification){
                    // Keep the selected delivery method even during a cold start.
                    java.util.function.IntConsumer unavailable=reason->{
                        if(shown.done || ticket!=generation || foreground.get()!=a)return;
                        long time=SystemClock.elapsedRealtime();
                        if(time<nextIslandHint)return;
                        nextIslandHint=time+60000;
                        String hint=reason==IslandReceiver.PERMISSION
                                ?RuleBook.t("请在链选检查复制通知权限","Check copy notification permissions in LinkChoice.")
                                :reason==IslandReceiver.DENIED
                                ?RuleBook.t("请检查链选的复制规则和目标应用","Check the copy rule and target app in LinkChoice.")
                                :RuleBook.t("链选未响应，请打开链选后重试","LinkChoice did not respond. Open it and try again.");
                        Toast.makeText(a,hint,Toast.LENGTH_SHORT).show();
                    };
                    try{cancelIsland=IslandReceiver.request(a,hit.rule.pkg,route,expire,unavailable);}
                    catch(RuntimeException ignored){unavailable.accept(IslandReceiver.TRANSIENT);}
                }else icon.run();
            },this::dismiss);
            presentation=pair;
            // The local action is ready now. HyperOS may join later or not at all.
            pair.display(false);
            boolean system=options.style!=RouteOptions.NOTIFICATION && options.style!=RouteOptions.LIVE
                    && Build.VERSION.SDK_INT>=34 && RouteOptions.sources.contains(MiuiSuggestion.PACKAGE)
                    && (hit.url!=null || ADDRESS.matcher(text).find());
            if(system){
                try {
                    cancelSuggestion=MiuiSuggestion.offer(a,hit.rule.pkg,
                            ()->ticket==generation && !pair.done && foreground.get()==a && !a.isDestroyed() && !a.isFinishing(),
                            open,()->pair.display(true),()->ui.postDelayed(pair::hideWhenReleased,32));
                }catch(RuntimeException ignored){}
            }
            if(cancelSuggestion!=null)ui.postDelayed(pair::end,30000);
        } catch (RuntimeException ignored) { }
    }
    void dismiss() {
        if(cancelSuggestion!=null){cancelSuggestion.run();cancelSuggestion=null;}
        if(cancelIsland!=null){cancelIsland.run();cancelIsland=null;}
        if(popup!=null) {try {popup.dismiss();}catch(RuntimeException ignored){} popup=null;}
    }
    /** The settings sliders, preview and live action all use this window's safe area. */
    static final class IconArea {
        final Rect screen,visible;
        final int size,gap;
        final float density;
        IconArea(Rect screen,Rect visible,int size,int gap,float density){
            this.screen=screen;this.visible=visible;this.size=size;this.gap=gap;this.density=density;
        }
        // Round outwards so the first and last slider steps reach the exact edges.
        int minX(){return (int)Math.floor((visible.left+size/2-screen.centerX())/density);}
        int maxX(){return (int)Math.ceil((visible.right-size+size/2-screen.centerX())/density);}
        int minY(){return (int)Math.floor((visible.top+size/2-screen.centerY())/density);}
        int maxY(){return (int)Math.ceil((visible.bottom-size+size/2-screen.centerY())/density);}
    }

    static IconArea iconArea(View root,int sizeDp){
        if(!root.isAttachedToWindow())return null;
        float dp=root.getResources().getDisplayMetrics().density;
        int[] xy=new int[2];root.getLocationOnScreen(xy);
        Rect screen=new Rect(xy[0],xy[1],xy[0]+root.getWidth(),xy[1]+root.getHeight());
        Rect visible=new Rect();root.getWindowVisibleDisplayFrame(visible);
        if(!visible.intersect(screen))return null;
        WindowInsets insets=root.getRootWindowInsets();
        if(insets!=null && Build.VERSION.SDK_INT>=30){
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            if(!visible.intersect(screen.left+bars.left,screen.top+bars.top,screen.right-bars.right,screen.bottom-bars.bottom))return null;
        }
        int gap=Math.round(dp*7);
        visible.inset(gap,gap);
        if(visible.width()<dp*35 || visible.height()<dp*50)return null;
        int size=Math.min(Math.min(visible.width(),visible.height()),Math.round(sizeDp*dp));
        return new IconArea(screen,visible,size,gap,dp);
    }

    static Rect iconBounds(View root,RouteOptions.Popup options){
        return iconBounds(root,options.size,options.style==RouteOptions.ICON && options.custom,options.x,options.y);
    }
    static Rect iconBounds(View root,int sizeDp,boolean custom,int xDp,int yDp){
        IconArea area=iconArea(root,sizeDp);
        if(area==null)return null;
        Rect camera=null;
        if(!custom && Build.VERSION.SDK_INT>=28){
            WindowInsets insets=root.getRootWindowInsets();
            DisplayCutout cutout=insets==null?null:insets.getDisplayCutout();
            if(cutout!=null){
                for(Rect hole:cutout.getBoundingRects()){
                    if(!hole.isEmpty() && hole.top<cutout.getSafeInsetTop()){
                        camera=new Rect(hole);
                        camera.offset(area.screen.left,area.screen.top);
                        break;
                    }
                }
            }
        }
        return destination(area.visible,area.screen,camera,area.size,area.gap,custom,
                Math.round(xDp*area.density),Math.round(yDp*area.density));
    }

    static PopupWindow iconWindow(ImageView logo,Rect box){
        float dp=logo.getResources().getDisplayMetrics().density;
        if(Build.VERSION.SDK_INT>=29)logo.setForceDarkAllowed(false);
        logo.setImageTintList(null);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        GradientDrawable pill=new GradientDrawable();
        pill.setColor(0xFFFFFFFF);pill.setCornerRadius(box.width()*.25f);
        logo.setBackground(pill);logo.setClipToOutline(true);logo.setPadding(0,0,0,0);
        PopupWindow window=new PopupWindow(logo,box.width(),box.height(),false);
        window.setBackgroundDrawable(new ColorDrawable(0));window.setElevation(dp*2);window.setAnimationStyle(0);
        if(Build.VERSION.SDK_INT>=29)window.setTouchModal(false);
        window.setOutsideTouchable(false);
        window.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        return window;
    }

    void show(Activity a,AppRoute route,Runnable open,Presentation pair) {
        View root=a.getWindow().getDecorView();
        Rect box=iconBounds(root,RouteOptions.popup);
        if(box==null)return;
        int[] xy=new int[2];root.getLocationOnScreen(xy);
        ImageView content=new ImageView(a);
        if(route.icon!=null)content.setImageDrawable(route.icon);
        else content.setImageResource(android.R.drawable.ic_menu_view);
        content.setContentDescription(RuleBook.t("在 "+route.name+" 中打开","Open in "+route.name));
        PopupWindow window=iconWindow(content,box);
        content.setOnClickListener(v->{
            if(popup!=window)return;
            open.run();
        });
        // Android's regular View click may be posted after a concurrent native dismissal.
        // Keep this pointer sequence intact and dispatch a valid click synchronously on UP.
        content.setOnTouchListener(new View.OnTouchListener(){
            private boolean armed;
            @Override public boolean onTouch(View v,MotionEvent event){
                int action=event.getActionMasked();
                int slop=ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
                boolean inside=event.getX()>=-slop && event.getX()<v.getWidth()+slop
                        && event.getY()>=-slop && event.getY()<v.getHeight()+slop;
                switch(action){
                    case MotionEvent.ACTION_DOWN:
                        if(popup!=window)return false;
                        pair.press();
                        armed=true;
                        v.setPressed(true);
                        break;
                    case MotionEvent.ACTION_MOVE:
                    case MotionEvent.ACTION_POINTER_DOWN:
                        if(!inside || event.getPointerCount()!=1){
                            armed=false;
                            v.setPressed(false);
                        }
                        break;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_UP:
                        boolean click=armed && inside && action==MotionEvent.ACTION_UP;
                        armed=false;
                        v.setPressed(false);
                        try{if(click)v.performClick();}
                        finally{pair.release();}
                        break;
                }
                return true;
            }
        });
        window.setOnDismissListener(()->{
            pair.release();
            if(root.getTag(WINDOW)==window)root.setTag(WINDOW,null);
            if(popup==window){
                popup=null;
            }
        });
        window.showAtLocation(root,Gravity.LEFT|Gravity.TOP,box.left-xy[0],box.top-xy[1]);
        root.setTag(WINDOW,window);
        View panel=content.getRootView();
        if(panel.getLayoutParams() instanceof WindowManager.LayoutParams){
            WindowManager.LayoutParams lp=(WindowManager.LayoutParams)panel.getLayoutParams();
            lp.setTitle("LinkChoice.MessageAction");
            try{a.getWindowManager().updateViewLayout(panel,lp);}catch(RuntimeException ignored){}
        }
        popup=window;
    }
    static Rect destination(Rect area,Rect screen,Rect camera,int size,int gap,boolean custom,int dx,int dy){
        int center=custom?screen.centerX()+dx:camera!=null?camera.centerX():screen.centerX();
        int x=center-size/2;
        int y=custom?screen.centerY()+dy-size/2:camera!=null?camera.bottom+gap:area.top;
        x=Math.max(area.left,Math.min(x,area.right-size));
        y=Math.max(area.top,Math.min(y,area.bottom-size));
        return new Rect(x,y,x+size,y+size);
    }
    public void onActivityResumed(Activity a){foreground=new WeakReference<>(a);}
    public void onActivityPaused(Activity a){
        AppRoute.cancelPending(a);
        if(foreground.get()==a){invalidateCopy();foreground=new WeakReference<>(null);}
    }
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivityDestroyed(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
