package dev.local.linkchoice;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

final class LinkMenu {
    // Private keyed tags on the host decor coordinate every hook, including separate class loaders.
    private static final int GESTURE_TAG = 0x6c430101;
    private static final int MENU_TAG = 0x6c430102;
    enum Choice { INTERNAL, EXTERNAL, COPY, CANCEL, APP }
    interface Listener { void choose(Choice choice); }

    private static boolean isNightMode(Activity activity) {
        // QQ's in-app night switch does not necessarily change Android uiMode.
        // Read its current flag on each menu open, never infer it from chat content.
        if (WebRoute.QQ.equals(activity.getPackageName())) {
            try {
                Class<?> theme = Class.forName("com.tencent.mobileqq.utils.QQTheme", false, activity.getClassLoader());
                Object night = theme.getMethod("isNowThemeIsNight").invoke(null);
                if (night instanceof Boolean) return (Boolean) night;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                // Older clients and some secondary processes only expose Android's configuration.
            }
        }
        return (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static void onTouchDown(Activity activity, long downTime) {
        if (activity.getWindow() != null) activity.getWindow().getDecorView().setTag(GESTURE_TAG, downTime);
    }

    static boolean show(Activity activity, Point touch, Uri url, Listener listener) {
        return show(activity, null, touch, url, listener);
    }

    static boolean show(Activity activity, View sender, Point touch, Uri url, Listener listener) {
        return show(activity, sender, touch, url, null, listener);
    }

    static boolean show(Activity activity, View sender, Point touch, Uri url, Object clickedSpan, Listener listener) {
        String content = url.toString();
        if (clickedSpan instanceof android.text.style.URLSpan) {
            String original = ((android.text.style.URLSpan)clickedSpan).getURL();
            if (original!=null) content=original;
        } else if (clickedSpan!=null && sender instanceof TextView && ((TextView)sender).getText() instanceof android.text.Spanned) {
            android.text.Spanned text=(android.text.Spanned)((TextView)sender).getText();
            int start=text.getSpanStart(clickedSpan),end=text.getSpanEnd(clickedSpan);
            if (start>=0 && end>start) {
                String raw=text.subSequence(start,end).toString();
                if (url.equals(WebRoute.webUri(activity.getPackageName(),raw))) content=raw;
            }
        }
        return showContent(activity,sender,touch,content,url,clickedSpan,listener);
    }

    static boolean showContent(Activity activity, View sender, Point touch, String content, Uri url,
                               Object clickedSpan, Listener listener) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return false;
        if (WebRoute.keepInApp(activity.getPackageName(),url)
                || RouteOptions.excluded(activity.getPackageName(),content,url)) return false;
        View host = activity.getWindow().getDecorView();
        Object gesture = host.getTag(GESTURE_TAG);
        long down = gesture instanceof Long ? (Long) gesture : -1;
        Object previous = host.getTag(MENU_TAG);
        if (previous instanceof Bundle) {
            Bundle claimed = (Bundle) previous;
            // Consume the duplicate callback. Returning false would also let the original launch run.
            if (claimed.getBoolean("visible") || (down >= 0 && down == claimed.getLong("down"))) return true;
        }
        View root = sender == null ? host : sender.getRootView();
        if (!root.isAttachedToWindow() || !root.hasWindowFocus()) return false;

        Rect area = new Rect();
        root.getWindowVisibleDisplayFrame(area);
        int[] origin = new int[2];
        root.getLocationOnScreen(origin);
        if (!area.intersect(origin[0], origin[1], origin[0] + root.getWidth(), origin[1] + root.getHeight())) return false;
        int margin = dp(activity, 8);
        area.inset(margin, margin);
        if (area.isEmpty()) return false;

        boolean dark = isNightMode(activity);
        Dialog dialog = new Dialog(activity, dark ? android.R.style.Theme_Material_Dialog_NoActionBar
                : android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        Bundle claim = new Bundle();
        claim.putLong("down", down);
        claim.putBoolean("visible", true);
        host.setTag(MENU_TAG, claim);
        try {
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            int inset = dp(activity, 5);
            card.setPadding(inset, inset, inset, inset);
            boolean ownPage = BrowserActivity.PACKAGE.equals(activity.getPackageName());
            RuleBook.Rule rule = RuleBook.match(ownPage ? RuleBook.local(activity) : RuleBook.hostRules, content, url);
            AppRoute target = AppRoute.find(activity,content,url,rule);
            if (url==null && target==null) { host.setTag(MENU_TAG,null); return false; }
            for(Choice type:RouteOptions.order){
                if(type==Choice.APP && target==null)continue;
                if(url==null && (type==Choice.INTERNAL || type==Choice.EXTERNAL))continue;
                if(card.getChildCount()>0)divider(card,dark);
                if(type==Choice.APP){
                    android.widget.ImageView badge=addRow(card,target.label,type,dark,dialog,choice->
                            target.open(activity,false,ok->listener.choose(ok?choice:Choice.CANCEL)));
                    if(target.icon!=null)badge.setImageDrawable(target.icon);
                }else if(type==Choice.COPY){
                    String label=url==null?RuleBook.t("复制文字","Copy text"):RouteOptions.label(type);
                    addRow(card,label,type,dark,dialog,choice->{
                        try{
                            ClipboardManager clipboard=activity.getSystemService(ClipboardManager.class);
                            clipboard.setPrimaryClip(ClipData.newPlainText(label,url==null?content:url.toString()));
                            if(Build.VERSION.SDK_INT<33)Toast.makeText(activity,RuleBook.t("已复制","Copied"),Toast.LENGTH_SHORT).show();
                            listener.choose(choice);
                        } catch(RuntimeException failure){
                            Toast.makeText(activity,RuleBook.t("复制失败，请重试","Could not copy"),Toast.LENGTH_SHORT).show();
                        }
                    });
                }else addRow(card,RouteOptions.label(type),type,dark,dialog,listener);
            }
            card.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            int preferredWidth = Math.max(dp(activity, 184), card.getMeasuredWidth());
            card.measure(View.MeasureSpec.makeMeasureSpec(Math.min(area.width(), preferredWidth), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(area.height(), View.MeasureSpec.AT_MOST));
            int width = card.getMeasuredWidth(), height = card.getMeasuredHeight();
            Rect link = url != null && WebRoute.QQ.equals(activity.getPackageName())
                    ? LinkAnchor.find(sender == null ? root : sender, touch, url, clickedSpan) : null;
            if (link == null && touch == null && sender instanceof TextView
                    && ((TextView) sender).getLineCount() == 1) {
                Rect visible = new Rect();
                if (sender.getLocalVisibleRect(visible) && visible.height() < area.height() / 2) {
                    int[] location = new int[2];
                    sender.getLocationOnScreen(location);
                    touch = new Point(location[0] + visible.centerX(), location[1] + visible.bottom);
                }
            }
            int anchorX = link != null ? (touch == null ? link.centerX() : Math.max(link.left, Math.min(link.right, touch.x)))
                    : touch == null ? area.centerX() : touch.x;
            int anchorY = link != null ? link.bottom : touch == null ? area.centerY() : touch.y;
            int left = Math.max(area.left, Math.min(anchorX - width / 2, area.right - width));
            int top = anchorY + margin;
            if (top + height > area.bottom) top = (link != null ? link.top : anchorY) - height - margin;
            top = Math.max(area.top, Math.min(top, area.bottom - height));

            dialog.setContentView(card);
            dialog.setCanceledOnTouchOutside(true);
            dialog.setOnCancelListener(ignored -> listener.choose(Choice.CANCEL));
            dialog.setOnDismissListener(ignored -> {
                claim.putBoolean("visible", false);
                host.postDelayed(() -> {
                    if (host.getTag(MENU_TAG) == claim) host.setTag(MENU_TAG, null);
                }, 1500);
            });
            Window window = dialog.getWindow();
            window.setTitle("LinkChoice Menu");
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            window.setFormat(PixelFormat.TRANSLUCENT);
            window.setElevation(dp(activity, 9));
            WindowManager.LayoutParams layout = window.getAttributes();
            layout.gravity = Gravity.TOP | Gravity.LEFT;
            layout.width = width;
            layout.height = height;
            // Floating dialogs use the host task's available frame as their coordinate origin.
            Rect frame = new Rect();
            root.getWindowVisibleDisplayFrame(frame);
            layout.x = left - frame.left;
            layout.y = top - frame.top;
            window.setAttributes(layout);

            WindowManager wm = activity.getWindowManager();
            boolean blur = Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled();
            GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    dark ? new int[]{0xFF45494F, 0xFF22262D} : new int[]{0xFFFFFFFF, 0xFFF0F4FA});
            glass.setCornerRadius(dp(activity, 23));
            glass.setStroke(1, dark ? 0x78FFFFFF : 0xEEFFFFFF);
            glass.setAlpha(blur ? (dark ? 205 : 194) : 248);
            window.setBackgroundDrawable(glass);
            window.getDecorView().setPadding(0, 0, 0, 0);
            window.getDecorView().setClipToOutline(true);
            if (Build.VERSION.SDK_INT >= 29) window.getDecorView().setForceDarkAllowed(false);
            if (Build.VERSION.SDK_INT >= 31) window.setBackgroundBlurRadius(dp(activity, 23));
            dialog.show();
            return true;
        } catch (RuntimeException failure) {
            if (host.getTag(MENU_TAG) == claim) host.setTag(MENU_TAG, null);
            if (dialog.isShowing()) dialog.dismiss();
            return false;
        }
    }

    private static void divider(LinearLayout card, boolean dark) {
        View line = new View(card.getContext());
        line.setBackgroundColor(dark ? 0x29FFFFFF : 0x1D283747);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, 1);
        size.leftMargin = dp(card.getContext(), 43);
        size.rightMargin = dp(card.getContext(), 12);
        card.addView(line, size);
    }

    private static android.widget.ImageView addRow(LinearLayout card, String label, Choice choice, boolean dark,
            Dialog dialog, Listener listener) {
        Context ctx = card.getContext();
        int ink = dark ? 0xFFF4F5F7 : 0xFF19202B;
        LinearLayout row=new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(ctx,48));
        row.setPadding(dp(ctx,12),dp(ctx,6),dp(ctx,16),dp(ctx,6));
        android.widget.ImageView badge=new android.widget.ImageView(ctx);
        badge.setImageTintList(null);
        badge.setImageDrawable(new MenuIcon(ctx,choice,ink));
        badge.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        row.addView(badge,dp(ctx,21),dp(ctx,21));
        TextView caption=new TextView(ctx);
        caption.setText(label);
        caption.setTextSize(16);
        caption.setTextColor(ink);
        caption.setPadding(dp(ctx,12),0,0,0);
        row.addView(caption,new LinearLayout.LayoutParams(-2,-2));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(ctx, 17));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x35FFFFFF : 0x201B3148), null, mask));
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            listener.choose(choice);
        });
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return badge;
    }

    private static int dp(Context ctx, float value) {
        return Math.round(ctx.getResources().getDisplayMetrics().density * value);
    }

    private static final class MenuIcon extends Drawable {
        private final Choice choice;
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

        MenuIcon(Context ctx, Choice choice, int color) {
            this.choice = choice;
            pen.setColor(color);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.65f);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
            setBounds(0, 0, dp(ctx, 20), dp(ctx, 20));
        }

        @Override public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            if(choice==Choice.APP){
                c.drawRoundRect(3,3,21,21,5,5,pen);
                c.drawLine(8,16,16,8,pen);
                c.drawLine(9,8,16,8,pen);
                c.drawLine(16,8,16,15,pen);
            }else if (choice == Choice.INTERNAL) {
                c.drawRoundRect(2.8f, 4, 21.2f, 20, 3.4f, 3.4f, pen);
                c.drawLine(3.5f, 9, 20.5f, 9, pen);
            } else if (choice == Choice.EXTERNAL) {
                c.drawCircle(12, 12, 9.2f, pen);
                android.graphics.Path needle = new android.graphics.Path();
                needle.moveTo(16.2f, 7.8f);
                needle.lineTo(13.3f, 13.3f);
                needle.lineTo(7.8f, 16.2f);
                needle.lineTo(10.7f, 10.7f);
                needle.close();
                c.drawPath(needle, pen);
            } else {
                c.drawRoundRect(8, 8, 20.5f, 21, 2.5f, 2.5f, pen);
                android.graphics.Path back = new android.graphics.Path();
                back.moveTo(5, 16);
                back.quadTo(3.5f, 16, 3.5f, 14);
                back.lineTo(3.5f, 5.5f);
                back.quadTo(3.5f, 3, 6, 3);
                back.lineTo(14, 3);
                back.quadTo(16, 3, 16, 5.5f);
                c.drawPath(back, pen);
            }
            c.restore();
        }

        @Override public void setAlpha(int alpha) { pen.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { pen.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
