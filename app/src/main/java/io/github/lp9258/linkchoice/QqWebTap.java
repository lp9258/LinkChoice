package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.webkit.WebView;
import java.lang.reflect.Method;

/** QQ announcements can navigate inside the existing WebView, without an Intent. */
final class QqWebTap {
    private long down=-1;
    private float x,y;

    static boolean browser(Activity a){
        String name=a.getComponentName().getClassName();
        return name.equals(WebRoute.QQ+".activity.QQBrowserActivity")
                || name.equals(WebRoute.QQ+".activity.QQBrowserActivityInMain");
    }

    boolean handle(Activity a, MotionEvent e, LinkHook owner){
        if(!browser(a))return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            x=e.getRawX(); y=e.getRawY(); down=e.getDownTime();
            return false;
        }
        if(down!=e.getDownTime())return false;
        int slop=ViewConfiguration.get(a).getScaledTouchSlop();
        if(action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1
                || Math.abs(e.getRawX()-x)>slop || Math.abs(e.getRawY()-y)>slop
                || e.getEventTime()-down>=ViewConfiguration.getLongPressTimeout()){
            down=-1;
            return false;
        }
        if(action!=MotionEvent.ACTION_UP)return false;
        down=-1;
        View v=ExactTextTap.hit(a.getWindow().getDecorView(),(int)x,(int)y);
        // Query the touched link only. Do not inspect the document or intercept redirects.
        for(;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null){
            try{
                Method test=v.getClass().getMethod("getHitTestResult");
                Object hit=test.invoke(v);
                if(hit==null)continue;
                int type=(Integer)hit.getClass().getMethod("getType").invoke(hit);
                if(type!=WebView.HitTestResult.SRC_ANCHOR_TYPE)continue;
                Uri url=WebRoute.webUri(WebRoute.QQ,(String)hit.getClass().getMethod("getExtra").invoke(hit));
                if(url==null || WebRoute.keepInApp(WebRoute.QQ,url))return false;
                Method load=v.getClass().getMethod("loadUrl",String.class);
                View web=v;
                return owner.chooseSpan(web,url,()->{
                    try{load.invoke(web,url.toString());}
                    catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                });
            }catch(ReflectiveOperationException | RuntimeException | LinkageError unsupported){
                // QQ can wrap the platform WebView in an X5 container.
            }
        }
        return false;
    }
}
