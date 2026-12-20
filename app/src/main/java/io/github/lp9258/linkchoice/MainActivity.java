package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.*;
import io.github.libxposed.service.XposedService;
import static io.github.lp9258.linkchoice.RuleBook.t;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import java.util.Locale;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import static io.github.lp9258.linkchoice.DashboardArt.Icon;

public final class MainActivity extends Activity {
    private static final int HOME=0, APPS=1, RULES=2, SETTINGS=3;
    private String[] TABS;
    private String sourceQuery="", source, device=Build.MANUFACTURER+" "+Build.MODEL;
    private int sourceScroll, buildNumber;
    private boolean miuiBubble;
    private final Set<String> requests=new HashSet<>();
    private final Set<String> availableTargets=new HashSet<>();
    private final Runnable watchScope=new Runnable(){
        @Override public void run(){
            if(!resumed || tab!=APPS)return;
            if(ModuleApp.service!=null)try{
                Set<String> current=readScope(ModuleApp.service);
                if(!scope.equals(current)){reload();rebuild();}
            }catch(RuntimeException ignored){}
            root.postDelayed(this,2000);
        }
    };
    private Set<String> readScope(XposedService service) {
        Set<String> values=new TreeSet<>(service.getScope());
        values.remove(getPackageName());
        values.remove("android");
        values.remove("com.miui.rom");
        return values;
    }
    private void loadMarketName(){
        new Thread(()->{
            try {
                Process prop=new ProcessBuilder("/system/bin/getprop","ro.product.marketname").start();
                try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(prop.getInputStream()))){
                    String name=reader.readLine();
                    if(name!=null && !name.trim().isEmpty())runOnUiThread(()->{
                        device=name.trim();if(!isDestroyed()&&tab==HOME)rebuild();
                    });
                }
            }catch(Exception ignored){}
        },"LinkChoice device model").start();
    }

    private SharedPreferences prefs;
    private boolean copyTab, floating, syncing, checking, labOpen;
    private Contributor contributor;
    private int settingsScroll;
    private String group, framework="—";
    private final Set<String> scope=new HashSet<>();
    private final Map<String,String> apps=new LinkedHashMap<>();
    private int groupScroll;
    private boolean loadingApps;
    private String version;
    private int power;
    private int powerState(){
        if (Build.VERSION.SDK_INT>=28 && getSystemService(android.app.ActivityManager.class).isBackgroundRestricted()) return 2;
        if (getSystemService(PowerManager.class).isPowerSaveMode()) return 1;
        return 0;
    }
    private static final Icon[] ICONS = {Icon.HOME,Icon.APPS,Icon.RULES,Icon.SETTINGS};
    private String[] HOSTS;
    private static final String[] PACKAGES = {"",WebRoute.QQ,WebRoute.WECHAT,WebRoute.COOLAPK,WebRoute.TELEGRAM};
    private static final String SAMPLE = "github.com/lp9258/LinkChoice";
    private boolean dark, connected, synced, tested, compact;
    private int ink, muted, paper, canvas, accent, tint, border;
    private int tab, host, colorKey, theme;
    private LauncherIcon launcherIcon;
    private final Set<String> sourcesForStats=new HashSet<>();
    private boolean fromManager;
    private int[] scrollY = new int[4];
    private String input = SAMPLE;
    private List<RuleBook.Rule> rules;
    private FrameLayout root, wrap;
    private ScrollView scroll;
    private LinearLayout page;
    private DashboardArt.Dock dock;
    private EditText labInput;
    private LinearLayout result;
    private LiveScope liveScope;
    private boolean resumed;
    private ScopeRefresh refresh;
    private TextView responseNumber, ruleNumber, pullLabel;
    private String query="";
    private int responding = -1;

    @Override protected void onCreate(Bundle state) {
        prefs=getSharedPreferences("dashboard",MODE_PRIVATE);
        surface=CopySurface.detect(this);
        surface.prepare(prefs);
        RuleBook.options(prefs);
        fromManager=manager(getIntent());
        floating=prefs.getBoolean("floating",true);
        TABS=new String[]{t("首页","Home"),t("应用","Apps"),t("规则","Rules"),t("设置","Settings")};
        HOSTS=new String[]{t("普通网页","Web"),"QQ",t("微信","WeChat"),t("酷安","Coolapk"),"Telegram"};
        miuiBubble=Build.VERSION.SDK_INT>=34 && RuleBook.available(this,MiuiSuggestion.PACKAGE);
        theme=prefs.getInt("theme",0);
        dark=theme==2 || theme==0 && (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        try {
            android.content.pm.PackageInfo app=getPackageManager().getPackageInfo(getPackageName(),0);
            version=app.versionName;buildNumber=app.versionCode;
        }
        catch (PackageManager.NameNotFoundException ignored) {version="1.9";}
        compact=getResources().getConfiguration().screenHeightDp<700;
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        ink = dark ? 0xFFF2F5F7 : 0xFF172126;
        muted = dark ? 0xFFA4B2BD : 0xFF63717D;
        colorKey=Math.max(0,Math.min(Palette.DAY.length-1,prefs.getInt("colorKey",Palette.DEFAULT_COLOR)));
        launcherIcon=new LauncherIcon(this);
        String name=t("链选","LinkChoice");
        setTaskDescription(new ActivityManager.TaskDescription(name));
        accent=(dark?Palette.NIGHT:Palette.DAY)[colorKey];
        canvas=Palette.surface(accent,dark);
        paper=dark?Palette.mix(0xFF161A22,accent,.018f):0xFFFFFFFF;
        tint=Palette.tile(paper,accent,dark);
        border = dark ? 0xFF30363C : 0xFFEAEDF0;
        if (state != null) {
            if(state.getBoolean("contributors"))contributor=new Contributor();
            settingsScroll=state.getInt("settingsScroll");
            copyTab=state.getBoolean("copy");group=state.getString("group");labOpen=state.getBoolean("lab");tab=state.getInt("tab"); host=state.getInt("host"); tested=state.getBoolean("tested");
            input=state.getString("input",SAMPLE); query=state.getString("query","");
            if (state.getIntArray("scroll")!=null && state.getIntArray("scroll").length==4)scrollY=state.getIntArray("scroll");
            source=state.getString("source");sourceQuery=state.getString("sourceQuery","");
            sourceScroll=state.getInt("sourceScroll");groupScroll=state.getInt("groupScroll");
        }
        getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        root=new FrameLayout(this);
        root.setBackgroundColor(canvas);
        scroll=new ScrollView(this){
            private float down;
            private boolean pull;
            @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
                switch(e.getActionMasked()){
                    case android.view.MotionEvent.ACTION_DOWN:
                        down=e.getY();pull=tab==HOME && !canScrollVertically(-1);break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if(pull && !canScrollVertically(-1)){
                            float y=Math.min(dp(62),Math.max(0,(e.getY()-down)*.44f));
                            wrap.setTranslationY(y);pullLabel.setAlpha(Math.min(1f,y/dp(32)));
                            pullLabel.setText(y>=dp(38)?t("松开刷新","Release to refresh"):t("下拉刷新","Pull to refresh"));
                        }else pull=false;
                        break;
                    case android.view.MotionEvent.ACTION_CANCEL:
                    case android.view.MotionEvent.ACTION_UP:
                        boolean refreshNow=pull && e.getActionMasked()==android.view.MotionEvent.ACTION_UP && wrap.getTranslationY()>=dp(38);
                        if(wrap.getTranslationY()!=0){
                            wrap.animate().translationY(0).setDuration(180).start();
                            pullLabel.setAlpha(0);
                        }
                        pull=false;
                        if(refreshNow)post(()->{if(resumed&&tab==HOME){reload();render();resample();}});
                        break;
                }
                return super.dispatchTouchEvent(e);
            }
        };
        pullLabel=text("",13,accent,true);pullLabel.setGravity(Gravity.CENTER);pullLabel.setAlpha(0);
        root.addView(pullLabel,new FrameLayout.LayoutParams(-1,dp(38),Gravity.TOP));
        scroll.setVerticalScrollBarEnabled(false); scroll.setFillViewport(true);
        wrap=new FrameLayout(this);
        scroll.addView(wrap);
        root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        dock=new DashboardArt.Dock(this,scroll,dark,dp(33),accent); dock.setGravity(Gravity.CENTER); dock.setFloating(floating);
        dock.setPadding(dp(3),dp(3),dp(3),dp(3));
        root.addView(dock,new FrameLayout.LayoutParams(dp(344),dp(60),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        if (!floating) dock.getLayoutParams().width=-1;
        root.setOnApplyWindowInsetsListener((v,insets)->{
            root.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if (page==null) return;
            int available=r-l-root.getPaddingLeft()-root.getPaddingRight();
            if (available>0) {
                int width=Math.min(available,dp(600));
                if (page.getLayoutParams().width!=width) {
                    page.setLayoutParams(new FrameLayout.LayoutParams(width,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
                }
                int navWidth=Math.min(dp(344),Math.max(dp(120),available-dp(24)));
                if (floating && dock.getLayoutParams().width!=navWidth) {
                    FrameLayout.LayoutParams nav=(FrameLayout.LayoutParams)dock.getLayoutParams();
                    nav.width=navWidth; dock.setLayoutParams(nav);
                }
            }
        });
        ((FrameLayout.LayoutParams)dock.getLayoutParams()).bottomMargin=floating?dp(12):0;
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->dock.sceneChanged());
        wrap.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->dock.sceneChanged());
        setContentView(root);
        liveScope=new LiveScope(this,sourcesForStats,count->{responding=count; updateCounts();});
        refresh=new ScopeRefresh(this,this::resample);
        reload();
        render();
        loadMarketName();
        preloadApps();
        if(state!=null && state.getBoolean("islandSetup"))root.post(this::islandSetup);
        else if(state!=null && state.containsKey("supportCode")){
            int selected=state.getInt("supportCode");
            if(selected>=0 && selected<SupportCode.values().length)
                root.post(()->showSupport(SupportCode.values()[selected]));
        }
    }

    private static boolean manager(Intent i){
        return i!=null && (i.hasCategory("de.robv.android.xposed.category.MODULE_SETTINGS")
            || i.getComponent()!=null && i.getComponent().getClassName().endsWith(".MainActivity"));
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);fromManager=manager(intent);
        if(fromManager){source=group=null;labOpen=false;contributor=null;tab=HOME;scrollY[0]=0;reload();render();resample();}
    }

    private void resample() {
        root.removeCallbacks(watchScope);
        if(resumed && tab==APPS)root.postDelayed(watchScope,2000);
        liveScope.stop();
        if (resumed && tab==0) {
            responding=-1; updateCounts(); liveScope.start();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        root.post(this::askNotifications);
        ModuleApp.onChange=()->{reload(); rebuild(); resample();};
        boolean active=connected, shared=synced;
        Set<String> beforeTargets=new HashSet<>(availableTargets);
        int oldPower=power; Set<String> oldScope=new HashSet<>(scope);
        String previous=RuleBook.encode(rules);
        reload();
        boolean changed=!beforeTargets.equals(availableTargets);
        if(changed || resumedOnce)preloadApps();
        resumedOnce=true;
        if (changed || active!=connected || shared!=synced || oldPower!=power
                || !scope.equals(oldScope) || !previous.equals(RuleBook.encode(rules))) rebuild();
        resumed=true; resample();
    }
    @Override protected void onPause() {
        if(iconPreview!=null)iconPreview.hide();
        AppRoute.cancelPending(this);
        ModuleApp.onChange=null;
        resumed=false;
        root.removeCallbacks(watchScope);
        liveScope.stop();
        super.onPause();
    }
    private void updateCounts() {
        if (responseNumber==null) return;
        int enabled=0,total=0;
        for (RuleBook.Rule rule:rules) if (availableTargets.contains(rule.pkg)){total++;if(rule.enabled)enabled++;}
        responseNumber.setText((responding<0?"…":String.valueOf(Math.min(responding,sourcesForStats.size())))+"/"+sourcesForStats.size());
        ruleNumber.setText(enabled+"/"+total);
    }
    private void reload() {
        power=powerState();
        scope.clear();framework="—";
        XposedService service=ModuleApp.service;
        if (service!=null) try {
            scope.addAll(readScope(service));
            requests.removeAll(scope);
            prefs.edit().putString(RouteOptions.SOURCES,String.join(",",scope)).apply();
            framework=service.getFrameworkName()+" "+service.getFrameworkVersion()+" ("+service.getFrameworkVersionCode()+") API "+service.getApiVersion();
        } catch (RuntimeException ignored) { }
        sourcesForStats.clear();
        for(String p:scope)if(RuleBook.available(this,p))sourcesForStats.add(p);
        RuleBook.options(prefs);
        rules=RuleBook.local(this);
        availableTargets.clear();
        Set<String> checked=new HashSet<>();
        for(RuleBook.Rule rule:rules)if(checked.add(rule.pkg)&&RuleBook.available(this,rule.pkg))availableTargets.add(rule.pkg);
        SharedPreferences bridge=RuleBook.bridge(this);
        connected=bridge!=null;
        synced=RuleBook.publish(this,bridge,rules);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if(accessDialog!=null && accessDialog.isShowing())out.putBoolean("islandSetup",true);
        if(supportDialog!=null && supportDialog.isShowing())out.putInt("supportCode",selectedCode.ordinal());
        remember();
        out.putString("source",source);out.putString("sourceQuery",sourceQuery);
        out.putInt("sourceScroll",sourceScroll);out.putInt("groupScroll",groupScroll);
        out.putBoolean("contributors",contributor!=null);out.putInt("settingsScroll",settingsScroll);
        out.putBoolean("copy",copyTab);out.putString("group",group);out.putBoolean("lab",labOpen);out.putInt("tab",tab); out.putInt("host",host); out.putBoolean("tested",tested);
        out.putString("query",query); out.putString("input",input); out.putIntArray("scroll",scrollY);
    }
    private void remember() {
        scrollY[tab]=scroll.getScrollY();
        if (labInput!=null) input=labInput.getText().toString();
    }
    private void rebuild() { remember(); render(); }
    private void go(int next) {
        if (next==tab) {
            if (next==APPS && source!=null){source=null;scrollY[APPS]=sourceScroll;render();return;}
            if (next==RULES && group!=null) { closeGroup();return; }
            if (next==SETTINGS && contributor!=null) {contributor=null;scrollY[SETTINGS]=settingsScroll;render();return;}
            if (next==SETTINGS && labOpen) {labOpen=false; scrollY[SETTINGS]=settingsScroll; render();return;}
            scroll.smoothScrollTo(0,0); return;
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        remember(); tab=next; render(); resample();
    }
    @Override public void onBackPressed() {
        if(detailOpen()) go(tab);
        else if(fromManager)finish();
        else if (tab!=0) go(0); else finish();
    }
    private boolean detailOpen(){
        return tab==APPS && source!=null || tab==RULES && group!=null || tab==SETTINGS && (labOpen || contributor!=null);
    }
    private String heading(){
        if(tab==HOME)return "LinkChoice";
        if(tab==APPS && source!=null)return appLabel(source);
        if(tab==RULES)return group==null?t("目标应用","Target apps"):appLabel(group);
        if(tab==SETTINGS && contributor!=null)return t("贡献者","Contributors");
        if(tab==SETTINGS && labOpen)return t("链接试验台","Link tester");
        return TABS[tab];
    }
    private void closeGroup() {group=null;scrollY[RULES]=groupScroll;render();}
    private void render() {
        wrap.removeAllViews(); dock.removeAllViews(); labInput=null; responseNumber=null; ruleNumber=null;
        page=col(); page.setFocusableInTouchMode(true); page.setPadding(dp(17),dp(compact?10:19),dp(17),dp(floating?96:84));
        int width=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();
        wrap.addView(page,new FrameLayout.LayoutParams(Math.min(width>0 ? width:getResources().getDisplayMetrics().widthPixels,dp(600)),
                -2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        LinearLayout heading=row(); heading.setMinimumHeight(dp(compact?39:44)); add(page,heading,0);
        if (tab==0) {
            ImageView mark=new ImageView(this);
            mark.setImageResource(launcherResource());
            if(Build.VERSION.SDK_INT>=29)mark.setForceDarkAllowed(false);
            heading.addView(mark,dp(35),dp(35));
        }
        if (detailOpen()) {
            DashboardArt.Glyph back=new DashboardArt.Glyph(this,Icon.NEXT,ink);
            back.setPadding(dp(7),dp(7),dp(7),dp(7));back.setRotation(180);back.setContentDescription(t("返回","Back"));
            back.setOnClickListener(v->go(tab));heading.addView(back,dp(36),dp(40));
        }
        TextView title=text(heading(),tab==HOME?25:detailOpen()?21:29,ink,true);
        title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(tab==0?10:4),0,0,0);
        weight(heading,title);
        if (tab==0) {
            try {
                String v=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                TextView chip=text("v"+v,11,muted,true);
                chip.setPadding(dp(10),dp(5),dp(10),dp(5)); chip.setBackground(shape(paper,18));
                heading.addView(chip);
            } catch (PackageManager.NameNotFoundException ignored) { }
            home();
        } else if(tab==APPS){
            if(source!=null)exclusionsPage();
            else {
                appList(true);
            }
        } else if (tab==RULES) {
            TextView create=text(t("＋ 新建","＋ Add"),14,dark?0xFF151925:0xFFFFFFFF,true);
            create.setGravity(Gravity.CENTER); create.setPadding(dp(15),dp(9),dp(15),dp(9));
            create.setBackground(ripple(accent,24)); create.setOnClickListener(v->editor(-1,null,group));
            heading.addView(create);
            if(group==null)appList(false);else groupPage();
        } else if (labOpen) lab(); else if(contributor!=null) contributorsPage(); else settingsPage();
        dock.selectTab(tab);
        for (int i=0;i<TABS.length;i++) {
            final int index=i;
            LinearLayout item=col(); item.setGravity(Gravity.CENTER); item.setSelected(i==tab);
            item.setContentDescription(TABS[i]); item.setFocusable(true);
            item.setBackground(ripple(0,25)); item.setOnClickListener(v->go(index));
            int navInk=i==tab?Palette.mix(accent,dark?0xFFFFFFFF:0xFF000000,dark?.10f:.13f):ink;
            item.addView(new DashboardArt.Glyph(this,ICONS[i],navInk),dp(21),dp(21));
            TextView label=text(TABS[i],11,navInk,i==tab);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); item.addView(label);
            dock.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
        page.requestFocus();
        final int rendered=tab, offset=scrollY[tab];
        scroll.post(()->{if (tab==rendered) {scroll.scrollTo(0,offset); dock.sceneChanged();}});
    }

    private void home() {
        FrameLayout hero=new FrameLayout(this);
        int[] colors=Palette.hero(colorKey,dark);
        GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.BL_TR,colors);
        grad.setCornerRadius(dp(28)); hero.setBackground(grad); hero.setClipToOutline(true);
        add(page,hero,compact?11:17);
        hero.addView(new DashboardArt.Links(this,colorKey,colors[0]),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout content=col(); content.setPadding(dp(13),dp(compact?15:21),dp(13),dp(compact?10:13));
        hero.addView(content,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout status=row(); status.setPadding(dp(8),0,dp(4),0);
        View dot=new View(this); dot.setBackground(shape(connected?0xFFABFFAB:0xFFFFCF78,8));
        status.addView(dot,dp(9),dp(9));
        TextView state=text(connected?t("模块已激活","Module active"):t("待确认激活","Not connected"),23,0xFFFFFFFF,true);
        state.setShadowLayer(dp(2),0,dp(1),0x36000000);
        state.setTypeface(Typeface.DEFAULT_BOLD); state.setPadding(dp(8),0,0,0); status.addView(state);
        add(content,status,0);
        String statusText;
        if(!connected)statusText=t("尚未连接 LSPosed 配置接口","Enable in LSPosed");
        else if(!synced)statusText=t("LSPosed 已连接 · 配置待应用","LSPosed · Settings pending");
        else if(rules.isEmpty())statusText=t("LSPosed 已连接 · 暂无规则","LSPosed · No rules yet");
        else statusText=t("LSPosed 已连接 · 配置已生效","LSPosed · Settings applied");
        TextView detail=text(statusText,12,0xFFFFFFFF,false);
        detail.setShadowLayer(dp(2),0,dp(1),0x51000000);
        detail.setPadding(dp(8),0,dp(66),0); add(content,detail,6);
        LinearLayout stats=row(); stats.setPadding(0,dp(compact?6:9),0,dp(compact?7:10));
        // Preserve the bright end of the artwork and shade only the stats below it.
        int shade=Palette.hero(colorKey,true)[0]&0xFFFFFF;
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x12FFFFFF,shade|0x44000000});
        glass.setCornerRadius(dp(18)); glass.setStroke(1,0x46FFFFFF);
        stats.setBackground(glass); add(content,stats,compact?17:23);
        responseNumber=metric(stats,t("活动应用","Active apps"),"",Icon.APPS);
        View split=new View(this); split.setBackgroundColor(0x47FFFFFF); stats.addView(split,1,dp(36));
        ruleNumber=metric(stats,t("启用规则","Enabled rules"),"",Icon.RULES);
        updateCounts();
        if(power!=0) {
            LinearLayout banner=card();banner.setBackground(shape(dark?0xFF3D3323:0xFFFFF0D8,21));
            titleRow(banner,Icon.POWER,power==2?t("后台运行受限","Background restricted"):t("省电模式已开启","Battery saver is on"),
                    t("前台跳转通常不受影响，点此查看设置","Foreground actions still work. Review settings."),this::battery);
            add(page,banner,12);
        }
        section(t("快捷操作","Quick actions"),t("一键刷新","Refresh"),refresh::preview);
        LinearLayout actions=card();add(page,actions,0);
        titleRow(actions,Icon.LINK,t("新建点击规则","New tap rule"),t("点击链接或文字时选择应用","Choose an app for a link or text"),()->newRule(false));
        insetDivider(actions,51);
        titleRow(actions,Icon.COPY,t("新建复制规则","New copy rule"),t("复制分享文案时提示跳转","Suggest an app for copied text"),()->newRule(true));
        insetDivider(actions,51);
        titleRow(actions,Icon.CLOUD,t("同步云端规则","Sync cloud rules"),t("保留自定义规则","Keep custom rules"),this::syncCloud);
        section(t("设备信息","Device information"),"",null);
        LinearLayout system=card();add(page,system,0);
        info(system,t("系统版本","System build"),Build.VERSION.INCREMENTAL);
        info(system,t("应用版本","App version"),version+" ("+buildNumber+")");
        info(system,t("Android 版本","Android"),Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")");
        info(system,t("Xposed 框架","Xposed framework"),framework);
        info(system,t("设备型号","Device"),device);
    }
    private void info(LinearLayout parent,String name,String value){
        staticRow(parent,name,value);
    }
    private void newRule(boolean copy) {
        if(copyTab!=copy || group!=null) {query="";group=null;scrollY[RULES]=0;}
        copyTab=copy; editor(-1,null,null);
    }
    private void browse(String url) {
        try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(RuntimeException e){toast(t("没有可用浏览器","No browser available"));}
    }
    private void battery(){
        try {startActivity(new Intent(power==1?Settings.ACTION_BATTERY_SAVER_SETTINGS:Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                power==1?null:Uri.parse("package:"+getPackageName())));}
        catch(RuntimeException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
    }
    private int syncRevision;
    private boolean changedDuringEdit(int revision) {
        if(syncRevision==revision)return false;
        toast(t("云端规则已更新，请重新编辑","Rules changed during sync. Please reopen the editor."));
        return true;
    }
    private void syncCloud(){
        if(syncing) return; syncing=true;toast(t("正在获取规则…","Fetching rules…"));
        new Thread(()->{
            try {
                CloudRules.Download remote=CloudRules.download(prefs.getBoolean("mirror",false));
                runOnUiThread(()->{
                    syncing=false; if(isDestroyed()||isFinishing())return;
                    try {
                        CloudRules.Changes changes=CloudRules.apply(this,prefs,remote);
                        if(changes.added+changes.updated+changes.removed>0)syncRevision++;
                        reload();rebuild();
                        int pending=0;
                        for(RuleBook.Rule rule:rules)if(rule.cloud&&!availableTargets.contains(rule.pkg))pending++;
                        toast(changes.message()+(pending>0?t("，暂存 "+pending+" 条"," · "+pending+" pending"):""));
                    } catch(IllegalArgumentException | java.io.IOException | org.json.JSONException invalid) {
                        toast(t("无法合并规则，已保留原配置","Could not merge. Original rules kept."));
                    }
                });
            } catch(Exception err) {runOnUiThread(()->{syncing=false;if(!isDestroyed())toast(err instanceof org.json.JSONException?
                    t("云端规则格式有误，已保留原规则","Invalid cloud rules. Your rules were kept."):
                    t("无法获取规则，请检查网络或切换规则源。原规则已保留","Check your connection or switch rule sources. Your rules were kept."));});}
        },"LinkChoice cloud sync").start();
    }
    private TextView metric(LinearLayout parent,String label,String suffix,Icon icon) {
        LinearLayout group=col(); group.setPadding(dp(17),0,dp(4),0);
        LinearLayout figure=row(); figure.setGravity(Gravity.BOTTOM);
        TextView value=text("",27,0xFFFFFFFF,true); value.setIncludeFontPadding(false);
        value.setSingleLine();value.setAutoSizeTextTypeUniformWithConfiguration(15,27,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        figure.addView(value,new LinearLayout.LayoutParams(-1,dp(37)));
        if (!suffix.isEmpty()) {
            TextView total=text(suffix,15,0xCFFFFFFF,true);
            total.setPadding(0,0,0,dp(2)); figure.addView(total);
        }
        group.addView(figure);
        LinearLayout legend=row(); legend.addView(new DashboardArt.Glyph(this,icon,0xFFFFFFFF),dp(15),dp(15));
        TextView hint=text(label,12,0xFFFFFFFF,false); hint.setPadding(dp(5),0,0,0);
        hint.setShadowLayer(dp(2),0,dp(1),0x51000000);
        legend.addView(hint); add(group,legend,3); weight(parent,group); return value;
    }

    private int shownApps=20;
    private final Map<String,String> installed=new LinkedHashMap<>();
    private boolean appsLoaded,resumedOnce;
    private void segments(){
        LinearLayout segments=row();segments.setPadding(dp(4),dp(4),dp(4),dp(4));
        segments.setBackground(shape(paper,26));add(page,segments,15);
        for(int i=0;i<2;i++){
            boolean copy=i==1, selected=copyTab==copy;
            TextView item=text(copy?t("复制跳转","Copy"):t("点击跳转","Tap"),15,selected?accent:muted,selected);
            item.setSelected(selected);item.setGravity(Gravity.CENTER); item.setMinHeight(dp(41));
            item.setBackground(ripple(selected?tint:0,22));weight(segments,item);
            item.setOnClickListener(v->{if(!selected){copyTab=copy;query="";shownApps=20;scrollY[RULES]=0;render();}});
        }
    }
    private void appList(boolean sources){
        if(!sources)segments();
        String search=sources?sourceQuery:query;
        LinearLayout bar=row(); bar.setBackground(shape(paper,24)); bar.setPadding(dp(16),0,dp(4),0);
        bar.addView(new DashboardArt.Glyph(this,Icon.SEARCH,muted),dp(20),dp(20));
        EditText find=field(sources?t("搜索应用或包名","Search apps or packages"):
                t("搜索应用、包名或规则","Search apps, packages or rules"),search); find.setBackground(null);
        find.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        find.setSelectAllOnFocus(false); find.setTextSize(15); find.setSelection(search.length());weight(bar,find);
        DashboardArt.Glyph clear=new DashboardArt.Glyph(this,Icon.CLOSE,muted);
        clear.setPadding(dp(11),dp(11),dp(11),dp(11));clear.setContentDescription(t("清空搜索","Clear search"));
        clear.setBackground(ripple(0,22));clear.setOnClickListener(v->find.setText(""));
        bar.addView(clear,dp(42),dp(42));add(page,bar,11);
        LinearLayout list=col();add(page,list,12);
        java.util.function.Consumer<String> filter=value->{
            if(sources)sourceQuery=value;else query=value;
            clear.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
            fillApps(list,sources);
        };
        AppPicker.watch(find,value->{shownApps=25;filter.accept(value);});
        filter.accept(search);
        if(!appsLoaded)preloadApps();
    }
    private void preloadApps(){
        if(!loadingApps){
            loadingApps=true;
            new Thread(()->{
                Map<String,String> items=new LinkedHashMap<>();
                try{
                    PackageManager pm=getPackageManager();
                    Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                    for(android.content.pm.ResolveInfo ri:pm.queryIntentActivities(launch,0)){
                        String p=ri.activityInfo.packageName;
                        if(p.equals(getPackageName())||items.containsKey(p))continue;
                        CharSequence label=ri.activityInfo.applicationInfo.loadLabel(pm);
                        items.put(p,TextUtils.isEmpty(label)?p:label.toString());
                    }
                }catch(RuntimeException ignored){}
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    loadingApps=false;
                    if(items.isEmpty() && !installed.isEmpty())return;
                    if(appsLoaded && installed.equals(items))return;
                    appsLoaded=true;installed.clear();installed.putAll(items);
                    if((tab==APPS || tab==RULES)&&!detailOpen())rebuild();
                });
            },"LinkChoice launcher apps").start();
        }
    }
    private void fillApps(LinearLayout list,boolean sources){
        list.removeAllViews();
        if(!appsLoaded){add(list,text(t("正在读取应用…","Loading apps…"),15,muted,false),16);return;}
        Map<String,List<RuleBook.Rule>> grouped=new LinkedHashMap<>();
        Set<String> enabled=new HashSet<>();
        for(int i=rules.size()-1;i>=0;i--){
            RuleBook.Rule rule=rules.get(i);
            if(rule.copy!=copyTab || sources || !availableTargets.contains(rule.pkg))continue;
            grouped.computeIfAbsent(rule.pkg,k->new ArrayList<>()).add(rule);
            if(rule.enabled)enabled.add(rule.pkg);
        }
        apps.clear();
        for(String p:grouped.keySet())apps.put(p,installed.containsKey(p)?installed.get(p):appLabel(p));
        if(sources)for(String p:scope){
            if(!installed.containsKey(p) && getPackageManager().getLaunchIntentForPackage(p)!=null)apps.put(p,appLabel(p));
        }
        apps.putAll(installed);
        apps.remove("com.miui.rom");
        if(sources && miuiBubble)apps.put(MiuiSuggestion.PACKAGE,t("小米复制建议","Xiaomi copy suggestions"));
        else apps.remove(MiuiSuggestion.PACKAGE);
        String q=(sources?sourceQuery:query).trim().toLowerCase(Locale.ROOT);
        List<String> sorted=new ArrayList<>();
        for(String pkg:apps.keySet()){
            boolean found=q.isEmpty()||apps.get(pkg).toLowerCase(Locale.ROOT).contains(q)||pkg.toLowerCase(Locale.ROOT).contains(q);
            if(!found)for(RuleBook.Rule r:grouped.getOrDefault(pkg,Collections.emptyList()))
                if(r.pattern().toLowerCase(Locale.ROOT).contains(q)){found=true;break;}
            if(found)sorted.add(pkg);
        }
        Map<String,Integer> added=new HashMap<>();
        for(String p:grouped.keySet())added.put(p,added.size());
        Set<String> active=sources?scope:enabled;
        Comparator<String> byName=java.text.Collator.getInstance(RuleBook.english?Locale.ENGLISH:Locale.CHINESE)::compare;
        sorted.sort(Comparator.<String>comparingInt(p->active.contains(p)?0:1)
                .thenComparingInt(p->added.getOrDefault(p,Integer.MAX_VALUE))
                .thenComparing(apps::get,byName));
        if(sorted.isEmpty()){
            add(list,text(appsLoaded?t("没有匹配的应用","No matching apps"):t("正在读取应用…","Loading apps…"),15,muted,false),16);
            return;
        }
        LinearLayout block=card();add(list,block,0);
        for(int i=0;i<Math.min(sorted.size(),shownApps);i++){
            String pkg=sorted.get(i),name=apps.get(pkg);
            if(i>0)insetDivider(block,51);
            boolean switchOnly=sources && MiuiSuggestion.PACKAGE.equals(pkg);
            LinearLayout line=row();line.setMinimumHeight(dp(71));
            if(!switchOnly)line.setBackground(ripple(0,14));
            line.addView(appIcon(pkg,name),dp(40),dp(40));
            LinearLayout labels=col();labels.setPadding(dp(11),dp(8),dp(5),dp(8));
            TextView title=text(name,16,ink,true);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(title);
            boolean pending=sources&&requests.contains(pkg);
            TextView id=text(pending?t("等待 LSPosed 确认","Awaiting LSPosed approval"):pkg,12,pending?accent:muted,false);
            id.setSingleLine();id.setEllipsize(TextUtils.TruncateAt.END);
            add(labels,id,3);weight(line,labels);
            Switch toggle=ruleSwitch(active.contains(pkg));toggle.setContentDescription(name);
            toggle.setEnabled(!sources || !pending);
            toggle.setOnCheckedChangeListener((button,on)->{
                if(sources){
                    setScope(pkg,on);
                }else if(!grouped.containsKey(pkg)){
                    if(on){button.setChecked(false);editor(-1,null,pkg);}
                }else{
                    List<RuleBook.Rule> next=new ArrayList<>();
                    for(RuleBook.Rule r:rules)next.add(r.pkg.equals(pkg)&&r.copy==copyTab?r.enabled(on):r);
                    persist(next);
                }
            });
            line.addView(toggle);
            line.addView(new DashboardArt.Glyph(this,Icon.NEXT,muted),dp(17),dp(17));
            block.addView(line);
            if(switchOnly)continue;
            line.setOnClickListener(v->{
                getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
                if(sources){sourceScroll=scroll.getScrollY();source=pkg;}
                else {groupScroll=scroll.getScrollY();group=pkg;}
                scrollY[tab]=0;render();
            });
            if(sources)line.setOnLongClickListener(v->{
                refresh.restart(pkg,name);return true;
            });
        }
        if(sorted.size()>shownApps){
            TextView more=action(t("显示更多应用","Show more apps"));more.setBackground(ripple(paper,24));
            more.setOnClickListener(v->{shownApps+=30;fillApps(list,sources);});add(list,more,12);
        }
    }
    private LinearLayout appHeader(String pkg,String caption){
        LinearLayout box=card();add(page,box,14);
        LinearLayout line=row();line.setMinimumHeight(dp(72));box.addView(line);
        line.addView(appIcon(pkg,appLabel(pkg)),dp(41),dp(41));
        LinearLayout labels=col();labels.setPadding(dp(12),dp(8),0,dp(8));weight(line,labels);
        labels.addView(text(caption,17,ink,true));add(labels,text(pkg,13,muted,false),3);
        return box;
    }
    private void groupPage(){
        LinearLayout entries=appHeader(group,copyTab?t("复制跳转","Copy"):t("点击跳转","Tap"));
        for(int i=rules.size()-1;i>=0;i--){
            final int idx=i;RuleBook.Rule r=rules.get(i);
            if(r.copy!=copyTab||!group.equals(r.pkg))continue;
            insetDivider(entries,0);
            LinearLayout item=row();item.setMinimumHeight(dp(68));item.setBackground(ripple(0,16));
            LinearLayout parts=col();parts.setPadding(0,dp(10),dp(8),dp(10));weight(item,parts);
            TextView pattern=text(r.pattern(),16,ink,true);pattern.setMaxLines(3);pattern.setEllipsize(TextUtils.TruncateAt.END);parts.addView(pattern);
            String kind=r.literal==null?t("链接","Link"):r.composite()?t("同时包含","All keywords"):
                    copyTab?t("含关键词","Keyword"):t("完整文字","Exact text");
            add(parts,text((r.cloud?t("云端","Cloud"):t("自定义","Custom"))+" · "+kind,12,muted,false),3);
            Switch toggle=ruleSwitch(r.enabled);toggle.setContentDescription(r.pattern());
            toggle.setOnCheckedChangeListener((button,on)->{
                List<RuleBook.Rule> next=new ArrayList<>(rules);next.set(idx,r.enabled(on));persist(next);
            });
            item.addView(toggle);item.addView(new DashboardArt.Glyph(this,Icon.NEXT,muted),dp(17),dp(17));
            item.setOnClickListener(v->editor(idx,null,null));entries.addView(item);
        }
        insetDivider(entries,0);
        titleRow(entries,Icon.PLUS,copyTab?t("新建复制规则","New copy rule"):t("新建点击规则","New tap rule"),
                t("目标应用","Target")+" · "+appLabel(group),()->editor(-1,null,group));
    }
    private void setScope(String pkg,boolean on){
        XposedService service=ModuleApp.service;
        String fallback=t("请在 LSPosed 管理器中修改作用域","Manage scope in LSPosed Manager");
        if(service==null){toast(fallback);rebuild();return;}
        try {
            if(!on){
                service.removeScope(Collections.singletonList(pkg));
                reload();rebuild();
                toast(scope.contains(pkg)?fallback:t("已移出，重启该应用后生效","Removed. Restart this app to apply."));
                return;
            }
            if(!requests.add(pkg))return;
            service.requestScope(Collections.singletonList(pkg),new XposedService.OnScopeEventListener(){
                public void onScopeRequestApproved(List<String> approved){finish(approved.contains(pkg));}
                public void onScopeRequestFailed(String message){finish(false);}
                private void finish(boolean approved){
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        requests.remove(pkg);reload();rebuild();
                        toast(approved?t("已添加，重启对应应用后生效","Added. Restart the app to apply."):
                                t("未获授权，已保留原作用域","Request declined. Scope unchanged."));
                    });
                }
            });
            toast(t("请在 LSPosed 通知中确认","Confirm the LSPosed notification"));
            root.postDelayed(()->{if(!isDestroyed() && requests.remove(pkg)){reload();rebuild();}},60000);
        }catch(RuntimeException e){requests.remove(pkg);toast(fallback);}
        rebuild();
    }
    private void exclusionsPage(){
        LinearLayout entries=appHeader(source,t("点击排除","Tap exclusions"));
        insetDivider(entries,0);
        List<String> saved=RouteOptions.exclusions.getOrDefault(source,Collections.emptyList());
        for(int i=0;i<saved.size();i++){
            int index=i;
            titleRow(entries,Icon.EDIT,saved.get(i),t("交给原应用处理","Keep in the source app"),()->editExclusion(index));
            insetDivider(entries,51);
        }
        titleRow(entries,Icon.PLUS,t("添加排除域名或字段","Exclude a domain or text"),
                t("仅点击时生效，复制仍匹配规则","Applies to taps only"),()->editExclusion(-1));
    }
    private void editExclusion(int index){
        int revision=syncRevision;
        String pkg=source;
        List<String> values=new ArrayList<>(RouteOptions.exclusions.getOrDefault(pkg,Collections.emptyList()));
        LinearLayout box=col();box.setPadding(dp(22),dp(14),dp(22),0);
        EditText value=field(t("域名或关键词","Domain or keyword"),index<0?"":values.get(index));
        value.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.addView(value);
        add(box,text(t("域名包含子域名。其他字段按链接中的文字匹配。","Domains include subdomains. Other text matches anywhere in the link."),13,muted,false),9);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(t("点击排除","Tap exclusion")).setView(box)
                .setNegativeButton(t("取消","Cancel"),null).setPositiveButton(t("保存","Save"),null);
        if(index>=0)builder.setNeutralButton(t("删除","Delete"),(d,w)->{if(changedDuringEdit(revision))return;values.remove(index);saveExclusions(pkg,values);});
        AlertDialog dlg=builder.show();styleDialog(dlg);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(changedDuringEdit(revision)){dlg.dismiss();return;}
            String term=value.getText().toString().trim();
            if(term.isEmpty()||term.length()>512){value.setError(t("请输入 1 到 512 个字符","Enter 1 to 512 characters"));return;}
            int duplicate=values.indexOf(term);
            if(duplicate>=0&&duplicate!=index){value.setError(t("此项已存在","Already excluded"));return;}
            if(index<0)values.add(0,term);else values.set(index,term);
            saveExclusions(pkg,values);dlg.dismiss();
        });
    }
    private void saveExclusions(String pkg,List<String> values){
        if(RouteOptions.saveExclusions(prefs,pkg,values)){reload();rebuild();}
        else toast(t("列表过长，保存失败","Exclusions too long to save"));
    }
    void confirmRefresh(List<String> chosen,Runnable confirm){
        LinearLayout sheet=col();sheet.setPadding(dp(20),dp(20),dp(20),dp(15));
        LinearLayout header=row();
        FrameLayout tile=new FrameLayout(this);tile.setBackground(shape(tint,15));
        tile.addView(new DashboardArt.Glyph(this,Icon.REFRESH,accent),new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));
        header.addView(tile,dp(44),dp(44));
        LinearLayout titles=col();titles.setPadding(dp(12),0,0,0);
        titles.addView(text(t("一键刷新","Refresh apps"),20,ink,true));
        add(titles,text(t("将停止 "+chosen.size()+" 个作用域应用","Stop "+chosen.size()+" scoped apps"),13,muted,false),2);
        weight(header,titles);sheet.addView(header);
        ScrollView viewport=new ScrollView(this);LinearLayout list=col();
        list.setPadding(dp(12),dp(4),dp(12),dp(4));viewport.addView(list);
        viewport.setBackground(shape(canvas,18));viewport.setClipToOutline(true);
        for(String pkg:chosen){
            LinearLayout line=row();line.setMinimumHeight(dp(48));
            String name=appLabel(pkg);
            line.addView(appIcon(pkg,name),dp(30),dp(30));
            TextView label=text(name,15,ink,true);label.setPadding(dp(11),0,0,0);
            label.setSingleLine();label.setEllipsize(TextUtils.TruncateAt.END);weight(line,label);
            list.addView(line);
        }
        LinearLayout.LayoutParams limit=new LinearLayout.LayoutParams(-1,Math.min(dp(8+chosen.size()*48),
                getResources().getDisplayMetrics().heightPixels/3));limit.topMargin=dp(15);
        sheet.addView(viewport,limit);
        add(sheet,text(t("未保存的内容可能丢失，通知可能暂停。下次打开应用时加载新版模块。",
                "Unsaved changes may be lost and notifications may pause. Reopen apps to load the module."),13,muted,false),12);
        LinearLayout actions=row();add(sheet,actions,15);
        TextView cancel=action(t("取消","Cancel")),stop=action(t("确认停止","Stop apps"));
        cancel.setBackground(ripple(canvas,24));cancel.setTextColor(ink);
        stop.setBackground(ripple(accent,24));stop.setTextColor(dark?0xFF151925:0xFFFFFFFF);
        weight(actions,cancel);actions.addView(new View(this),dp(10),1);weight(actions,stop);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(sheet).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        stop.setOnClickListener(v->{dialog.dismiss();confirm.run();});
        dialog.show();styleDialog(dialog);
    }

    private void orderDialog(){
        List<LinkMenu.Choice> order=new ArrayList<>(RouteOptions.order);
        LinearLayout list=col();list.setPadding(dp(22),dp(9),dp(12),0);
        ScrollView viewport=new ScrollView(this);viewport.addView(list);
        fillOrder(list,order);
        styleDialog(new AlertDialog.Builder(this).setTitle(t("弹出项排列顺序","Menu order"))
                .setView(viewport).setNegativeButton(t("取消","Cancel"),null)
                .setPositiveButton(t("保存","Save"),(d,w)->{
                    prefs.edit().putString(RouteOptions.ORDER,TextUtils.join(",",order)).apply();
                    reload();rebuild();
                }).show(),304);
    }
    private void fillOrder(LinearLayout list,List<LinkMenu.Choice> order){
        list.removeAllViews();
        for(int i=0;i<order.size();i++){
            int pos=i;
            LinkMenu.Choice item=order.get(i);
            String name=RouteOptions.label(item);
            Icon glyph=item==LinkMenu.Choice.APP?Icon.APPS:item==LinkMenu.Choice.INTERNAL?Icon.WINDOW:
                    item==LinkMenu.Choice.EXTERNAL?Icon.GLOBE:Icon.COPY;
            if(i>0)insetDivider(list,30);
            LinearLayout line=row();line.setMinimumHeight(dp(52));
            line.addView(new DashboardArt.Glyph(this,glyph,muted),dp(20),dp(20));
            TextView label=text(name,15,ink,true);
            label.setPadding(dp(10),dp(6),0,dp(6));weight(line,label);
            for(int delta:new int[]{-1,1}){
                int target=i+delta;
                boolean active=target>=0&&target<order.size();
                DashboardArt.Glyph button=new DashboardArt.Glyph(this,Icon.NEXT,active?ink:muted);
                button.setRotation(delta<0?-90:90);
                button.setPadding(dp(14),dp(14),dp(14),dp(14));
                button.setBackground(ripple(0,24));
                button.setContentDescription((delta<0?t("上移 ","Move up "):t("下移 ","Move down "))+name);
                if(active){
                    button.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                    button.setOnClickListener(v->{Collections.swap(order,pos,target);fillOrder(list,order);});
                }else {button.setAlpha(.30f);button.setEnabled(false);}
                line.addView(button,dp(48),dp(48));
            }
            list.addView(line);
        }
    }
    private Switch ruleSwitch(boolean enabled) {
        Switch toggle=new Switch(this);
        toggle.setShowText(false); toggle.setSplitTrack(false); toggle.setMinHeight(dp(48));
        toggle.setSwitchMinWidth(dp(46)); toggle.setTrackTintList(null); toggle.setThumbTintList(null);
        GradientDrawable track=shape(0,16); track.setSize(dp(46),dp(27));
        track.setColor(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},
                new int[]{accent,dark?0xFF555D66:0xFFC8CED4}));
        toggle.setTrackDrawable(track);
        toggle.setThumbDrawable(new DashboardArt.SwitchThumb(dp(27),dark));
        toggle.setChecked(enabled);
        return toggle;
    }
    private View appIcon(String pkg,String name) {
        try {
            ImageView icon=new ImageView(this);
            icon.setImageDrawable(getPackageManager().getApplicationIcon(pkg));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return icon;
        } catch (PackageManager.NameNotFoundException missing) {
            if(TextUtils.isEmpty(name))name=pkg;
            int[] colors={0xFF4388DD,0xFF14986C,0xFF8C69C7,0xFF087E9B,0xFFDE7843};
            String initials=name.startsWith("115")?"115":name.startsWith("123")?"123":
                    name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
            TextView initial=text(initials,initials.length()>1?14:18,0xFFFFFFFF,true);
            initial.setGravity(Gravity.CENTER); initial.setBackground(shape(colors[Math.floorMod(pkg.hashCode(),colors.length)],13));
            initial.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return initial;
        }
    }
    private String appLabel(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString(); }
        catch (PackageManager.NameNotFoundException e) {
            switch (pkg) {
                case "com.github.android":return "GitHub";
                case "com.baidu.netdisk":return RuleBook.t("百度网盘","Baidu Netdisk");
                case "com.ylmf.androidclient":return "115";
                case "com.mfcloudcalculate.networkdisk":return RuleBook.t("123 云盘","123 Cloud");
                case WebRoute.WECHAT:return RuleBook.t("微信","WeChat");
                default:return pkg;
            }
        }
    }
    private boolean persist(List<RuleBook.Rule> next) {
        if (RuleBook.save(this,next)) { reload(); rebuild(); return true; }
        else { toast(t("规则保存失败，请重试","Could not save changes")); rebuild(); return false; }
    }

    private void editor(int idx,String draftPattern,String draftPkg) {
        int revision=syncRevision;
        RuleBook.Rule old=idx<0?null:rules.get(idx);
        LinearLayout fields=col(); fields.setPadding(dp(22),dp(14),dp(22),0);
        fields.addView(text(RuleBook.t("匹配内容","Pattern"),13,muted,true));
        EditText pattern=field(RuleBook.t("域名、链接或一段文字","Domain, link or text"),draftPattern!=null?draftPattern:old==null?"":old.pattern());
        pattern.setSingleLine(false);
        pattern.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        pattern.setMaxLines(4);
        add(fields,pattern,4);
        add(fields,text(RuleBook.t("目标应用包名","Target package"),13,muted,true),12);
        EditText pkg=field("com.github.android",draftPkg!=null?draftPkg:old==null?"":old.pkg);
        add(fields,pkg,4);
        TextView pick=action(RuleBook.t("从已安装应用选择","Choose installed app"));
        pick.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        pick.setBackground(ripple(tint,16)); pick.setPadding(dp(14),dp(6),dp(10),dp(6));
        pick.setCompoundDrawablePadding(dp(10));
        updateTarget(pick, pkg.getText().toString());
        AppPicker.watch(pkg, name -> updateTarget(pick, name));
        add(fields,pick,9);
        TextView note=text(copyTab?t("多个关键词用两个空格隔开，例如 115cdn.com  访问码。全部出现即可，顺序不限。","Use two spaces between keywords. All must occur in any order."):
                t("域名包含子域名。文字默认整段匹配，两个空格分隔的关键词需同时出现。","Domains include subdomains. Text matches exactly. Separate required terms with two spaces."),13,muted,false);
        if (old!=null && old.literal!=null && WebRoute.webUri(WebRoute.QQ,old.pattern())!=null)
            note.setText(RuleBook.t("这条旧规则按完整网址匹配。修改内容后会自动判断网址或文字。","This saved rule matches the full URL. Editing the pattern enables automatic detection."));
        add(fields,note,11);
        ScrollView holder=new ScrollView(this); holder.addView(fields);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(old==null?(copyTab?t("新建复制规则","New copy rule"):t("新建点击规则","New tap rule")):t("编辑跳转规则","Edit rule"))
                .setView(holder).setNegativeButton(RuleBook.t("取消","Cancel"),null).setPositiveButton(RuleBook.t("保存","Save"),null);
        if (old!=null) builder.setNeutralButton(RuleBook.t("删除","Delete"),(d,w)->new AlertDialog.Builder(this)
                .setTitle(RuleBook.t("删除 ","Delete ")+old.pattern()+RuleBook.t("？","?")).setNegativeButton(RuleBook.t("取消","Cancel"),null)
                .setPositiveButton(RuleBook.t("删除","Delete"),(d2,w2)->{if(changedDuringEdit(revision))return;List<RuleBook.Rule> next=new ArrayList<>(rules);next.remove(idx);persist(next);}).show());
        AlertDialog dlg=builder.create();
        pick.setOnClickListener(v->AppPicker.show(this,pkg.getText().toString(),pkg::setText));
        dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(changedDuringEdit(revision)){dlg.dismiss();return;}
            RuleBook.Rule candidate;
            try { candidate=new RuleBook.Rule(pattern.getText().toString(),pkg.getText().toString(),old==null||old.enabled,
                    old!=null && old.literal!=null && old.pattern().equals(pattern.getText().toString())).mode(old==null?copyTab:old.copy,false); }
            catch (IllegalArgumentException invalid) { note.setText(invalid.getMessage()); note.setTextColor(dark?0xFFFFB8A5:0xFF9A3929); return; }
            if(old!=null && old.key().equals(candidate.key()) && old.pkg.equals(candidate.pkg)
                    && (old.literal==null)==(candidate.literal==null)){dlg.dismiss();return;}
            List<RuleBook.Rule> next=new ArrayList<>(rules);
            if(idx>=0)next.set(idx,candidate);
            else {next.add(candidate);query="";}
            for(int i=rules.size()-1;i>=0;i--){
                if(i==idx || !candidate.key().equals(rules.get(i).key()))continue;
                if(rules.get(i).cloud)next.remove(i);
                else{
                    pattern.setError(t("这条匹配规则已存在","A rule with this pattern already exists"));
                    return;
                }
            }
            dlg.dismiss();
            persist(next);
        }));
        dlg.show();
        styleDialog(dlg);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(accent);
        dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(muted);
        if (old!=null) dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(dark?0xFFFF948D:0xFFBE413F);
    }
    void styleDialog(AlertDialog dlg) { styleDialog(dlg,352); }
    private void styleDialog(AlertDialog dlg,int widthDp) {
        for(int button:new int[]{-1,-2,-3})if(dlg.getButton(button)!=null)dlg.getButton(button).setTextColor(tab==SETTINGS?(button==AlertDialog.BUTTON_POSITIVE?ink:muted):accent);
        if (dlg.getWindow()!=null) {
            dlg.getWindow().setBackgroundDrawable(shape(paper,24)); dlg.getWindow().setDimAmount(.30f);
            int available=getWindow().getDecorView().getWidth();
            if(available<=0)available=getResources().getDisplayMetrics().widthPixels;
            int margin=dp(available<dp(350)?14:22);
            float scale=Math.max(1f,Math.min(1.35f,getResources().getConfiguration().fontScale));
            dlg.getWindow().setLayout(Math.min(dp(widthDp*scale),Math.max(1,available-2*margin)),-2);
        }
    }
    void styleSearch(EditText search) {
        search.setBackground(shape(canvas,20)); search.setMinHeight(dp(46));
        search.setPadding(dp(15),0,dp(15),0); search.setTextSize(15);
        search.setHintTextColor(muted); search.setTextColor(ink);
    }
    private void updateTarget(TextView pick, String name) {
        String pkg = name.trim();
        if (!pkg.isEmpty()) {
            PackageManager pm = getPackageManager();
            try {
                android.content.pm.ApplicationInfo app = pm.getApplicationInfo(pkg, 0);
                android.graphics.drawable.Drawable icon = app.loadIcon(pm);
                icon.setBounds(0, 0, dp(32), dp(32));
                pick.setCompoundDrawablesRelative(icon, null, null, null);
                pick.setText(app.loadLabel(pm) + RuleBook.t(" · 更换应用"," · Change app"));
                return;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        pick.setCompoundDrawablesRelative(null, null, null, null);
        pick.setText(RuleBook.t("从已安装应用选择","Choose installed app"));
    }

    @Override protected void onStop() {
        super.onStop();
        // Disabling a launcher alias can finish the whole task, even with DONT_KILL_APP.
        // Apply the last selection only after leaving the UI, never during recreate().
        if (isChangingConfigurations()) return;
        try { launcherIcon.refresh(colorKey,RuleBook.english); }
        catch(RuntimeException unavailable){toast(t("无法修改图标","Cannot update launcher icon"));}
    }
    private CopySurface surface;
    private IslandAccess access;
    private AlertDialog accessDialog;
    private LinearLayout accessRows;
    private int accessRequest;
    private boolean offerAccess;

    private void askNotifications(){
        if(!resumed || isFinishing() || isDestroyed())return;
        int ticket=++accessRequest;
        int style=RouteOptions.popup.style;
        if(style==RouteOptions.ICON)return;
        if(Build.VERSION.SDK_INT>=33 && !prefs.getBoolean("askedIsland",false)){
            prefs.edit().putBoolean("askedIsland",true).apply();
            if(checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},150);
                return;
            }
        }
        IslandAccess.check(this,style,result->{
            if(ticket!=accessRequest || !resumed || isFinishing() || isDestroyed() || style!=RouteOptions.popup.style)return;
            access=result;
            if(RouteOptions.island(style)){
                Boolean supported=result.notifications && result.channelOpen?result.focus:Boolean.FALSE;
                if(supported!=null && prefs.getBoolean("nativeIsland",false)!=supported){
                    prefs.edit().putBoolean("nativeIsland",supported).apply();
                    RuleBook.publish(this,RuleBook.bridge(this),rules);
                }
            }
            if(tab==SETTINGS && !labOpen && contributor==null)rebuild();
            boolean first=!prefs.getBoolean("offeredIslandSetup",false);
            boolean prompt=first || offerAccess;
            offerAccess=false;
            if(first)prefs.edit().putBoolean("offeredIslandSetup",true).apply();
            if(accessDialog!=null)renderAccess();
            else if(prompt && (!result.ready() || (result.startup!=null && result.autostart==null
                    && !prefs.getBoolean("backgroundOffered",false))))islandSetup();
        });
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==150 && resumed)root.post(this::askNotifications);
    }
    private void permissionPage(Intent page){
        try{startActivity(page);}
        catch(RuntimeException e){
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
            catch(RuntimeException missing){toast(t("请在系统设置中找到链选","Find LinkChoice in system settings"));}
        }
    }
    private void notifications(){
        Intent page=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
        if(access!=null && access.notifications && !access.channelOpen){
            page.setAction(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_CHANNEL_ID,IslandReceiver.channel(access.style));
        }
        permissionPage(page);
    }
    private String accessTitle(){
        if(RouteOptions.island(RouteOptions.popup.style))return t("原生岛权限","Native island permissions");
        return t("复制通知权限","Copy notification access");
    }
    private String accessSummary(){
        if(access==null)return t("查看系统设置","View system settings");
        if(!access.notifications || !access.channelOpen)return t("请开启复制通知","Allow copy notifications");
        if(access.style==RouteOptions.LIVE && !Boolean.TRUE.equals(access.focus))
            return t("当前使用普通通知","Using standard notifications");
        if(Boolean.FALSE.equals(access.focus))return t("请开启焦点通知","Allow focus notifications");
        if(Boolean.FALSE.equals(access.autostart))return t("请开启后台自启动","Allow background autostart");
        if(access.startup!=null && access.autostart==null)return t("通知与后台运行设置","Notifications and background access");
        if(access.focus==null)return t("请在系统设置中确认","Check in system settings");
        return Boolean.TRUE.equals(access.autostart)?t("通知和后台自启动已开启","Notifications and autostart enabled"):
                t("通知已开启","Notifications enabled");
    }
    private void islandSetup(){
        if(isFinishing() || isDestroyed() || accessDialog!=null || RouteOptions.popup.style==RouteOptions.ICON)return;
        prefs.edit().putBoolean("offeredIslandSetup",true).apply();
        accessRows=col();accessRows.setPadding(dp(20),dp(8),dp(20),dp(4));
        ScrollView view=new ScrollView(this);view.addView(accessRows);
        accessDialog=new AlertDialog.Builder(this).setTitle(accessTitle())
                .setView(view).setPositiveButton(t("完成","Done"),null).create();
        accessDialog.setOnDismissListener(dialog->{accessDialog=null;accessRows=null;});
        accessDialog.show();styleDialog(accessDialog);renderAccess();
    }
    private void renderAccess(){
        accessRows.removeAllViews();
        boolean island=RouteOptions.island(RouteOptions.popup.style);
        add(accessRows,text(t("通知只显示目标应用。去向图标无需通知权限。",
                "Only the app name is shown, never the copied text. Target icons do not need notification access."),14,muted,false),4);
        if(rules!=null && rules.isEmpty())add(accessRows,text(t("请先在首页同步云端规则或新建复制规则。",
                "Sync cloud rules or add a copy rule on Home."),14,muted,false),8);
        String on=t("已开启","Enabled"), check=t("前往系统设置确认","Check in system settings");
        String notice=access==null?check:!access.notifications?t("前往开启通知","Allow notifications"):
                !access.channelOpen?t("开启通知类别","Enable notification channel"):
                !island?on:access.focus==null?check:access.focus?on:t("前往开启焦点通知","Allow focus notifications");
        titleRow(accessRows,Icon.BELL,island?t("通知与焦点通知","Notifications & focus"):t("复制通知","Copy notifications"),notice,this::notifications);
        if(RouteOptions.popup.style==RouteOptions.LIVE){
            insetDivider(accessRows,51);
            titleRow(accessRows,Icon.COPY,t("实时通知","Live updates"),
                    access!=null && Boolean.TRUE.equals(access.focus)?on:t("未开启时使用普通通知","Standard notifications when off"),
                    ()->permissionPage(CopySurface.promotionSettings(this)));
        }
        StartupPage page=access==null?null:access.startup;
        if(page==null && access!=null && !StartupPage.candidates(Build.BRAND,Build.MANUFACTURER).isEmpty()){
            insetDivider(accessRows,51);
            titleRow(accessRows,Icon.POWER,t("应用详情","App info"),
                    t("系统未提供自启动直达入口","No direct autostart shortcut"),
                    ()->permissionPage(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        }
        if(page!=null){
            prefs.edit().putBoolean("backgroundOffered",true).apply();
            insetDivider(accessRows,51);
            String start=access.autostart==null?t("在系统中查看链选的设置","Check LinkChoice in system settings"):
                    access.autostart?on:t("在列表中开启「链选」","Enable LinkChoice in the list");
            titleRow(accessRows,Icon.POWER,page.battery?t("后台运行","Background access"):t("后台自启动","Background autostart"),start,
                    ()->permissionPage(page.intent));
        }
        accessDialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(access!=null && access.ready()?t("完成","Done"):t("稍后设置","Later"));
    }
    private void chooseColor(){
        String[] names=Palette.names();
        int[] selected={colorKey};
        LinearLayout choices=col();
        choices.setPadding(dp(17),dp(14),dp(17),dp(5));
        ScrollView window=new ScrollView(this);window.addView(choices);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(t("主题色","Accent color")).setView(window)
                .setNegativeButton(t("取消","Cancel"),null)
                .setPositiveButton(t("应用","Apply"),(d,w)->{
                    if(selected[0]==colorKey)return;
                    prefs.edit().putInt("colorKey",selected[0]).apply();recreate();
                }).create();

        // Preview the same gradient and launcher artwork without switching aliases.
        LinearLayout preview=row();preview.setPadding(dp(16),dp(14),dp(16),dp(14));
        ImageView mark=new ImageView(this);
        if(Build.VERSION.SDK_INT>=29)mark.setForceDarkAllowed(false);
        preview.addView(mark,dp(46),dp(46));
        LinearLayout caption=col();caption.setPadding(dp(12),0,0,0);
        TextView chosen=text("",18,0xffffffff,true);
        chosen.setShadowLayer(dp(2),0,dp(1),0x36000000);
        caption.addView(chosen);
        TextView subtitle=text(t("桌面图标预览","Launcher preview"),12,0xffffffff,false);
        subtitle.setShadowLayer(dp(2),0,dp(1),0x51000000);
        add(caption,subtitle,2);
        weight(preview,caption);add(choices,preview,0);
        LinearLayout[] cells=new LinearLayout[names.length];
        TextView[] swatches=new TextView[names.length];
        Configuration config=getResources().getConfiguration();
        int columns=config.fontScale>1.25f || (RuleBook.english && config.screenWidthDp/config.fontScale<350)?2:
                RuleBook.english || config.screenWidthDp<350?3:4;
        Runnable paint=()->{
            int key=selected[0],color=(dark?Palette.NIGHT:Palette.DAY)[key];
            GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.BL_TR,Palette.hero(key,dark));
            bg.setCornerRadius(dp(20));preview.setBackground(bg);
            chosen.setText(names[key]);
            mark.setImageResource(getResources().getIdentifier(Palette.icon(key),"mipmap",getPackageName()));
            for(int n=0;n<names.length;n++){
                boolean on=n==key;
                cells[n].setSelected(on);
                cells[n].setBackground(ripple(on?Palette.tile(paper,color,dark):0,16));
                swatches[n].setText(on?"✓":"");
            }
        };
        LinearLayout line=null;
        for(int i=0;i<names.length;i++){
            if(i%columns==0){line=row();add(choices,line,i==0?12:4);}
            int index=i;
            LinearLayout cell=col();cells[i]=cell;
            cell.setGravity(Gravity.CENTER);cell.setPadding(0,dp(8),0,dp(7));
            cell.setContentDescription(names[i]);
            TextView swatch=text("",18,0xffffffff,true);
            swatch.setShadowLayer(dp(2),0,1,0x70000000);swatch.setGravity(Gravity.CENTER);
            GradientDrawable sample=new GradientDrawable(GradientDrawable.Orientation.BL_TR,Palette.sample(i));
            sample.setShape(GradientDrawable.OVAL);
            swatch.setBackground(sample);swatches[i]=swatch;
            cell.addView(swatch,dp(35),dp(35));
            TextView label=text(names[i],13,ink,true);label.setGravity(Gravity.CENTER);
            add(cell,label,4);
            cell.setOnClickListener(v->{selected[0]=index;paint.run();});
            weight(line,cell);
        }
        dlg.show();styleDialog(dlg);paint.run();
    }
    private String popupName(int style){
        if(style==RouteOptions.NOTIFICATION)return t("普通通知","Standard notification");
        if(style==RouteOptions.LIVE)return access!=null && !Boolean.TRUE.equals(access.focus)
                ?t("普通通知","Standard notification"):t("实时通知","Live update");
        return style==RouteOptions.ICON?t("去向图标","Target icon"):t("原生岛","Native island");
    }
    private int launcherResource(){
        return getResources().getIdentifier(Palette.icon(colorKey),"mipmap",getPackageName());
    }
    private void selectSegment(TextView button,boolean active){
        button.setSelected(active);
        button.setTextColor(active?ink:muted);
        int fill=active?Palette.mix(paper,accent,dark?.20f:.13f):0;
        button.setBackground(ripple(fill,20));
    }
    private IconPreview iconPreview;
    private void popupSettings(){
        RouteOptions.Popup p=RouteOptions.popup;
        int[] v={p.style,p.size,p.seconds,p.x,p.y,p.custom?1:0};
        LinearLayout form=col();form.setPadding(dp(18),dp(14),dp(18),dp(4));
        ScrollView box=new ScrollView(this);box.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t("弹出方式选择","Copy popup")).setView(box)
                .setNegativeButton(t("取消","Cancel"),null)
                .setNeutralButton(t("恢复默认","Reset"),(d,w)->savePopup(new RouteOptions.Popup(RouteOptions.STANDARD).withStyle(surface.initial())))
                .setPositiveButton(t("保存","Save"),(d,w)->{
                    if(v[0]!=RouteOptions.ICON || v[5]==0){
                        // A mode change in landscape should not overwrite hidden custom offsets.
                        v[3]=p.x;v[4]=p.y;
                    }
                    savePopup(IconPreview.encode(v));
                }).create();
        IconPreview preview=new IconPreview(this,dialog,launcherResource(),v);
        iconPreview=preview;
        dialog.setOnDismissListener(d->{preview.hide();if(iconPreview==preview)iconPreview=null;});
        LinearLayout modes=row();add(form,modes,0);
        modes.setPadding(dp(3),dp(3),dp(3),dp(3));modes.setBackground(shape(canvas,22));
        LinearLayout positions=row();add(form,positions,10);
        LinearLayout offsets=col();
        TextView hint=text("",13,muted,false);add(form,hint,12);
        LinearLayout iconOptions=col();
        boolean nativeMode=surface!=CopySurface.STANDARD_ONLY;
        int[] modesOffered=nativeMode?new int[]{RouteOptions.ICON,surface.preferred(),RouteOptions.NOTIFICATION}
                :new int[]{RouteOptions.ICON,RouteOptions.NOTIFICATION};
        TextView[] choices=new TextView[modesOffered.length];
        for(int i=0;i<choices.length;i++){
            int mode=modesOffered[i];
            String label=mode==RouteOptions.NATIVE_ISLAND?t("原生岛","Native island"):mode==RouteOptions.LIVE?t("实时通知","Live"):
                    mode==RouteOptions.NOTIFICATION?t("普通通知","Notification"):t("去向图标","Target icon");
            TextView button=text(label,14,ink,true);
            button.setMinHeight(dp(42));button.setGravity(Gravity.CENTER);
            weight(modes,button);choices[i]=button;
        }
        TextView[] buttons={text(t("默认","Default"),14,ink,true),text(t("自定义","Custom"),14,ink,true)};
        positions.setPadding(dp(3),dp(3),dp(3),dp(3));positions.setBackground(shape(canvas,22));
        for(TextView button:buttons){
            button.setGravity(Gravity.CENTER);button.setMinHeight(dp(40));
            weight(positions,button);
        }
        TextView pairing=text(t("与小米复制建议同时出现时，跟随系统收起。","When paired with Xiaomi suggestions, both close with the system."),12,muted,false);
        Runnable update=()->{
            boolean island=RouteOptions.island(v[0]),icon=v[0]==RouteOptions.ICON;
            pairing.setVisibility(miuiBubble && (icon || island)?View.VISIBLE:View.GONE);
            positions.setVisibility(icon?View.VISIBLE:View.GONE);
            offsets.setVisibility(icon && v[5]==1?View.VISIBLE:View.GONE);
            iconOptions.setVisibility(icon?View.VISIBLE:View.GONE);
            for(int i=0;i<choices.length;i++)selectSegment(choices[i],modesOffered[i]==v[0]);
            for(int i=0;i<buttons.length;i++)selectSegment(buttons[i],v[5]==i);
            if(island)hint.setText(t("轻点打开应用，部分机型可下拉打开小窗。",
                    "Tap the native island to open the app. Swipe down for a floating window on supported devices."));
            else if(v[0]==RouteOptions.LIVE)hint.setText(t("复制后限时确认跳转，系统决定是否在状态栏显示倒计时。未获实时通知权限时使用普通通知。",
                    "Confirm before the countdown ends. Android controls the status chip. Standard notifications are used when live updates are off."));
            else if(!icon)hint.setText(t("轻点通知打开目标应用，到时自动收起。",
                    "Tap the notification to open the target app. Copied text stays private. The notification expires automatically."));
            else hint.setText(v[5]==1?t("以屏幕中心为原点，向右、向下为正。","Offsets from screen center. Positive values move right and down."):
                    t("图标显示在前置摄像头下方。未识别到前摄位置时，显示在顶部居中。","Below the front camera, or at the top center if its position is unknown."));
        };
        for(int i=0;i<choices.length;i++){
            int mode=modesOffered[i];
            choices[i].setOnClickListener(b->{
                v[0]=mode;
                update.run();
                if(v[0]==RouteOptions.ICON)preview.show();else preview.hide();
            });
        }
        for(int i=0;i<buttons.length;i++){int n=i;buttons[i].setOnClickListener(b->{
            v[5]=n;
            update.run();
            if(v[0]==RouteOptions.ICON)preview.show();
        });}
        add(form,iconOptions,0);
        PopupSlider size=new PopupSlider(iconOptions,t("图标大小","Icon size"),v,1,preview);
        size.range(28,80);
        add(iconOptions,offsets,0);
        PopupSlider horizontal=new PopupSlider(offsets,t("横向偏移 X","Horizontal offset X"),v,3,preview);
        PopupSlider vertical=new PopupSlider(offsets,t("纵向偏移 Y","Vertical offset Y"),v,4,preview);
        size.onResize=()->{
            CopyJump.IconArea area=CopyJump.iconArea(getWindow().getDecorView(),v[1]);
            if(area==null)return;
            horizontal.range(area.minX(),area.maxX());
            vertical.range(area.minY(),area.maxY());
        };
        size.onResize.run();
        new PopupSlider(form,t("消失时间","Duration"),v,2,preview).range(2,15);
        if(miuiBubble)add(form,pairing,8);
        update.run();
        dialog.show();styleDialog(dialog,332);
    }
    private final class PopupSlider implements SeekBar.OnSeekBarChangeListener {
        final int key;
        final int[] values;
        final TextView value;
        final SeekBar bar;
        final IconPreview preview;
        final String unit;
        Runnable onResize;
        boolean initialized;
        PopupSlider(LinearLayout parent,String label,int[] values,int key,IconPreview preview){
            this.values=values;this.key=key;this.preview=preview;
            unit=key==2?t(" 秒"," s"):" dp";
            LinearLayout header=row();weight(header,text(label,14,ink,true));
            value=text("",14,ink,true);header.addView(value);add(parent,header,12);
            bar=new SeekBar(MainActivity.this);
            bar.setProgressTintList(ColorStateList.valueOf(accent));bar.setThumbTintList(ColorStateList.valueOf(accent));
            bar.setContentDescription(label);bar.setMinimumHeight(dp(36));
            bar.setOnSeekBarChangeListener(this);
            add(parent,bar,0);
            if(key==3 || key==4){
                LinearLayout stops=row();add(parent,stops,0);
                stop(stops,key==3?t("左侧","Left"):t("顶部","Top"),-1);
                stop(stops,t("居中","Center"),0);
                stop(stops,key==3?t("右侧","Right"):t("底部","Bottom"),1);
            }
        }
        private void stop(LinearLayout stops,String label,int side){
            TextView button=text(label,12,muted,false);
            button.setGravity(Gravity.CENTER);button.setMinHeight(dp(32));
            button.setContentDescription(bar.getContentDescription()+" · "+label);
            button.setBackground(ripple(0,16));
            button.setOnClickListener(v->{
                bar.setProgress(side<0?bar.getMin():side>0?bar.getMax():0);
                preview.show();
            });
            weight(stops,button);
        }
        void range(int low,int high){
            int current=values[key];
            // Keep an icon pinned to the chosen edge when its size changes.
            if(initialized && current!=0){
                if(current==bar.getMin())current=low;
                else if(current==bar.getMax())current=high;
            }
            bar.setMax(high);bar.setMin(low);
            bar.setProgress(Math.min(high,Math.max(low,current)));
            update(bar.getProgress());
            initialized=true;
        }
        private void update(int progress){
            values[key]=progress;
            value.setText(progress+unit);
        }
        public void onProgressChanged(SeekBar bar,int progress,boolean user){
            update(progress);
            if(!user)return;
            if(onResize!=null)onResize.run();
            if(key==2)preview.reschedule();else preview.show();
        }
        public void onStartTrackingTouch(SeekBar bar){}
        public void onStopTrackingTouch(SeekBar bar){if(key!=2)preview.show();}
    }
    private void savePopup(String value){
        accessRequest++;
        access=null;
        prefs.edit().putString(RouteOptions.POPUP,value).apply();reload();rebuild();
        offerAccess=RouteOptions.popup.style!=RouteOptions.ICON;
        if(offerAccess)root.post(this::askNotifications);
    }
    private android.app.Dialog supportDialog;
    private SupportCode selectedCode;
    private final Set<SupportCode> saving=EnumSet.noneOf(SupportCode.class);
    private Runnable refreshSupport;

    private void showSupport(SupportCode first){
        if(isFinishing() || isDestroyed() || supportDialog!=null)return;
        android.app.Dialog dialog=new android.app.Dialog(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        ScrollView scroller=new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        LinearLayout panel=col();
        panel.setPadding(dp(20),dp(12),dp(20),dp(20));
        scroller.addView(panel);
        LinearLayout header=row();
        header.addView(new DashboardArt.Glyph(this,Icon.HEART,accent),dp(22),dp(22));
        TextView title=text(t("支持开发","Support development"),20,ink,true);
        title.setPadding(dp(9),0,0,0);
        weight(header,title);
        View close=new DashboardArt.Glyph(this,Icon.CLOSE,muted);
        close.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        close.setContentDescription(t("关闭","Close"));
        close.setBackground(ripple(0,22));
        close.setPadding(dp(11),dp(11),dp(11),dp(11));
        close.setOnClickListener(v->dialog.dismiss());
        header.addView(close,dp(44),dp(44));
        panel.addView(header);
        add(panel,text(t("感谢你支持 LinkChoice 持续更新。","Thank you for supporting LinkChoice."),14,muted,false),1);

        LinearLayout tabs=row();
        tabs.setBackground(shape(canvas,22));
        tabs.setPadding(dp(4),dp(4),dp(4),dp(4));
        add(panel,tabs,16);
        TextView[] methods=new TextView[SupportCode.values().length];
        for(SupportCode code:SupportCode.values()){
            TextView item=action(code.label());
            item.setMinHeight(dp(40));
            item.setOnClickListener(v->{
                if(selectedCode==code)return;
                selectedCode=code;
                refreshSupport.run();
            });
            methods[code.ordinal()]=item;
            weight(tabs,item);
        }
        ImageView image=new ImageView(this);
        image.setImageTintList(null);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(Build.VERSION.SDK_INT>=29)image.setForceDarkAllowed(false);
        GradientDrawable frame=shape(0xffffffff,19);
        frame.setStroke(dp(1),border);
        image.setBackground(frame);
        image.setPadding(dp(14),dp(14),dp(14),dp(14));
        int width=Math.min(dp(356),Math.max(dp(200),root.getWidth()-dp(32)));
        int edge=Math.min(dp(230),width-dp(48));
        LinearLayout.LayoutParams preview=new LinearLayout.LayoutParams(edge,edge);
        preview.gravity=Gravity.CENTER_HORIZONTAL;
        preview.topMargin=dp(18);
        panel.addView(image,preview);
        TextView hint=text("",13,muted,false);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(2),1);
        add(panel,hint,12);
        LinearLayout actions=row();
        TextView save=action("");
        save.setBackground(ripple(tint,16));
        weight(actions,save);
        View gap=new View(this);
        actions.addView(gap,dp(10),1);
        TextView open=action("");
        open.setBackground(ripple(accent,16));
        open.setTextColor(dark?0xff101921:0xffffffff);
        weight(actions,open);
        add(panel,actions,16);

        selectedCode=first;
        supportDialog=dialog;
        refreshSupport=()->{
            SupportCode code=selectedCode;
            for(SupportCode entry:SupportCode.values()){
                TextView item=methods[entry.ordinal()];
                boolean selected=entry==code;
                item.setSelected(selected);
                item.setTextColor(selected?ink:muted);
                item.setBackground(ripple(selected?paper:0,19));
                android.text.SpannableString label=new android.text.SpannableString("●  "+entry.label());
                label.setSpan(new android.text.style.ForegroundColorSpan(entry==SupportCode.WECHAT?0xff08b968:0xff1978ff),0,1,0);
                label.setSpan(new android.text.style.RelativeSizeSpan(.76f),0,1,0);
                item.setText(label);
                item.setContentDescription(entry.label());
            }
            if(image.getTag()!=code){
                image.setImageDrawable(null);
                image.setTag(null);
                try{
                    image.setImageBitmap(code.preview(this));
                    image.setTag(code);
                }catch(java.io.IOException|RuntimeException unavailable){
                    toast(t("收款码加载失败","Could not load QR code"));
                }
            }
            image.setContentDescription(t(code.label()+"收款码",code.label()+" QR code"));
            hint.setText(t("保存图片后，用"+code.app()+"「扫一扫」从相册识别。",
                    "Save the image, then select it in "+code.app()+"’s scanner."));
            boolean busy=saving.contains(code);
            save.setText(busy?t("正在保存…","Saving…"):Build.VERSION.SDK_INT>=29?
                    t("保存到相册","Save to gallery"):t("保存图片","Save image"));
            save.setEnabled(!busy && image.getTag()==code);
            Intent launch=getPackageManager().getLaunchIntentForPackage(code.pkg);
            int visibility=launch==null?View.GONE:View.VISIBLE;
            gap.setVisibility(visibility);
            open.setVisibility(visibility);
            open.setText(t("打开"+code.app(),"Open "+code.app()));
            open.setOnClickListener(v->{
                try{startActivity(launch);}catch(RuntimeException unavailable){toast(t("无法打开应用","Could not open app"));}
            });
        };
        save.setOnClickListener(v->{
            if(Build.VERSION.SDK_INT>=29)saveCode(selectedCode,null);
            else try{selectedCode.chooseDocument(this);}
            catch(RuntimeException unavailable){toast(t("无法打开文件选择器","File picker unavailable"));}
        });
        dialog.setOnDismissListener(d->{
            if(dialog==supportDialog){supportDialog=null;refreshSupport=null;selectedCode=null;}
        });
        dialog.setContentView(scroller);
        dialog.setCanceledOnTouchOutside(true);
        dialog.getWindow().setBackgroundDrawable(shape(paper,28));
        dialog.getWindow().setDimAmount(.36f);
        refreshSupport.run();
        dialog.show();
        dialog.getWindow().setLayout(width,-2);
    }

    private void saveCode(SupportCode code,Uri uri){
        if(!saving.add(code))return;
        if(refreshSupport!=null)refreshSupport.run();
        Context app=getApplicationContext();
        new Thread(()->{
            boolean saved;
            try{code.save(app.getContentResolver(),app,uri);saved=true;}
            catch(java.io.IOException|RuntimeException error){saved=false;}
            String result=saved?t(code.label()+"收款码已保存",code.label()+" QR code saved"):
                    t("保存失败，请检查可用空间","Could not save the image. Check available space.");
            runOnUiThread(()->{
                saving.remove(code);
                if(isFinishing() || isDestroyed())return;
                if(refreshSupport!=null)refreshSupport.run();
                toast(result);
            });
        },"LinkChoice save image").start();
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        int i=request-SupportCode.CREATE_FILE;
        if(i>=0 && i<SupportCode.values().length && result==RESULT_OK && data!=null && data.getData()!=null)
            saveCode(SupportCode.values()[i],data.getData());
    }

    @Override protected void onDestroy(){
        if(accessDialog!=null)accessDialog.dismiss();
        if(supportDialog!=null)supportDialog.dismiss();
        super.onDestroy();
    }

    private void contributorsPage(){
        LinearLayout group=card();add(page,group,16);
        LinearLayout line=row();line.setMinimumHeight(dp(86));
        line.setBackground(ripple(0,16));
        ImageView avatar=new ImageView(this);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackground(shape(tint,28));avatar.setClipToOutline(true);
        if(Build.VERSION.SDK_INT>=29)avatar.setForceDarkAllowed(false);
        line.addView(avatar,dp(52),dp(52));
        LinearLayout labels=col();labels.setPadding(dp(14),dp(10),dp(5),dp(10));
        TextView name=text("",17,ink,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(name);
        add(labels,text(t("液态玻璃效果与弹簧动效","Liquid glass and spring animations"),14,muted,false),4);
        weight(line,labels);
        line.addView(new DashboardArt.Glyph(this,Icon.ARROW,accent),dp(19),dp(19));
        line.setOnClickListener(v->{
            try{
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(Contributor.PROFILE)).setPackage("com.coolapk.market"));
            }catch(RuntimeException unavailable){browse(Contributor.PROFILE);}
        });
        group.addView(line);
        contributor.bind(name,avatar);
    }

    private LinearLayout settingsGroup(String label){
        TextView heading=text(label,14,ink,true);
        heading.setPadding(dp(9),0,dp(4),0);
        if(Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        add(page,heading,compact?12:17);
        LinearLayout group=card();
        add(page,group,8);
        return group;
    }
    private void settingsPage(){
        String[] themes={t("跟随系统","System"),t("浅色","Light"),t("深色","Dark")};
        LinearLayout display=settingsGroup(t("外观与语言","Appearance & language"));
        titleRow(display,Icon.GLOBE,t("语言","Language"),RuleBook.english?"English":"简体中文",()->
                choose(t("语言","Language"),new String[]{"简体中文","English"},RuleBook.english?1:0,i->{
                    if((i==1)==RuleBook.english)return;
                    prefs.edit().putString("language",i==0?"zh":"en").apply();recreate();
                }));
        insetDivider(display,51);
        titleRow(display,Icon.MOON,t("主题","Theme"),themes[theme],()->
                choose(t("主题","Theme"),themes,theme,i->{prefs.edit().putInt("theme",i).apply();recreate();}));
        insetDivider(display,51);
        titleRow(display,Icon.PALETTE,t("主题色","Accent color"),Palette.names()[colorKey],this::chooseColor);
        insetDivider(display,51);
        toggleRow(display,Icon.DOCK,t("悬浮底栏","Floating navigation"),t("关闭后固定在屏幕底部","Turn off for a fixed tab bar"),floating,
                on->{prefs.edit().putBoolean("floating",on).apply();recreate();});
        insetDivider(display,51);
        boolean hidden=launcherIcon.hidden();
        toggleRow(display,Icon.EYE,t("隐藏桌面图标","Hide launcher icon"),t("可从 LSPosed 模块页进入","Open from the LSPosed module page"),hidden,on->{
            if(on) {
                AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t("隐藏桌面图标？","Hide launcher icon?"))
                        .setMessage(t("隐藏后，从 LSPosed 的模块设置入口打开 LinkChoice 即可恢复。","Use module settings in LSPosed to restore the icon."))
                        .setNegativeButton(t("取消","Cancel"),null).setPositiveButton(t("隐藏","Hide"),(d,w)->setHidden(true)).create();
                dialog.setOnDismissListener(d->rebuild());dialog.show();styleDialog(dialog);
            }else{setHidden(false);rebuild();}
        });
        LinearLayout tools=settingsGroup(t("点击与复制","Tap & copy"));
        titleRow(tools,Icon.RULES,t("弹出项排列顺序","Menu order"),t("调整链接菜单中各选项的位置","Reorder the link menu"),this::orderDialog);
        insetDivider(tools,51);
        titleRow(tools,Icon.COPY,t("弹出方式选择","Copy popup"),popupName(RouteOptions.popup.style),this::popupSettings);
        if(RouteOptions.popup.style!=RouteOptions.ICON){
            insetDivider(tools,51);
            titleRow(tools,Icon.BELL,accessTitle(),accessSummary(),this::islandSetup);
        }
        LinearLayout rulesGroup=settingsGroup(t("规则与测试","Rules & testing"));
        boolean mirror=prefs.getBoolean("mirror",false);
        String[] names={"GitHub",t("国内加速源","China mirror")};
        titleRow(rulesGroup,Icon.CLOUD,t("云端规则源","Cloud rule source"),names[mirror?1:0]+(mirror?" · gh-proxy.com":""),()->
                choose(t("云端规则源","Cloud rule source"),new String[]{"GitHub",names[1]+" · gh-proxy.com"},mirror?1:0,i->{
                    prefs.edit().putBoolean("mirror",i==1).apply();rebuild();
                }));
        insetDivider(rulesGroup,51);
        titleRow(rulesGroup,Icon.LAB,t("链接试验台","Link tester"),t("预览当前规则和菜单","Preview matching rules and menus"),()->{
            settingsScroll=scroll.getScrollY();labOpen=true;scrollY[SETTINGS]=0;render();
        });
        LinearLayout about=settingsGroup(t("关于与支持","About & support"));
        titleRow(about,Icon.REFRESH,t("检查更新","Check for updates"),t("当前版本 ","Current version ")+"v"+version,this::checkUpdate);
        insetDivider(about,51);
        titleRow(about,Icon.FEEDBACK,t("反馈建议","Send feedback"),t("酷安 · GitHub","Coolapk · GitHub"),()->
                styleDialog(new AlertDialog.Builder(this).setTitle(t("反馈建议","Send feedback"))
                .setItems(new String[]{t("酷安","Coolapk"),"GitHub"},(d,w)->browse(w==0?"https://www.coolapk.com/u/3766788":CloudRules.HOME+"/issues"))
                .setNegativeButton(t("取消","Cancel"),null).show(),304));
        insetDivider(about,51);
        titleRow(about,Icon.PEOPLE,t("贡献者","Contributors"),t("感谢参与 LinkChoice 开发的朋友","People who helped build LinkChoice"),()->{
            settingsScroll=scroll.getScrollY();scrollY[SETTINGS]=0;contributor=new Contributor();render();
        });
        insetDivider(about,51);
        titleRow(about,Icon.HEART,t("支持开发","Support development"),t("微信支付 · 支付宝","WeChat Pay · Alipay"),
                ()->showSupport(SupportCode.WECHAT));
        insetDivider(about,51);
        titleRow(about,Icon.ARROW,t("项目主页","Project home"),"GitHub · lp9258/LinkChoice",()->browse(CloudRules.HOME));
    }
    private void choose(String title,String[] choices,int selected,java.util.function.IntConsumer change){
        styleDialog(new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(choices,selected,(d,i)->{
            d.dismiss();if(i!=selected)change.accept(i);
        }).setNegativeButton(t("取消","Cancel"),null).show(),304);
    }
    private void toggleRow(LinearLayout parent,Icon icon,String name,String sub,boolean value,java.util.function.Consumer<Boolean> change){
        Switch control=ruleSwitch(value);control.setContentDescription(name);
        titleRow(parent,icon,name,sub,control::toggle);
        LinearLayout line=(LinearLayout)parent.getChildAt(parent.getChildCount()-1);
        line.removeViewAt(line.getChildCount()-1);line.addView(control);
        control.setOnCheckedChangeListener((v,on)->change.accept(on));
    }
    private void setHidden(boolean on){
        try {launcherIcon.setHidden(on,colorKey,RuleBook.english);}
        catch(RuntimeException unavailable){toast(t("无法修改图标","Cannot update launcher icon"));}
        rebuild();
    }
    private void checkUpdate(){
        if(checking)return;
        checking=true;toast(t("正在检查更新…","Checking for updates…"));
        new Thread(()->{
            String status;
            try {
                String tag=CloudRules.latest(prefs);
                status=CloudRules.newer(tag,version)?t("发现新版本 ","New release ")+tag:t("已是最新版本","Up to date");
            } catch(Exception e){status=t("检查失败，可前往发布页查看","Connection failed. Check the releases page.");}
            String message=status;
            runOnUiThread(()->{
                checking=false;if(isDestroyed()||isFinishing())return;
                styleDialog(new AlertDialog.Builder(this).setTitle(t("检查更新","Check for updates")).setMessage(message)
                        .setPositiveButton(t("查看发布页","Releases"),(d,w)->browse(CloudRules.HOME+"/releases"))
                        .setNegativeButton(t("关闭","Close"),null).show());
            });
        },"LinkChoice update check").start();
    }
    private void lab() {
        LinearLayout panel=card(); add(page,panel,16);
        panel.setPadding(dp(16),dp(17),dp(16),dp(16));
        LinearLayout prompt=row(); weight(prompt,text(RuleBook.t("测试内容","Test input"),16,ink,true));
        TextView sample=action(RuleBook.t("填入示例","Example")); sample.setMinHeight(dp(30)); prompt.addView(sample);
        add(panel,prompt,0);
        labInput=field(RuleBook.t("输入或粘贴网址、文字","Type or paste a URL or text"),input);
        labInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        labInput.setSingleLine(false); labInput.setMaxLines(4);
        labInput.setGravity(Gravity.TOP|Gravity.START);
        labInput.setPadding(dp(14),dp(13),dp(14),dp(13)); labInput.setMinHeight(dp(94));
        sample.setOnClickListener(v->{labInput.setText(SAMPLE); labInput.setSelection(SAMPLE.length());});
        add(panel,labInput,11);
        labInput.setOnEditorActionListener((v,id,e)->{test();return true;});
        LinearLayout source=row(); add(panel,source,7);
        weight(source,text(RuleBook.t("模拟来源","Source"),14,muted,false));
        TextView select=action(HOSTS[host]+"  ▾"); source.addView(select);
        select.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(RuleBook.t("模拟来源","Source")).setSingleChoiceItems(HOSTS,host,(d,i)->{
            host=i; select.setText(HOSTS[i]+"  ▾"); d.dismiss(); if (tested) test();
        }).show());
        TextView run=text(RuleBook.t("检查匹配","Check rules"),16,dark?0xFF151925:0xFFFFFFFF,true);
        run.setGravity(Gravity.CENTER); run.setMinHeight(dp(49)); run.setBackground(ripple(accent,25));
        run.setOnClickListener(v->test()); add(panel,run,9);
        result=col(); add(page,result,18);
        if (tested) showResult(); else showTip();
        labInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) {
                input=s.toString(); if (tested) { tested=false; showTip(); }
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
    }
    private void showTip() {
        result.removeAllViews();
        LinearLayout tip=row(); tip.setPadding(dp(6),0,dp(6),0);
        tip.addView(new DashboardArt.Glyph(this,Icon.SHIELD,muted),dp(17),dp(17));
        TextView hint=text(RuleBook.t("仅在本机检查，不会访问链接或启动应用。","Matches are checked locally."),13,muted,false);
        hint.setPadding(dp(7),0,0,0); weight(tip,hint); result.addView(tip);
    }
    private void test() {
        input=labInput.getText().toString(); tested=true;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(labInput.getWindowToken(),0);
        showResult();
    }
    private void showResult() {
        result.removeAllViews();
        Uri url=WebRoute.webUri(WebRoute.QQ,input.trim());
        if (input.trim().isEmpty()) { labInput.setError(RuleBook.t("请输入网址或文字","Enter a URL or text")); return; }
        boolean kept=WebRoute.keepInApp(PACKAGES[host],url)||RouteOptions.excluded(PACKAGES[host],input,url);
        List<RuleBook.Rule> usable=new ArrayList<>();
        for(RuleBook.Rule item:rules)if(availableTargets.contains(item.pkg))usable.add(item);
        RuleBook.Rule rule=RuleBook.match(usable,input,url);
        AppRoute route=AppRoute.find(this,input,url,rule);
        LinearLayout card=card(); add(result,card,0);
        String title=kept?t("由"+HOSTS[host]+"内置处理","Handled by "+HOSTS[host]):rule==null?(url==null?RuleBook.t("未匹配文字规则","No text match"):RuleBook.t("使用标准菜单","Standard menu")):RuleBook.t("命中 ","Match · ")+rule.pattern();
        String detail=kept?RuleBook.t("此类链接在该来源内直接打开。","Opens directly in this source app."):rule==null?(url==null?t("请检查完整文字或组合关键词。","Check the exact text or required keywords."):RuleBook.t("可选择内置、浏览器或复制。","Open here, in a browser or copy.")):
                route==null?RuleBook.t("目标应用未安装或不可用","Target unavailable"):route.label;
        staticRow(card,t("点击 · ","Tap · ")+title,detail);
        CopyJump.Match copied=CopyJump.match(usable,input);
        divider(card);
        if(copied==null)staticRow(card,t("复制 · 未匹配","Copy · No match"),t("复制时保持原样","No suggestion"));
        else staticRow(card,t("复制 · ","Copy · ")+copied.rule.pattern(),appLabel(copied.rule.pkg));
        if (!kept && (url!=null || route!=null)) {
            divider(card); titleRow(card,Icon.LINK,RuleBook.t("预览菜单","Preview menu"),url==null?RuleBook.t("文字","Text"):url.getHost(),()->preview(card,input,url));
        }
    }
    private void preview(View source,String content,Uri url) {
        int[] pos=new int[2]; source.getLocationOnScreen(pos);
        LinkMenu.onTouchDown(this,android.os.SystemClock.uptimeMillis());
        LinkMenu.showContent(this,source,new Point(pos[0]+source.getWidth()/2,pos[1]+source.getHeight()),content,url,null,choice->{
            if (choice==LinkMenu.Choice.INTERNAL) new AlertDialog.Builder(this).setTitle(RuleBook.t("内置打开预览","Open here"))
                    .setMessage(url+RuleBook.t("\n\n在聊天中，此项会继续使用原应用打开。","\n\nThe source app handles this option in a chat.")).setPositiveButton(RuleBook.t("完成","Done"),null).show();
            if (choice==LinkMenu.Choice.EXTERNAL) {
                try { BrowserActivity.openDefault(this,url); } catch (RuntimeException e) { toast(RuleBook.t("无法启动默认浏览器","Could not open the default browser")); }
            }
        });
    }

    private void section(String label,String link,Runnable click) {
        LinearLayout header=row(); header.setMinimumHeight(dp(compact?41:48)); header.setPadding(dp(4),0,0,0); add(page,header,compact?3:10);
        TextView title=text(label,17,ink,true);
        if(Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        weight(header,title);
        if(click!=null){
            TextView a=action(link);
            a.setTextColor(ink);
            if(compact)a.setMinHeight(dp(41));
            a.setOnClickListener(v->click.run());
            header.addView(a);
        }
    }
    private TextView action(String label) {
        TextView a=text(label,14,tab==SETTINGS?ink:accent,true); a.setGravity(Gravity.CENTER); a.setMinHeight(dp(48));
        a.setPadding(dp(6),0,dp(6),0); a.setBackground(ripple(0,12)); return a;
    }
    private void titleRow(LinearLayout parent,Icon glyph,String title,String sub,Runnable click) {
        LinearLayout line=row(); line.setMinimumHeight(dp(compact?56:66)); line.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout tile=new FrameLayout(this);
        tile.setBackground(shape(tint,13));
        tile.addView(new DashboardArt.Glyph(this,glyph,accent),new FrameLayout.LayoutParams(dp(21),dp(21),Gravity.CENTER));
        line.addView(tile,dp(39),dp(39));
        LinearLayout labels=col(); labels.setPadding(dp(12),dp(5),dp(5),dp(5));
        labels.addView(text(title,16,ink,true)); add(labels,text(sub,13,muted,false),2); weight(line,labels);
        if(click!=null){
            line.addView(new DashboardArt.Glyph(this,Icon.NEXT,muted),dp(17),dp(17));
            line.setBackground(ripple(0,12));line.setOnClickListener(v->click.run());
        } else line.setAlpha(.65f);
        parent.addView(line);
    }
    private void staticRow(LinearLayout parent,String title,String sub) {
        LinearLayout group=col(); group.setPadding(0,dp(12),0,dp(12));
        group.addView(text(title,16,ink,true)); add(group,text(sub,14,muted,false),4); parent.addView(group);
    }
    private void insetDivider(LinearLayout parent,int inset) {
        View v=new View(this); v.setBackgroundColor(border);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,1); p.setMarginStart(dp(inset));
        parent.addView(v,p);
    }
    private void divider(LinearLayout parent) {
        View v=new View(this); v.setBackgroundColor(border); parent.addView(v,-1,1);
    }
    private EditText field(String hint,String value) {
        EditText e=new EditText(this); e.setTextSize(16); e.setTextColor(ink); e.setHintTextColor(muted);
        e.setSingleLine(); e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE); e.setHint(hint); e.setText(value);
        e.setSelectAllOnFocus(true); e.setPadding(dp(12),0,dp(12),0); e.setMinHeight(dp(49));
        GradientDrawable g=shape(canvas,13); g.setStroke(dp(1),border); e.setBackground(g);
        return e;
    }
    private TextView text(String label,int size,int color,boolean medium) {
        TextView t=new TextView(this); t.setText(label); t.setTextSize(size); t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return t;
    }
    private LinearLayout col() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout card() {
        LinearLayout c=col(); GradientDrawable g=shape(paper,23); c.setBackground(g);
        c.setPadding(dp(15),dp(compact?4:6),dp(15),dp(compact?4:6)); return c;
    }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    private RippleDrawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|(dark?0x2a000000:0x18000000)),shape(color,radius),shape(-1,radius));
    }
    private void weight(LinearLayout l,View v) { l.addView(v,new LinearLayout.LayoutParams(0,-2,1)); }
    private void add(LinearLayout l,View v,int margin) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(margin); l.addView(v,lp);
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}
