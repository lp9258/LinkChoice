package dev.local.linkchoice;

import android.app.Activity;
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
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import static dev.local.linkchoice.DashboardArt.Icon;

public final class MainActivity extends Activity {
    private static final String[] TABS = {"概览","规则","试链"};
    private static final Icon[] ICONS = {Icon.HOME,Icon.RULES,Icon.LAB};
    private static final String[] HOSTS = {"普通网页","QQ","微信","酷安","Telegram"};
    private static final String[] PACKAGES = {"",WebRoute.QQ,WebRoute.WECHAT,WebRoute.COOLAPK,WebRoute.TELEGRAM};
    private static final String SAMPLE = "github.com/lp9258/LinkChoice";
    private boolean dark, connected, synced, tested;
    private int ink, muted, paper, canvas, accent, tint, border;
    private int tab, host;
    private int[] scrollY = new int[3];
    private String input = SAMPLE;
    private List<RuleBook.Rule> rules;
    private FrameLayout root, wrap;
    private ScrollView scroll;
    private LinearLayout page;
    private DashboardArt.Dock dock;
    private EditText labInput;
    private LinearLayout result;

    @Override protected void onCreate(Bundle state) {
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        ink = dark ? 0xFFF1F5EE : 0xFF172F28;
        muted = dark ? 0xFFB1C0B8 : 0xFF546A60;
        paper = dark ? 0xFF1C2B24 : 0xFFFFFFFF;
        canvas = dark ? 0xFF111C17 : 0xFFF4F6F0;
        accent = dark ? 0xFFA7E5BD : 0xFF19694D;
        tint = dark ? 0xFF2A4235 : 0xFFE2EEE0;
        border = dark ? 0xFF35473C : 0xFFDCE5D9;
        if (state != null) {
            tab=state.getInt("tab"); host=state.getInt("host"); tested=state.getBoolean("tested");
            input=state.getString("input",SAMPLE);
            if (state.getIntArray("scroll")!=null) scrollY=state.getIntArray("scroll");
        }
        getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        root=new FrameLayout(this);
        root.setBackgroundColor(canvas);
        scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false); scroll.setFillViewport(true);
        wrap=new FrameLayout(this);
        scroll.addView(wrap);
        root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        dock=new DashboardArt.Dock(this,scroll,dark,dp(33)); dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(6),dp(5),dp(6),dp(5));
        root.addView(dock,new FrameLayout.LayoutParams(dp(278),dp(62),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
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
                int navWidth=Math.min(dp(278),Math.max(dp(120),available-dp(24)));
                if (dock.getLayoutParams().width!=navWidth) {
                    FrameLayout.LayoutParams nav=(FrameLayout.LayoutParams)dock.getLayoutParams();
                    nav.width=navWidth; dock.setLayoutParams(nav);
                }
            }
        });
        ((FrameLayout.LayoutParams)dock.getLayoutParams()).bottomMargin=dp(12);
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->dock.invalidate());
        setContentView(root);
        reload();
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        boolean active=connected, shared=synced;
        String previous=RuleBook.encode(rules);
        reload();
        if (active!=connected || shared!=synced || !previous.equals(RuleBook.encode(rules))) rebuild();
    }
    private void reload() {
        rules=RuleBook.local(this);
        SharedPreferences bridge=RuleBook.bridge(this);
        connected=bridge!=null;
        synced=RuleBook.publish(bridge,rules);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        remember();
        out.putInt("tab",tab); out.putInt("host",host); out.putBoolean("tested",tested);
        out.putString("input",input); out.putIntArray("scroll",scrollY);
    }
    private void remember() {
        scrollY[tab]=scroll.getScrollY();
        if (labInput!=null) input=labInput.getText().toString();
    }
    private void rebuild() { remember(); render(); }
    private void go(int next) {
        if (next==tab) { scroll.smoothScrollTo(0,0); return; }
        if (labInput!=null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(labInput.getWindowToken(),0);
        remember(); tab=next; render();
    }
    @Override public void onBackPressed() { if (tab!=0) go(0); else super.onBackPressed(); }
    private void render() {
        wrap.removeAllViews(); dock.removeAllViews(); labInput=null;
        page=col(); page.setFocusableInTouchMode(true); page.setPadding(dp(21),dp(19),dp(21),dp(105));
        int width=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();
        wrap.addView(page,new FrameLayout.LayoutParams(Math.min(width>0 ? width:getResources().getDisplayMetrics().widthPixels,dp(600)),
                -2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        LinearLayout brand=row();
        ImageView mark=new ImageView(this); mark.setImageResource(getApplicationInfo().icon);
        brand.addView(mark,dp(29),dp(29));
        TextView word=text("LinkChoice",17,ink,true); word.setPadding(dp(8),0,0,0); weight(brand,word);
        try {
            String v=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
            brand.addView(text("v"+v,12,muted,false));
        } catch (PackageManager.NameNotFoundException ignored) { }
        add(page,brand,0);
        add(page,text(new String[]{"链接概览","跳转规则","链接试验台"}[tab],31,ink,true),22);
        if (tab==0) home(); else if (tab==1) rulesPage(); else lab();
        for (int i=0;i<3;i++) {
            final int index=i;
            LinearLayout item=col(); item.setGravity(Gravity.CENTER); item.setSelected(i==tab);
            item.setContentDescription(TABS[i]); item.setFocusable(true);
            item.setBackground(ripple(i==tab?tint:0,25)); item.setOnClickListener(v->go(index));
            item.addView(new DashboardArt.Glyph(this,ICONS[i],i==tab?accent:muted),dp(20),dp(20));
            TextView label=text(TABS[i],11,i==tab?accent:muted,i==tab);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); item.addView(label);
            dock.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
        page.requestFocus();
        final int rendered=tab, offset=scrollY[tab];
        scroll.post(()->{if (tab==rendered) {scroll.scrollTo(0,offset); dock.invalidate();}});
    }

    private void home() {
        FrameLayout hero=new FrameLayout(this);
        GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF102F29,0xFF185340,0xFF257050});
        grad.setCornerRadius(dp(25)); hero.setBackground(grad); hero.setClipToOutline(true);
        add(page,hero,15);
        FrameLayout.LayoutParams art=new FrameLayout.LayoutParams(dp(100),dp(116),Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        art.rightMargin=dp(10); hero.addView(new DashboardArt.Routes(this),art);
        LinearLayout content=col(); content.setPadding(dp(19),dp(18),dp(98),dp(19));
        hero.addView(content,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout top=row();
        View dot=new View(this); dot.setBackground(shape(connected?0xFFB6F898:0xFFF4C782,8));
        top.addView(dot,dp(7),dp(7));
        TextView status=text("模块状态",13,0xFFDAE7DB,true); status.setPadding(dp(7),0,0,0); top.addView(status);
        add(content,top,0);
        add(content,text(connected?"模块已激活":"待确认激活",26,0xFFF4F9ED,true),9);
        add(content,text(connected?(synced?"LSPosed 已连接 · 规则已同步":"LSPosed 已连接 · 规则待同步"):
                "尚未连接 LSPosed 配置接口",13,0xFFDAEBDE,false),3);
        hero.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("模块状态")
                .setMessage(connected?"已检测到 LSPosed 的模块配置接口。具体勾选了哪些应用，可在 LSPosed 作用域内查看。":
                        "可在 LSPosed 启用「链接打开方式」，再重新打开本页检查。未连接时也可以编辑规则和试用菜单。")
                .setPositiveButton("重新检查",(d,w)->{reload(); rebuild();}).setNegativeButton("关闭",null).show());
        int enabled=0; for (RuleBook.Rule rule:rules) if (rule.enabled) enabled++;
        section("跳转规则","管理",()->go(1));
        LinearLayout summary=card(); add(page,summary,0);
        titleRow(summary,Icon.RULES,"已启用 "+enabled+" 条规则",rules.isEmpty()?"添加域名和目标应用":rules.get(0).pattern()
                +(rules.size()>1?" 等 "+rules.size()+" 条":""),()->go(1));
        section("试用链接","自定义网址",()->go(2));
        LinearLayout demo=card(); add(page,demo,0);
        titleRow(demo,Icon.LINK,"github.com","点按查看这个网址的实际菜单",()->preview(demo,Uri.parse("https://"+SAMPLE)));
    }

    private void rulesPage() {
        section("应用跳转","＋ 新建",()->editor(-1,null,null));
        LinearLayout list=card(); add(page,list,0);
        if (rules.isEmpty()) titleRow(list,Icon.PLUS,"添加第一条规则","例如 github.com → GitHub",()->editor(-1,null,null));
        for (int i=0;i<rules.size();i++) {
            final int idx=i; RuleBook.Rule r=rules.get(i);
            if (i>0) divider(list);
            LinearLayout line=row();
            LinearLayout info=col();
            info.addView(text(r.pattern(),17,ink,true)); info.addView(text(appLabel(r.pkg),13,muted,false));
            weight(line,info);
            Switch toggle=new Switch(this); toggle.setChecked(r.enabled); toggle.setMinHeight(dp(48));
            toggle.setContentDescription((r.enabled?"停用 ":"启用 ")+r.pattern());
            toggle.setOnCheckedChangeListener((button,on)->{
                List<RuleBook.Rule> next=new ArrayList<>(rules); next.set(idx,r.toggled()); persist(next);
            });
            line.addView(toggle); line.setMinimumHeight(dp(64));
            line.setOnClickListener(v->editor(idx,null,null)); list.addView(line);
        }
        section("应用内保留","",null);
        LinearLayout safe=card(); add(page,safe,0);
        staticRow(safe,"微信","公众号文章、扫码、授权与支付");
        divider(safe); staticRow(safe,"QQ","群公告入口");
        divider(safe); staticRow(safe,"酷安","coolapk.com 及其子域名");
        divider(safe); staticRow(safe,"Telegram","t.me 及其子域名");
    }
    private String appLabel(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return pkg; }
    }
    private void persist(List<RuleBook.Rule> next) {
        if (RuleBook.save(this,next)) { reload(); rebuild(); }
        else { toast("规则保存失败，请重试"); rebuild(); }
    }

    private void editor(int idx,String draftPattern,String draftPkg) {
        RuleBook.Rule old=idx<0?null:rules.get(idx);
        LinearLayout fields=col(); fields.setPadding(dp(22),dp(14),dp(22),0);
        fields.addView(text("匹配域名或路径",13,muted,true));
        EditText pattern=field("github.com 或 github.com/org",draftPattern!=null?draftPattern:old==null?"":old.pattern());
        add(fields,pattern,4); add(fields,text("目标应用包名",13,muted,true),12);
        EditText pkg=field("com.github.android",draftPkg!=null?draftPkg:old==null?"":old.pkg);
        add(fields,pkg,4);
        TextView pick=action("从已安装应用选择");
        pick.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        pick.setCompoundDrawablePadding(dp(10));
        updateTarget(pick, pkg.getText().toString());
        AppPicker.watch(pkg, name -> updateTarget(pick, name));
        add(fields,pick,3);
        TextView note=text("域名也匹配子域名。多条规则命中时，优先选择更具体的域名和路径。",13,muted,false);
        add(fields,note,6);
        ScrollView holder=new ScrollView(this); holder.addView(fields);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(old==null?"新建跳转规则":"编辑跳转规则")
                .setView(holder).setNegativeButton("取消",null).setPositiveButton("保存",null);
        if (old!=null) builder.setNeutralButton("删除",(d,w)->new AlertDialog.Builder(this)
                .setTitle("删除 "+old.pattern()+"？").setNegativeButton("取消",null)
                .setPositiveButton("删除",(d2,w2)->{List<RuleBook.Rule> next=new ArrayList<>(rules);next.remove(idx);persist(next);}).show());
        AlertDialog dlg=builder.create();
        pick.setOnClickListener(v->AppPicker.show(this,pkg.getText().toString(),pkg::setText));
        dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            RuleBook.Rule candidate;
            try { candidate=new RuleBook.Rule(pattern.getText().toString(),pkg.getText().toString(),old==null||old.enabled); }
            catch (IllegalArgumentException invalid) { note.setText(invalid.getMessage()); note.setTextColor(dark?0xFFFFB8A5:0xFF9A3929); return; }
            for (int i=0;i<rules.size();i++) if (i!=idx && candidate.pattern().equals(rules.get(i).pattern())) {
                pattern.setError("这条匹配规则已存在"); return;
            }
            List<RuleBook.Rule> next=new ArrayList<>(rules);
            if (idx<0) next.add(candidate); else next.set(idx,candidate);
            dlg.dismiss(); persist(next);
        }));
        dlg.show();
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
                pick.setText(app.loadLabel(pm) + " · 更换应用");
                return;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        pick.setCompoundDrawablesRelative(null, null, null, null);
        pick.setText("从已安装应用选择");
    }

    private void lab() {
        LinearLayout panel=card(); add(page,panel,16);
        add(panel,text("测试网址",14,ink,true),4);
        labInput=field("输入或粘贴网址",input); add(panel,labInput,7);
        labInput.setOnEditorActionListener((v,id,e)->{test();return true;});
        LinearLayout source=row(); add(panel,source,7);
        weight(source,text("模拟来源",14,muted,false));
        TextView select=action(HOSTS[host]+"  ▾"); source.addView(select);
        select.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("模拟来源").setSingleChoiceItems(HOSTS,host,(d,i)->{
            host=i; select.setText(HOSTS[i]+"  ▾"); d.dismiss(); if (tested) test();
        }).show());
        TextView run=text("检查匹配",16,dark?0xFF183222:0xFFFFFFFF,true);
        run.setGravity(Gravity.CENTER); run.setMinHeight(dp(46)); run.setBackground(ripple(accent,15));
        run.setOnClickListener(v->test()); add(panel,run,9);
        result=col(); add(page,result,18);
        if (tested) showResult();
        labInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) {
                input=s.toString(); tested=false; result.removeAllViews();
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
    }
    private void test() {
        input=labInput.getText().toString(); tested=true;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(labInput.getWindowToken(),0);
        showResult();
    }
    private void showResult() {
        result.removeAllViews();
        Uri url=WebRoute.webUri(WebRoute.QQ,input.trim());
        if (url==null) { labInput.setError("请输入有效的 HTTP 或 HTTPS 网页地址"); return; }
        boolean kept=WebRoute.keepInApp(PACKAGES[host],url);
        RuleBook.Rule rule=RuleBook.match(rules,url);
        LinearLayout card=card(); add(result,card,0);
        String title=kept?"由"+HOSTS[host]+"内置处理":rule==null?"使用标准菜单":"命中 "+rule.pattern();
        String detail=kept?"此类链接在该来源内直接打开。":rule==null?"没有匹配的已启用规则，可选择内置、浏览器或复制。":
                RuleBook.target(this,url,rule)==null?"目标 "+rule.pkg+" 当前无法接收此链接，将显示标准菜单。":
                        appLabel(rule.pkg)+" 会出现在菜单第一行。";
        staticRow(card,title,detail);
        if (!kept) { divider(card); titleRow(card,Icon.LINK,"预览菜单",url.getHost(),()->preview(card,url)); }
    }
    private void preview(View source,Uri url) {
        int[] pos=new int[2]; source.getLocationOnScreen(pos);
        LinkMenu.onTouchDown(this,android.os.SystemClock.uptimeMillis());
        LinkMenu.show(this,source,new Point(pos[0]+source.getWidth()/2,pos[1]+source.getHeight()),url,choice->{
            if (choice==LinkMenu.Choice.INTERNAL) new AlertDialog.Builder(this).setTitle("内置打开预览")
                    .setMessage(url+"\n\n在聊天中，此项会继续使用原应用打开。").setPositiveButton("完成",null).show();
            if (choice==LinkMenu.Choice.EXTERNAL) {
                try { BrowserActivity.openDefault(this,url); } catch (RuntimeException e) { toast("无法启动默认浏览器"); }
            }
        });
    }

    private void section(String label,String link,Runnable click) {
        LinearLayout header=row(); header.setMinimumHeight(dp(46)); add(page,header,13);
        weight(header,text(label,19,ink,true));
        if (click!=null) { TextView a=action(link); a.setOnClickListener(v->click.run()); header.addView(a); }
    }
    private TextView action(String label) {
        TextView a=text(label,14,accent,true); a.setGravity(Gravity.CENTER); a.setMinHeight(dp(48));
        a.setPadding(dp(6),0,dp(6),0); a.setBackground(ripple(0,12)); return a;
    }
    private void titleRow(LinearLayout parent,Icon glyph,String title,String sub,Runnable click) {
        LinearLayout line=row(); line.setMinimumHeight(dp(66)); line.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout tile=new FrameLayout(this); tile.setBackground(shape(tint,13));
        tile.addView(new DashboardArt.Glyph(this,glyph,accent),new FrameLayout.LayoutParams(dp(21),dp(21),Gravity.CENTER));
        line.addView(tile,dp(39),dp(39));
        LinearLayout labels=col(); labels.setPadding(dp(12),dp(8),dp(5),dp(8));
        labels.addView(text(title,16,ink,true)); add(labels,text(sub,13,muted,false),2); weight(line,labels);
        line.addView(new DashboardArt.Glyph(this,Icon.ARROW,muted),dp(17),dp(17));
        line.setBackground(ripple(0,12)); line.setOnClickListener(v->click.run()); parent.addView(line);
    }
    private void staticRow(LinearLayout parent,String title,String sub) {
        LinearLayout group=col(); group.setPadding(0,dp(12),0,dp(12));
        group.addView(text(title,16,ink,true)); add(group,text(sub,14,muted,false),4); parent.addView(group);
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
        LinearLayout c=col(); GradientDrawable g=shape(paper,21); g.setStroke(1,border); c.setBackground(g);
        c.setPadding(dp(15),dp(6),dp(15),dp(6)); return c;
    }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    private RippleDrawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(dark?0x28FFFFFF:0x1819694D),shape(color,radius),shape(-1,radius));
    }
    private void weight(LinearLayout l,View v) { l.addView(v,new LinearLayout.LayoutParams(0,-2,1)); }
    private void add(LinearLayout l,View v,int margin) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(margin); l.addView(v,lp);
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}
