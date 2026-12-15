package io.github.lp9258.linkchoice;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.PowerManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** One dialog, with the same measured rows and hit targets as the regular menu. */
final class GlassDialog extends Dialog {
    private static final PathInterpolator OPEN = new PathInterpolator(.22f, .24f, .23f, 1f);
    private static final PathInterpolator CLOSE = new PathInterpolator(.35f, .12f, .55f, 1f);
    private final boolean dark, reduced, frostAllowed;
    private final float density;
    private Pane panel;
    private GlassTouchFrame frame;
    private LinearLayout rows;
    private View frost, tint;
    private ValueAnimator motion;
    private boolean closing, above, fromRight;
    private float fraction;
    private int width, height;

    GlassDialog(Activity activity, boolean dark) {
        super(activity, dark ? android.R.style.Theme_Material_Dialog_NoActionBar
                : android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        this.dark = dark;
        density = activity.getResources().getDisplayMetrics().density;
        PowerManager power = activity.getSystemService(PowerManager.class);
        boolean saving = power != null && power.isPowerSaveMode();
        reduced = saving || !ValueAnimator.areAnimatorsEnabled();
        frostAllowed = Build.VERSION.SDK_INT >= 31 && !saving
                && (activity.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0
                && activity.getWindowManager().isCrossWindowBlurEnabled();
    }

    Rect setPanel(LinearLayout content, int originX, boolean above, View host, int left, int top, Rect area) {
        rows = content;
        this.above = above;
        width = rows.getMeasuredWidth();
        height = rows.getMeasuredHeight();
        fromRight = left + originX > area.centerX();
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR, dark
                ? new int[]{0xff484953, 0xff23242a, 0xff343740}
                : new int[]{0xffffffff, 0xfff7f9fc, 0xffe7ebf1});
        surface.setAlpha(246);
        panel = new Pane(width, height);
        if (Build.VERSION.SDK_INT >= 31 && frostAllowed && host != null && host.isHardwareAccelerated()) {
            try {
                frost = new Frost(host, left, top, width, height, density, surface);
                panel.addView(frost, new FrameLayout.LayoutParams(-1, -1));
                surface.setAlpha(dark ? 184 : 155);
            } catch (RuntimeException | LinkageError unavailable) {
                // Custom host drawing and GPU effects are optional.
            }
        }
        tint = new View(getContext());
        tint.setBackground(surface);
        panel.addView(tint, new FrameLayout.LayoutParams(-1, -1));
        panel.addView(rows, new FrameLayout.LayoutParams(-1, -1));

        int gutter = Math.round(30f * density);
        Rect room = new Rect(Math.min(gutter, left - area.left), Math.min(gutter, top - area.top),
                Math.min(gutter, area.right - left - width), Math.min(gutter, area.bottom - top - height));
        frame = new GlassTouchFrame(panel, rows, room, dark, reduced, this::cancel);
        setContentView(frame);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        View decor = window.getDecorView();
        decor.setPadding(0, 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 29) decor.setForceDarkAllowed(false);
        drawPhase(reduced ? 1f : 0f);
        return room;
    }

    private static float ease(float t, float from, float to) {
        float u = Math.max(0f, Math.min(1f, (t - from) / (to - from)));
        return u * u * (3f - 2f * u);
    }

    /** A single reversible path in panel coordinates. Only the timing changes on exit. */
    private void drawPhase(float t) {
        fraction = t;
        float bead = Math.min(31f * density, Math.min(width, height));
        float roundSize = bead + (Math.min(width, height) - bead) * t;
        float fill = ease(t, .24f, 1f);
        float lens = Math.min(19f * density, width - bead) * (1f - ease(t, 0f, .21f));
        float w = Math.min(width, roundSize + lens + (width - roundSize) * fill);
        float h = roundSize + (height - roundSize) * fill;
        // Hold the near corner at the same end of the link, including when opening upwards.
        float x = fromRight ? width - w : 0f;
        float y = above ? height - h : 0f;
        float round = Math.min(w, h) * .5f;
        float radius = round + (Math.min(round, density * 23f) - round) * ease(t, .46f, 1f);
        panel.shape(x, y, w, h, radius);

        float cx = x + w * .5f, cy = y + h * .5f;
        float reveal = ease(t, .22f, .84f);
        if (frost != null) {
            frost.setPivotX(cx);
            frost.setPivotY(cy);
            float zoom = 1f + .19f * (1f - fill);
            frost.setScaleX(zoom);
            frost.setScaleY(zoom);
            tint.setAlpha(.49f + .51f * reveal);
        }
        // Follow the lens instead of zooming about the final menu centre. The background
        // already provides the blur, so the text needs no separate off-screen blur passes.
        float scale = 1f - .26f * (1f - t);
        rows.setTranslationX(cx - width * .5f);
        rows.setTranslationY(cy - height * .5f);
        rows.setScaleX(scale);
        rows.setScaleY(scale);
        rows.setAlpha(reveal);
    }

    private void play(boolean cancel) {
        final boolean reverse = closing;
        final float dx = panel.getTranslationX(), dy = panel.getTranslationY();
        final float sx = panel.getScaleX() - 1f, sy = panel.getScaleY() - 1f;
        motion = ValueAnimator.ofFloat(fraction, reverse ? 0f : 1f);
        motion.setInterpolator(reverse ? CLOSE : OPEN);
        motion.setDuration(reverse ? Math.max(64, Math.round(182 * fraction)) : 225);
        motion.addUpdateListener(a -> {
            drawPhase((float) a.getAnimatedValue());
            if (reverse) {
                // Unwind any pull from a drag selection before reaching the starting lens.
                float remaining = 1f - a.getAnimatedFraction();
                panel.setScaleX(1f + sx * remaining);
                panel.setScaleY(1f + sy * remaining);
                panel.setTranslationX(dx * remaining);
                panel.setTranslationY(dy * remaining);
                panel.setAlpha(ease(remaining, 0f, .055f));
            }
        });
        motion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                motion = null;
                if (reverse) finishClose(cancel);
            }
        });
        motion.start();
    }

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!reduced && !closing) play(false);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        return closing || super.dispatchTouchEvent(event);
    }

    @Override public void cancel() {
        close(true);
    }

    /** Start closing now; the selected action can run immediately, exactly once. */
    boolean select() {
        if (closing || !isShowing()) return false;
        close(false);
        return true;
    }

    private void close(boolean cancel) {
        if (closing) return;
        closing = true;
        if (panel != null) stopMotion();
        if (reduced || !isShowing() || panel == null || !panel.isAttachedToWindow() || fraction <= 0f) {
            finishClose(cancel);
        } else {
            play(cancel);
        }
    }

    private void finishClose(boolean cancel) {
        if (cancel) super.cancel();
        else super.dismiss();
    }

    private void stopMotion() {
        if (motion != null) {
            motion.removeAllListeners();
            motion.cancel();
            motion = null;
        }
        if (frame != null) frame.stop();
    }

    @Override protected void onStop() {
        if (panel != null) stopMotion();
        super.onStop();
    }

    private final class Pane extends FrameLayout {
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect shape = new Rect();
        private Path softwareClip;
        private float radius;

        Pane(int w, int h) {
            super(GlassDialog.this.getContext());
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(1f, density * .85f));
            rim.setShader(new LinearGradient(0, 0, w * .4f, h, dark
                    ? new int[]{0x99ffffff, 0x24ffffff, 0x50ffffff}
                    : new int[]{0xfaffffff, 0x53ffffff, 0xd0ffffff}, null, Shader.TileMode.CLAMP));
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) {
                    o.setRoundRect(shape, radius);
                }
            });
            setClipToOutline(true);
            setElevation(7f * density);
        }

        void shape(float x, float y, float w, float h, float r) {
            shape.set(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
            radius = r;
            invalidateOutline();
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas c) {
            int save = c.save();
            if (!c.isHardwareAccelerated()) {
                // Hardware outlines are ignored on software canvases.
                if (softwareClip == null) softwareClip = new Path();
                softwareClip.rewind();
                softwareClip.addRoundRect(shape.left, shape.top, shape.right, shape.bottom,
                        radius, radius, Path.Direction.CW);
                c.clipPath(softwareClip);
            }
            super.dispatchDraw(c);
            float pad = rim.getStrokeWidth() * .5f;
            c.drawRoundRect(shape.left + pad, shape.top + pad, shape.right - pad,
                    shape.bottom - pad, radius - pad, radius - pad, rim);
            c.restoreToCount(save);
        }
    }

    /** Record just the menu region once, at one ninth the pixel count. No frame loop or pixel readback. */
    @android.annotation.TargetApi(31)
    private static final class Frost extends View {
        private final RenderNode backdrop = new RenderNode("LinkChoice.menu");
        private final GradientDrawable surface;
        Frost(View host, int left, int top, int w, int h, float density, GradientDrawable surface) {
            super(host.getContext());
            this.surface = surface;
            int[] p = new int[2];
            host.getLocationOnScreen(p);
            int width = (w + 2) / 3, height = (h + 2) / 3;
            backdrop.setPosition(0, 0, width, height);
            float blur = 3.8f * density;
            backdrop.setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP));
            Canvas c = backdrop.beginRecording();
            try {
                c.clipRect(0, 0, width, height);
                c.scale(width / (float) w, height / (float) h);
                c.scale(1.055f, 1.055f, w * .5f, h * .5f);
                c.translate(p[0] - left, p[1] - top);
                host.draw(c);
            } finally { backdrop.endRecording(); }
        }

        @Override protected void onDraw(Canvas c) {
            if (!c.isHardwareAccelerated() || !backdrop.hasDisplayList()) {
                surface.setAlpha(246);
                return;
            }
            int save = c.save();
            c.scale(getWidth() / (float) backdrop.getWidth(), getHeight() / (float) backdrop.getHeight());
            c.drawRenderNode(backdrop);
            c.restoreToCount(save);
        }

        @Override protected void onDetachedFromWindow() {
            backdrop.discardDisplayList();
            super.onDetachedFromWindow();
        }
    }
}
