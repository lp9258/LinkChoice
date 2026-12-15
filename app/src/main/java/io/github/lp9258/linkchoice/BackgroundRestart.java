package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import java.io.PrintWriter;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Only for an explicit, single-app restart. Never fall back to a foreground launch. */
final class BackgroundRestart {
    private static final String RECEIVER="androidx.profileinstaller.ProfileInstallReceiver";
    private static final String ACTION="androidx.profileinstaller.action.SKIP_FILE";
    private final String pkg, process;
    private final Intent behind;
    private final String initializer;
    private final int uid;

    private BackgroundRestart(String pkg,int uid,String process,Intent behind,String initializer){
        this.pkg=pkg;
        this.uid=uid;
        this.process=process;
        this.behind=behind;
        this.initializer=initializer;
    }

    static BackgroundRestart plan(PackageManager pm,String pkg){
        if(!ScopeRefresh.valid(pkg))return null;
        try{
            Intent launch=pm.getLaunchIntentForPackage(pkg);
            if(launch==null || launch.getComponent()==null || !pkg.equals(launch.getComponent().getPackageName()))return null;
            // Resolve without MATCH_DISABLED_COMPONENTS. The user's active launcher alias
            // can be enabled at runtime while ActivityInfo.enabled remains false in the APK.
            ResolveInfo entry=pm.resolveActivity(launch,0);
            ActivityInfo info=entry==null?null:entry.activityInfo;
            if(info==null || !info.exported || !pkg.equals(info.packageName)
                    || !launch.getComponent().getClassName().equals(info.name))return null;
            String process=info.processName;
            if(process==null || !process.matches("[A-Za-z0-9_][A-Za-z0-9_.:]*"))return null;
            // A standard exported AndroidX receiver initializes the main process without
            // opening a window. No operation extras: no profile or skip file is changed.
            Intent probe=new Intent(ACTION).setPackage(pkg);
            for(ResolveInfo found:pm.queryBroadcastReceivers(probe,PackageManager.MATCH_DIRECT_BOOT_AWARE
                    |PackageManager.MATCH_DIRECT_BOOT_UNAWARE)){
                ActivityInfo r=found.activityInfo;
                if(r!=null && r.exported && RECEIVER.equals(r.name)
                        && pkg.equals(r.packageName) && process.equals(r.processName)
                        && "android.permission.DUMP".equals(r.permission))
                    return new BackgroundRestart(pkg,info.applicationInfo.uid,process,null,null);
            }
            // Only SDK startup components in the launcher's own process. Never use an
            // arbitrary provider, a file URI or an application data path to wake an app.
            String init=findInitializer(pm,pkg,process,info.applicationInfo.uid);
            if(init!=null)return new BackgroundRestart(pkg,info.applicationInfo.uid,process,null,init);
            if(!canLaunchBehind(info))return null;
            Intent intent=Intent.makeMainActivity(launch.getComponent()).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NEW_DOCUMENT|Intent.FLAG_ACTIVITY_NO_ANIMATION);
            return new BackgroundRestart(pkg,info.applicationInfo.uid,process,intent,null);
        }catch(RuntimeException unavailable){return null;}
    }

    private static final String[][] STARTUP={
        {".AGCInitializeProvider","com.huawei.agconnect.core.provider.AGConnectInitializeProvider"},
        {".MLInitializerProvider","com.huawei.hms.mlsdk.common.provider.MLInitializerProvider"},
        {".firebaseinitprovider","com.google.firebase.provider.FirebaseInitProvider"}
    };

    static String findInitializer(PackageManager pm,String pkg,String process,int uid){
        for(String[] sdk:STARTUP){
            String authority=pkg+sdk[0];
            try{
                ProviderInfo init=pm.resolveContentProvider(authority,0);
                if(init!=null && init.applicationInfo!=null && init.applicationInfo.uid==uid
                        && pkg.equals(init.packageName) && process.equals(init.processName)
                        && authority.equals(init.authority) && sdk[1].equals(init.name))return authority;
            }catch(RuntimeException unavailable){ /* try another supported initializer */ }
        }
        return null;
    }

    static boolean canLaunchBehind(ActivityInfo info){
        return (info.launchMode==ActivityInfo.LAUNCH_MULTIPLE || info.launchMode==ActivityInfo.LAUNCH_SINGLE_TOP)
                && (info.documentLaunchMode==ActivityInfo.DOCUMENT_LAUNCH_NONE
                || info.documentLaunchMode==ActivityInfo.DOCUMENT_LAUNCH_ALWAYS);
    }

    boolean supportedWindow(Activity page){
        return !page.isFinishing() && !page.isDestroyed() && (behind==null || !page.isInMultiWindowMode());
    }

    boolean launchBehind(Activity page){
        if(behind==null || !supportedWindow(page) || !page.hasWindowFocus())return false;
        try{
            page.startActivity(behind,ActivityOptions.makeTaskLaunchBehind().toBundle());
            return true;
        }catch(RuntimeException blocked){return false;}
    }

    // Match the current user's exact main process, not a worker or a cloned app.
    int currentPid(PrintWriter out,BlockingQueue<String> replies) throws InterruptedException {
        out.println("echo lc:pid:$(/system/bin/ps -A -o UID,PID,NAME | /system/bin/sed -n 's/^[[:space:]]*"
                +uid+"[[:space:]][[:space:]]*\\([0-9][0-9]*\\)[[:space:]][[:space:]]*"
                +process.replace(".","[.]")+"[[:space:]]*$/\\1/p' | /system/bin/head -n 1)");
        String line=replies.poll(3,TimeUnit.SECONDS);
        if(line==null || !line.startsWith("lc:pid:"))return -1;
        if(line.equals("lc:pid:"))return 0;
        try{return Integer.parseInt(line.substring(7));}
        catch(NumberFormatException invalid){return -1;}
    }

    boolean run(Activity page,int user,PrintWriter out,BlockingQueue<String> replies,int previous) throws InterruptedException {
        if(user<0)return false;
        if(initializer!=null){
            // Ask Android for the type of the SDK initializer itself. Only its process
            // startup matters. There is no item path, data query, file access or write.
            out.println("/system/bin/timeout 8 /system/bin/content gettype --user "+user+
                    " --uri content://"+initializer+" >/dev/null 2>&1; echo lc:sent");
            if(!"lc:sent".equals(replies.poll(10,TimeUnit.SECONDS)))return false;
        }else if(behind==null){
            out.println("/system/bin/am broadcast --user "+user+" --include-stopped-packages --receiver-foreground -a "
                    +ACTION+" -n "+pkg+"/"+RECEIVER+" >/dev/null 2>&1; echo lc:sent");
            if(!"lc:sent".equals(replies.poll(12,TimeUnit.SECONDS)))return false;
        }else{
            // Android can still be returning focus from the confirmation dialog.
            for(int i=0;i<15 && !page.hasWindowFocus();i++)Thread.sleep(50);
            FutureTask<Boolean> start=new FutureTask<>(()->launchBehind(page));
            page.runOnUiThread(start);
            try{if(!start.get(2,TimeUnit.SECONDS))return false;}
            catch(java.util.concurrent.ExecutionException|java.util.concurrent.TimeoutException e){start.cancel(false);return false;}
        }
        int candidate=0;
        for(int i=0;i<12;i++){
            Thread.sleep(300);
            int pid=currentPid(out,replies);
            if(pid<0)return false;
            if(pid>0 && pid!=previous && pid==candidate)return true;
            candidate=pid;
        }
        return false;
    }
}
