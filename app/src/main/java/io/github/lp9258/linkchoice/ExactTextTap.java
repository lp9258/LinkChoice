package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.graphics.Point;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.TextView;
import java.lang.ref.WeakReference;

/** Only inspects the visible label under a direct, short tap when a literal rule is enabled. */
final class ExactTextTap {
    private WeakReference<View> pressed=new WeakReference<>(null);
    private float downX,downY;
    private String original;
    private void reset(){
        pressed.clear();
        original=null;
    }

    boolean handle(Activity activity,MotionEvent event) {
        int action=event.getActionMasked();
        if (action==MotionEvent.ACTION_DOWN) {
            reset();
            boolean listening=false;
            for (RuleBook.Rule rule:RuleBook.hostRules)
                if (rule.enabled && !rule.copy && rule.literal!=null) { listening=true; break; }
            if (!listening || WebRoute.qqMailPage(activity.getComponentName())) return false;
            if (WebRoute.WECHAT.equals(activity.getPackageName()) && !WebRoute.wechatLinkSource(activity.getComponentName())) return false;
            downX=event.getRawX(); downY=event.getRawY();
            View hit=hit(activity.getWindow().getDecorView(),(int)downX,(int)downY);
            String value=label(hit);
            if (value!=null && WebRoute.webUri(WebRoute.QQ,value)==null
                    && RuleBook.match(RuleBook.hostRules,value,null)!=null) {
                pressed=new WeakReference<>(hit);
                original=value;
            }
            return false;
        }
        View view=pressed.get();
        if (view==null) return false;
        int slop=ViewConfiguration.get(activity).getScaledTouchSlop();
        if (action==MotionEvent.ACTION_CANCEL || event.getPointerCount()!=1
                || Math.abs(event.getRawX()-downX)>slop || Math.abs(event.getRawY()-downY)>slop
                || event.getEventTime()-event.getDownTime()>=ViewConfiguration.getLongPressTimeout()) {
            reset();
            return false;
        }
        if (action!=MotionEvent.ACTION_UP) return false;
        String value=original;
        reset();
        if (!value.equals(label(view)) || !view.isAttachedToWindow()) return false;
        return LinkMenu.showContent(activity,view,new Point((int)downX,(int)downY),value,null,null,choice->{});
    }

    static View hit(View view,int x,int y) {
        Rect bounds=new Rect();
        // globalVisibleRect is in root coordinates; convert the raw screen point once per root.
        Point origin=new Point();
        if (!view.getGlobalVisibleRect(bounds,origin)) return null;
        int[] pos=new int[2]; view.getLocationOnScreen(pos);
        if (!bounds.contains(x-pos[0]+origin.x+view.getScrollX(),y-pos[1]+origin.y+view.getScrollY())) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for (int i=group.getChildCount()-1;i>=0;i--) {
                View found=hit(group.getChildAt(i),x,y);
                if (found!=null) return found;
            }
        }
        return view;
    }
    private static String label(View v) {
        if (v==null || v instanceof EditText || v.onCheckIsTextEditor()) return null;
        if (v instanceof TextView) {
            TextView text=(TextView)v;
            if (text.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod) return null;
            CharSequence value=text.getText();
            return value==null?null:value.toString();
        }
        if (!(v instanceof ViewGroup)) {
            AccessibilityNodeInfo node=v.createAccessibilityNodeInfo();
            if (node==null) return null;
            try {
                CharSequence value=node.isPassword() || node.isEditable()?null:node.getText();
                return value==null?null:value.toString();
            } finally { node.recycle(); }
        }
        return null;
    }
}
