package io.github.lp9258.linkchoice;

import io.github.libxposed.api.XposedModule;

public final class ModernModule extends XposedModule {
    private String process;
    @Override public void onModuleLoaded(ModuleLoadedParam param) { process=param.getProcessName(); }
    @Override public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage()) return;
        Hooks.api=this;
        new LinkHook().install(param.getPackageName(),process==null?param.getPackageName():process);
    }
}
