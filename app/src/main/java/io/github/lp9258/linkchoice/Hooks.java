package io.github.lp9258.linkchoice;

import android.util.Log;
import java.lang.reflect.*;
import io.github.libxposed.api.XposedInterface;

/** Synchronous chain callbacks and explicit original invocations for delayed menu choices. */
final class Hooks {
    static XposedInterface api;
    static final class MissingType extends LinkageError { private static final long serialVersionUID=1L; }
    static class Callback {
        static final int PRIORITY_HIGHEST=XposedInterface.PRIORITY_HIGHEST;
        final int priority;
        Callback(){ this(XposedInterface.PRIORITY_DEFAULT); }
        Callback(int priority){this.priority=priority;}
        protected void before(Call call) throws Throwable { }
        protected void after(Call call) throws Throwable { }
    }
    static final class Call {
        final Object thisObject;
        final Method method;
        final Object[] args;
        boolean handled,completed;
        Object result;
        Call(XposedInterface.Chain chain) {
            thisObject=chain.getThisObject(); method=(Method) chain.getExecutable();
            args=chain.getArgs().toArray();
        }
        void setResult(Object value){handled=true; result=value;}
    }
    static void log(String msg){api.log(Log.INFO,"LinkChoice",msg);}
    static void hookMethod(Method method,Callback callback) {
        api.hook(method).setPriority(callback.priority).intercept(chain->{
            Call call=new Call(chain);
            try { callback.before(call); } catch(Throwable error) {
                log("Skipped "+method.getName()+": "+error.getClass().getSimpleName());
                return chain.proceed();
            }
            try {
                if (!call.handled) {call.result=chain.proceed(call.args);call.completed=true;}
            } finally {
                try { callback.after(call); } catch(Throwable ignored) { }
            }
            return call.result;
        });
    }
    static void hookAllMethods(Class<?> type,String name,Callback callback) {
        for (Method method:type.getDeclaredMethods()) if (method.getName().equals(name))
            try { hookMethod(method,callback); } catch (RuntimeException | LinkageError ignored) { }
    }
    static void findAndHookMethod(String name,ClassLoader loader,String method,Object... args) {
        try { findAndHookMethod(Class.forName(name,false,loader),method,args); }
        catch (ClassNotFoundException missing) {throw new MissingType();}
    }
    static void findAndHookMethod(Class<?> cls,String name,Object... args) {
        Class<?>[] types=new Class<?>[args.length-1];
        System.arraycopy(args,0,types,0,types.length);
        try {hookMethod(cls.getDeclaredMethod(name,types),(Callback)args[types.length]);}
        catch (NoSuchMethodException missing) {throw new NoSuchMethodError(name);}
    }
    static Object invokeOriginalMethod(Member member,Object object,Object[] args) throws Throwable {
        try {
            return api.getInvoker((Method)member).setType(new XposedInterface.Invoker.Type.Origin()).invoke(object,args);
        } catch(InvocationTargetException wrapped) { throw wrapped.getCause(); }
    }
    static void callMethod(Object obj,String name,Class<?>[] params,Object... args) {
        try { api.getInvoker(android.app.Activity.class.getDeclaredMethod(name,params)).invoke(obj,args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
