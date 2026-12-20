package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.PopupWindow;

/** A non-interactive window above the settings dialog, placed against the activity's full bounds. */
final class IconPreview {
    private final Activity owner;
    private final Dialog dialog;
    private final int resource;
    private final int[] values;
    private final View root;
    private final Runnable timeout=this::hide;
    private PopupWindow popup;

    IconPreview(Activity owner,Dialog dialog,int resource,int[] values){
        this.owner=owner;
        this.dialog=dialog;
        this.resource=resource;
        this.values=values;
        root=owner.getWindow().getDecorView();
    }

    static String encode(int[] v){
        return v[0]+","+v[1]+","+v[2]+","+v[3]+","+v[4]+","+v[5];
    }

    void show(){
        if(values[0]!=0 || !dialog.isShowing() || owner.isFinishing() || owner.isDestroyed())return;
        Rect box=CopyJump.iconBounds(root,values[1],values[5]==1,values[3],values[4]);
        if(box==null)return;
        int[] origin=new int[2];
        root.getLocationOnScreen(origin);
        box.offset(-origin[0],-origin[1]);
        try {
            if(popup==null){
                ImageView icon=new ImageView(owner);
                icon.setImageResource(resource);
                icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                popup=CopyJump.iconWindow(icon,box);
                popup.setTouchable(false);
                popup.setClippingEnabled(false);
                if(Build.VERSION.SDK_INT>=29)popup.setIsLaidOutInScreen(true);
                popup.showAtLocation(dialog.getWindow().getDecorView(),Gravity.TOP|Gravity.LEFT,box.left,box.top);
            }else{
                GradientDrawable mask=(GradientDrawable)popup.getContentView().getBackground();
                mask.setCornerRadius(box.width()*.25f);
                popup.update(box.left,box.top,box.width(),box.height());
            }
            reschedule();
        } catch(WindowManager.BadTokenException | IllegalArgumentException unavailable){
            hide();
        }
    }

    void reschedule(){
        if(popup==null)return;
        root.removeCallbacks(timeout);
        root.postDelayed(timeout,values[2]*1000L);
    }

    void hide(){
        root.removeCallbacks(timeout);
        if(popup!=null){
            PopupWindow old=popup;
            popup=null;
            try{old.dismiss();}catch(IllegalArgumentException detached){}
        }
    }
}
