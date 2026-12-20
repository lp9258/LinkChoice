package io.github.lp9258.linkchoice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** The desktop uses its own locale. Use an explicit label for each color/language pair. */
final class LauncherIcon {
    private final Context context;
    private final PackageManager pm;

    LauncherIcon(Context context) {
        this.context=context;
        pm=context.getPackageManager();
    }

    private ComponentName alias(int color, boolean english) {
        return new ComponentName(context,context.getPackageName()+".Launcher"
                +(english?"En":"")+(english && color==0?"":Integer.toString(color)));
    }

    private List<ComponentName> visible() {
        Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.getPackageName());
        List<ComponentName> entries=new ArrayList<>();
        for(ResolveInfo result:pm.queryIntentActivities(launcher,0)){
            String name=result.activityInfo.name;
            if(name.startsWith(context.getPackageName()+".Launcher"))
                entries.add(new ComponentName(context,name));
        }
        return entries;
    }

    boolean hidden() { return visible().isEmpty(); }

    void refresh(int color,boolean english) {
        List<ComponentName> current=visible();
        // The original default alias inherits the default application icon. Do not
        // replace a fresh install's shortcut or re-enable a hidden alias.
        if(color==Palette.DEFAULT_COLOR && !english && current.size()==1 &&
                current.get(0).getClassName().equals(context.getPackageName()+".Launcher"))return;
        if(!current.isEmpty())replace(current,alias(color,english));
    }

    void setHidden(boolean hide,int color,boolean english) {
        replace(visible(),hide?null:alias(color,english));
    }

    private void replace(List<ComponentName> current,ComponentName target) {
        if(target!=null && current.remove(target))target=null;
        if(target==null && current.isEmpty())return;
        if(Build.VERSION.SDK_INT>=33){
            List<PackageManager.ComponentEnabledSetting> changes=new ArrayList<>();
            if(target!=null)changes.add(new PackageManager.ComponentEnabledSetting(target,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP));
            for(ComponentName old:current)changes.add(new PackageManager.ComponentEnabledSetting(old,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP));
            pm.setComponentEnabledSettings(changes);
        }else{
            // Ensure there is always a launcher while switching on older Android versions.
            if(target!=null)pm.setComponentEnabledSetting(target,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
            for(ComponentName old:current)pm.setComponentEnabledSetting(old,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
        }
    }
}
