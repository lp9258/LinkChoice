package io.github.lp9258.linkchoice;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** User-initiated only. Polling the dashboard never requests root. */
final class ScopeRefresh {
    private final MainActivity page;
    private final Runnable resample;
    private boolean busy;
    ScopeRefresh(MainActivity page,Runnable resample) { this.page=page; this.resample=resample; }

    void preview() {
        if (busy) return;
        if(ModuleApp.service==null){message(RuleBook.t("刷新未完成","Refresh unavailable"),
                RuleBook.t("请先连接 LSPosed","Connect to LSPosed first"));return;}
        try { confirm(new ArrayList<>(ModuleApp.service.getScope())); }
        catch(RuntimeException unavailable){message("LSPosed",RuleBook.t("无法读取当前作用域","Could not read scope"));}
    }

    void restart(String pkg,String name){
        if(busy)return;
        List<String> targets=eligible(java.util.Collections.singletonList(pkg));
        if(targets.isEmpty()){
            message(RuleBook.t("无法重启","Cannot restart"),RuleBook.t("仅支持可启动的普通应用，桌面、输入法和系统组件除外。","Only launchable user apps can be restarted. Home, keyboards and system components are excluded."));
            return;
        }
        BackgroundRestart plan=BackgroundRestart.plan(page.getPackageManager(),pkg);
        if(plan==null || !plan.supportedWindow(page)){
            message(RuleBook.t("无法后台重启","Background restart unavailable"),unsupported());
            return;
        }
        page.styleDialog(new AlertDialog.Builder(page)
                .setTitle(RuleBook.t("后台重启 ","Restart in background · ")+name+"?")
                .setMessage(RuleBook.t("将使用 Root 停止应用并在后台重新启动。请先保存未完成的内容。","Root will stop the app and restart it in the background. Save unfinished work first."))
                .setNegativeButton(RuleBook.t("取消","Cancel"),null)
                .setPositiveButton(RuleBook.t("重启","Restart"),(d,w)->execute(targets,true)).show());
    }

    private String unsupported(){
        return RuleBook.t("此应用不支持后台启动，未停止应用。","This app does not support a background start. It was left running.");
    }

    private void execute(List<String> confirmed,boolean restart) {
        if (busy) return;
        busy=true;
        Toast.makeText(page,restart?RuleBook.t("正在后台重启…","Restarting in the background…"):RuleBook.t("正在停止已确认的应用…","Stopping selected apps…"),Toast.LENGTH_SHORT).show();
        new Thread(()->{
            List<String> apps=new ArrayList<>();
            String problem=null;
            try {
                // Never send a stop command until root grants access and the scope is rechecked.
                Process root=new ProcessBuilder("su","-c","/system/bin/sh").redirectErrorStream(true).start();
                java.util.concurrent.LinkedBlockingQueue<String> output=new java.util.concurrent.LinkedBlockingQueue<>();
                Thread reader=new Thread(()->{
                    try(BufferedReader in=new BufferedReader(new InputStreamReader(root.getInputStream()))){
                        String line;
                        while((line=in.readLine())!=null)if(line.startsWith("lc:"))output.offer(line);
                    }catch(IOException ignored){}finally{output.offer("lc:eof");}
                },"LinkChoice root response");
                reader.start();
                try(java.io.PrintWriter out=new java.io.PrintWriter(root.getOutputStream(),true)){
                    out.println("echo lc:uid:$(/system/bin/id -u)");
                    String grant=output.poll(90,TimeUnit.SECONDS);
                    if(grant==null)problem=RuleBook.t("等待 Root 授权超时。","Root authorization timed out.");
                    else if(!"lc:uid:0".equals(grant))problem=RuleBook.t("未获得 Root 权限，请在 Root 管理器中检查授权。","Root access was not granted. Check the root manager.");
                    else {
                        List<String> checked=eligible(confirmed);
                        if(!restart){
                            try{checked.retainAll(ModuleApp.service.getScope());}
                            catch(RuntimeException e){checked.clear();problem=RuleBook.t("无法核对作用域，未执行停止操作。","Could not verify scope. No apps stopped.");}
                        }
                        if(checked.isEmpty() && problem==null)problem=RuleBook.t("应用或作用域已改变，请重新确认。","App or scope changed. Review the selection again.");
                        for(String pkg:checked){
                            int user=android.os.Process.myUid()/100000;
                            BackgroundRestart plan=restart?BackgroundRestart.plan(page.getPackageManager(),pkg):null;
                            if(restart && (plan==null || !plan.supportedWindow(page))){problem=unsupported();break;}
                            int previous=plan==null?0:plan.currentPid(out,output);
                            if(previous<0){problem=RuleBook.t("无法核实应用进程，未停止应用。","Could not check the running process. The app was left unchanged.");break;}
                            String command=stopCommand(pkg,user);
                            out.println("if "+command+"; then echo lc:ok; else echo lc:error; fi");
                            String result=output.poll(12,TimeUnit.SECONDS);
                            if("lc:ok".equals(result)){
                                apps.add(pkg);
                                if(plan!=null && !plan.run(page,user,out,output,previous))
                                    problem=RuleBook.t("已停止应用，但未能确认后台启动。请手动打开。","App stopped. Background startup could not be confirmed. Please open it manually.");
                            }
                            else if(!"lc:error".equals(result)){problem=RuleBook.t("已授权，但系统停止命令未正常返回。","Root granted, but the stop command did not complete.");break;}
                        }
                        if(problem==null && apps.isEmpty())problem=RuleBook.t("已授权，但系统未能停止应用。","Root granted, but Android could not stop the app.");
                    }
                    out.println("exit");
                }finally{if(root.isAlive())root.destroy();}
            }catch(IOException e){
                problem=RuleBook.t("无法启动 su，请检查 Root 环境。","Could not start su. Check root availability.");
            }catch(InterruptedException | RuntimeException e){
                problem=RuleBook.t("操作中断，请检查当前应用状态。","Operation interrupted. Check the app state.");
            }
            final String error=problem;
            page.runOnUiThread(()->{
                busy=false;
                if (page.isFinishing() || page.isDestroyed()) return;
                if (error!=null) {
                    message(RuleBook.t("操作未完成","Action incomplete"),error+(restart || apps.isEmpty()?"":RuleBook.t(" 部分应用已停止。"," Some apps were stopped.")));
                } else if(restart) {
                    resample.run();
                    Toast.makeText(page,RuleBook.t("已在后台重启","Restarted in the background"),Toast.LENGTH_SHORT).show();
                } else {
                    resample.run();
                    int skipped=confirmed.size()-apps.size();
                    message(RuleBook.t("刷新结果","Refresh complete"),RuleBook.t("已停止 ","Stopped ")+apps.size()+RuleBook.t(" 个应用。"," apps. ")+(skipped>0?RuleBook.t("另有 ","Skipped ")+skipped+RuleBook.t(" 个未停止。"," apps. "):"")
                            +RuleBook.t("下次手动打开时将重新加载模块。","Reopen apps to load the module."));
                }
            });
        },"LinkChoice scope refresh").start();
    }

