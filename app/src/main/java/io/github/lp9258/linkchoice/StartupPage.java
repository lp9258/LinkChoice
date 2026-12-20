package io.github.lp9258.linkchoice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** ROMs move or privatize these activities between releases. Only expose
 * exported settings screens in installed system packages we can actually open. */
final class StartupPage {
    final Intent intent;
    final boolean battery;
    private StartupPage(Intent intent,boolean battery){this.intent=intent;this.battery=battery;}

    private static void page(List<StartupPage> pages,String pkg,String cls,boolean battery){
        String name=cls.startsWith(".")?pkg+cls:cls;
        pages.add(new StartupPage(new Intent().setClassName(pkg,name),battery));
    }

    static List<StartupPage> candidates(String brand,String manufacturer){
        List<StartupPage> routes=new ArrayList<>();
        String device=(" "+brand+" "+manufacturer+" ").toLowerCase(Locale.ROOT);
        if(device.matches(".* (xiaomi|redmi|poco) .*")){
            String pkg="com.miui.securitycenter";
            routes.add(new StartupPage(new Intent("miui.intent.action.OP_AUTO_START").setPackage(pkg),false));
            page(routes,pkg,"com.miui.permcenter.autostart.AutoStartManagementActivity",false);
        }else if(device.matches(".* (honor|huawei) .*")){
            if(device.contains(" honor "))page(routes,"com.hihonor.systemmanager",".startupmgr.ui.StartupNormalAppListActivity",false);
            page(routes,"com.huawei.systemmanager",".startupmgr.ui.StartupNormalAppListActivity",false);
            page(routes,"com.huawei.systemmanager",".optimize.process.ProtectActivity",true);
        }else if(device.matches(".* (vivo|iqoo) .*")){
            page(routes,"com.vivo.permissionmanager",".activity.BgStartUpManagerActivity",false);
            page(routes,"com.iqoo.secure",".ui.phoneoptimize.BgStartUpManager",false);
            page(routes,"com.iqoo.secure",".ui.phoneoptimize.AddWhiteListActivity",true);
        }else if(device.matches(".* (oppo|oneplus|realme) .*")){
            page(routes,"com.oplus.safecenter",".startupapp.view.StartupAppListActivity",false);
            page(routes,"com.oplus.safecenter","com.oplus.safe.permission.startup.StartupAppListActivity",false);
            page(routes,"com.coloros.safecenter",".startupapp.StartupAppListActivity",false);
            page(routes,"com.coloros.safecenter",".permission.startup.StartupAppListActivity",false);
            page(routes,"com.oppo.safe",".permission.startup.StartupAppListActivity",false);
            if(device.contains(" oneplus "))page(routes,"com.oneplus.security",".chainlaunch.view.ChainLaunchAppListActivity",false);
        }else if(device.contains(" samsung ")){
            for(String pkg:new String[]{"com.samsung.android.lool","com.samsung.android.sm"}){
                page(routes,pkg,"com.samsung.android.sm.battery.ui.usage.CheckableAppListActivity",true);
                page(routes,pkg,"com.samsung.android.sm.battery.ui.BatteryActivity",true);
                page(routes,pkg,"com.samsung.android.sm.ui.battery.BatteryActivity",true);
            }
        }else if(device.matches(".* (asus|rog) .*")){
            page(routes,"com.asus.mobilemanager",".autostart.AutoStartActivity",false);
            page(routes,"com.asus.mobilemanager",".powersaver.PowerSaverSettings",true);
        }else if(device.contains(" meizu ")){
            page(routes,"com.meizu.safe",".permission.SmartBGActivity",true);
        }
        return routes;
    }

    static StartupPage find(Context ctx){
        PackageManager pm=ctx.getPackageManager();
        for(StartupPage route:candidates(Build.BRAND,Build.MANUFACTURER)){
            try{
                ResolveInfo result=pm.resolveActivity(route.intent,0);
                ActivityInfo info=result==null?null:result.activityInfo;
                if(info==null || !info.enabled || !info.exported || !info.applicationInfo.enabled)continue;
                if((info.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0)continue;
                if(info.permission!=null && ctx.checkSelfPermission(info.permission)!=PackageManager.PERMISSION_GRANTED)continue;
                ComponentName resolved=new ComponentName(info.packageName,info.name);
                String requested=route.intent.getComponent()==null?route.intent.getPackage():route.intent.getComponent().getPackageName();
                if(!resolved.getPackageName().equals(requested))continue;
                route.intent.setComponent(resolved);
                return route;
            }catch(RuntimeException ignored){ /* next ROM variant */ }
        }
        return null;
    }
}