    static boolean valid(String pkg) {
        return pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+") && !BrowserActivity.PACKAGE.equals(pkg);
    }

    static String stopCommand(String pkg,int user) {
        if(user<0 || !valid(pkg))throw new IllegalArgumentException();
        return "/system/bin/am force-stop --user "+user+" "+pkg;
    }
    private List<String> eligible(List<String> apps) {
        PackageManager pm=page.getPackageManager();
        ResolveInfo home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        String keyboard=Settings.Secure.getString(page.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName ime=keyboard==null?null:ComponentName.unflattenFromString(keyboard);
        List<String> chosen=new ArrayList<>();

        for (String pkg:apps) {
            if (ime!=null && pkg.equals(ime.getPackageName())
                    || home!=null && home.activityInfo!=null && pkg.equals(home.activityInfo.packageName)) continue;
            if(!valid(pkg) || chosen.contains(pkg) || pm.getLaunchIntentForPackage(pkg)==null)continue;
            try {
                ApplicationInfo info=pm.getApplicationInfo(pkg,0);
                if (!info.enabled || (info.flags & ApplicationInfo.FLAG_SYSTEM)!=0) continue;
                chosen.add(pkg);
            } catch (PackageManager.NameNotFoundException unavailable) { }
        }
        return chosen;
    }
    private void confirm(List<String> apps){
        List<String> chosen=eligible(apps);
        if (chosen.isEmpty()) {
            message(RuleBook.t("没有可刷新的应用","No apps to refresh"),RuleBook.t("请确认已启用模块并勾选作用域。仅处理当前用户的普通应用，跳过系统应用、桌面和输入法。","Choose source apps in LSPosed. System apps, the launcher and keyboard are excluded."));
            return;
        }
        page.confirmRefresh(chosen,()->{
            try{
                chosen.retainAll(ModuleApp.service.getScope());
                if(chosen.isEmpty()){preview();return;}
                execute(chosen,false);
            }catch(RuntimeException e){message("LSPosed",RuleBook.t("无法核对作用域","Could not verify scope"));}
        });
    }

    private void message(String title,String body) {
        page.styleDialog(new AlertDialog.Builder(page).setTitle(title).setMessage(body)
                .setPositiveButton(RuleBook.t("知道了","OK"),null).show());
    }
}
