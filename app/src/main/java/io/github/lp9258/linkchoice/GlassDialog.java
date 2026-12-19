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
import android.view.animation.LinearInterpolator;
import android.graphics.RectF;
import io.github.lp9258.linkchoice.glass.GlassLensRenderer;
import io.github.lp9258.linkchoice.glass.LinkPlacement;
import io.github.lp9258.linkchoice.glass.motion.GlassJelly;
import io.github.lp9258.linkchoice.glass.motion.GlassMorphFrame;
import io.github.lp9258.linkchoice.glass.motion.GlassMorphTuning;
import io.github.lp9258.linkchoice.glass.motion.GlassMotion;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** One dialog, with the same measured rows and hit targets as the regular menu. */
final class GlassDialog extends Dialog {
    private final boolean dark, reduced, frostAllowed;
    private final float density;
    private final GlassMotion motion = new GlassMotion();
    private final GlassJelly jelly = new GlassJelly();
    private final RectF target = new RectF(), shown = new RectF();
    private Pane panel;
    private GlassTouchFrame frame;
    private LinearLayout rows;
    private GlassLensRenderer lens;
    private ValueAnimator clock;
    private boolean closing, above, fromRight;
    private int width, height, windowWidth, windowHeight, blurLevel;
    private float outerRadius, sourceHeight;
    private float releaseTime = -1f;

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

    Rect setPanel(LinearLayout content, LinkPlacement anchor, View host, Rect area) {
        rows = content;
        above = anchor.getOpensAbove();
        fromRight = anchor.getOpensFromRight();
        width = rows.getMeasuredWidth();
        height = rows.getMeasuredHeight();
        int left = anchor.getLeft(), top = anchor.getTop();
        int gutter = Math.round(36f * density);
        Rect room = new Rect(Math.min(gutter, left - area.left), Math.min(gutter, top - area.top),
                Math.min(gutter, area.right - left - width), Math.min(gutter, area.bottom - top - height));
        windowWidth = width + room.left + room.right;
        windowHeight = height + room.top + room.bottom;
        target.set(room.left, room.top, room.left + width, room.top + height);
        RectF source = new RectF(anchor.getSource());
        source.offset(room.left - left, room.top - top);
        sourceHeight = source.height();
        motion.initialize(source, target, 23f * density, density, source, true, new GlassMorphTuning(null, null));
        motion.retarget(true);

        panel = new Pane(width, height);
        panel.addView(rows, new FrameLayout.LayoutParams(-1, -1));
        frame = new GlassTouchFrame(panel, rows, room, dark, reduced, this);
        boolean sample = frostAllowed && host != null && host.isHardwareAccelerated();
        if (Build.VERSION.SDK_INT >= 33 && sample) {
            try {
                lens = new GlassLensRenderer(host, left - room.left, top - room.top,
                        windowWidth, windowHeight, dark, this::fallback);
                frame.addView(lens, 0, new FrameLayout.LayoutParams(-1, -1));
                // Cast the shadow behind the lens, never between it and the labels.
                frame.setOutlineProvider(new ViewOutlineProvider() {
                    @Override public void getOutline(View v, Outline o) {
                        o.setRoundRect(Math.round(shown.left), Math.round(shown.top),
                                Math.round(shown.right), Math.round(shown.bottom), outerRadius);
                        o.setAlpha(.64f);
                    }
                });
                frame.setElevation(panel.getElevation());
                panel.setElevation(0f);
            } catch (RuntimeException | LinkageError unavailable) {
                lens = null;
            }
        }
        if (lens == null) {
            GradientDrawable surface = surface();
            if (Build.VERSION.SDK_INT >= 31 && sample) {
                try {
                    panel.addView(new Frost(host, left, top, width, height, density, surface),
                            0, new FrameLayout.LayoutParams(-1, -1));
                    surface.setAlpha(dark ? 184 : 155);
                } catch (RuntimeException | LinkageError unavailable) {
                    // No host graphics required for the opaque fallback.
                }
            }
            View tint = new View(getContext());
            tint.setBackground(surface);
            panel.addView(tint, panel.indexOfChild(rows) - 1, new FrameLayout.LayoutParams(-1, -1));
        }
        setContentView(frame);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        View decor = window.getDecorView();
        decor.setPadding(0, 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 29) decor.setForceDarkAllowed(false);
        motion.advanceBy(reduced ? 2f : .012f);
        render(reduced);
        return room;
    }

    private GradientDrawable surface() {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, dark
                ? new int[]{0xff484953, 0xff23242a, 0xff343740}
                : new int[]{0xffffffff, 0xfff7f9fc, 0xffe7ebf1});
    }

    private void fallback() {
        if (lens == null) return;
        lens.setVisibility(View.INVISIBLE);
        lens = null;
        panel.setBackground(surface());
    }

    // Adapted from GlassMenuSession.liveBounds / draw. Both lobes, rows and hit regions
    // use the same window coordinates and the same continuous spring state.
    private void render(boolean settled) {
        GlassMorphFrame f = motion.getFrame();
        shown.set(settled && !closing ? target : f.getBounds());
        jelly.deformMenu(shown, fromRight ? -1f : 1f, above ? -1f : 1f, density, f.getContentProgress());
        float w = Math.min(windowWidth, shown.width()), h = Math.min(windowHeight, shown.height());
        float left = Math.max(0, Math.min(shown.left, windowWidth - w));
        float top = Math.max(0, Math.min(shown.top, windowHeight - h));
        shown.set(left, top, left + w, top + h);
        float radius = Math.min(Math.min(f.getRadiusX(), f.getRadiusY()), Math.min(w, h) * .5f);
        outerRadius = radius;
        frame.invalidateOutline();
        float sx = w / width, sy = h / height;
        panel.setScaleX(sx);
        panel.setScaleY(sy);
        panel.setTranslationX(shown.centerX() - target.centerX());
        panel.setTranslationY(shown.centerY() - target.centerY());
        panel.shape(0, 0, width, height, Math.min(radius / Math.min(sx, sy), Math.min(width, height) * .5f));
        if (Build.VERSION.SDK_INT >= 33 && lens != null) {
            try {
                lens.update(shown, radius, f, jelly);
            } catch (RuntimeException | LinkageError failure) {
                fallback();
            }
        }
        rows.setScaleX(f.getContentZoom());
        rows.setScaleY(f.getContentZoom());
        rows.setAlpha(f.getRowsOpacity());
        // Quantize the temporary text blur. Only two transitions allocate a filter.
        if (Build.VERSION.SDK_INT >= 31 && frostAllowed && !reduced) {
            int level = f.getContentBlur() > 9f * density ? 2 : f.getContentBlur() > 2f * density ? 1 : 0;
            if (level != blurLevel) {
                blurLevel = level;
                float size = (level == 2 ? 3f : 1.5f) * density;
                rows.setRenderEffect(level == 0 ? null : RenderEffect.createBlurEffect(size, size, Shader.TileMode.CLAMP));
            }
        }
    }

    // Drive the upstream analytic springs with elapsed time. There is no idle frame loop.
    private void play(boolean cancel) {
        if (clock != null) return;
        final long duration = closing ? 222 : 750;
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setInterpolator(new LinearInterpolator());
        clock.setDuration(duration);
        clock.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            float last;
            @Override public void onAnimationUpdate(ValueAnimator a) {
                float progress = a.getAnimatedFraction();
                float dt = (progress - last) * duration * .001f;
                last = progress;
                boolean done = motion.advanceBy(dt * (closing ? 1.32f : 1.9f));
                jelly.advance(dt * 1.65f);
                // End sub-pixel oscillations on release, but never snap a live drag.
                if (releaseTime >= 0f && (releaseTime += dt) >= .38f) {
                    jelly.advance(2f);
                    releaseTime = -1f;
                }
                if (closing) {
                    // The upstream lens leaves its source button visible. Here the
                    // source is plain text, so retire both lobes on arrival.
                    float remaining = motion.getFrame().getBounds().height() / sourceHeight;
                    float fade = Math.max(0f, Math.min(1f, (remaining - 1f) * .5f));
                    if (done || fade <= .01f || progress >= 1f) {
                        frame.setAlpha(0f);
                        stopClock();
                        finishClose(cancel);
                        return;
                    }
                    float alpha = Math.min(frame.getAlpha(), fade * fade * (3f - 2f * fade));
                    frame.setAlpha(alpha);
                }
                render(done);
                if (!closing && done && jelly.isSettled() && progress < 1f) {
                    releaseTime = -1f;
                    stopClock();
                }
            }
        });
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                clock = null;
                if (closing) finishClose(cancel);
                else if (!jelly.isSettled()) play(false);
            }
        });
        clock.start();
    }

    void press(float x, float y) {
        releaseTime = -1f;
        jelly.down(x, y);
        play(false);
    }

    void drag(float x, float y) {
        jelly.move(x, y);
        play(false);
    }

    void release(boolean rebound) {
        jelly.release();
        if (rebound) {
            releaseTime = 0f;
            play(false);
        }
    }

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!reduced && !closing) play(false);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        return closing || super.dispatchTouchEvent(event);
    }

    @Override public void cancel() { close(true); }

    boolean select() {
        if (closing || !isShowing()) return false;
        close(false);
        return true;
    }

    private void close(boolean cancel) {
        if (closing) return;
        closing = true;
        stopClock();
        if (frame != null) frame.stop();
        if (reduced || !isShowing() || panel == null || !panel.isAttachedToWindow()) {
            finishClose(cancel);
        } else {
            jelly.release();
            motion.retarget(false);
            play(cancel);
        }
    }

    private void finishClose(boolean cancel) {
        if (cancel) super.cancel();
        else super.dismiss();
    }

    private void stopClock() {
        if (clock == null) return;
        clock.removeAllListeners();
        clock.cancel();
        clock = null;
    }

    @Override protected void onStop() {
        stopClock();
        if (frame != null) frame.stop();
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
            if (radius == r && shape.width() == w && shape.height() == h) return;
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
            if (lens == null) c.drawRoundRect(shape.left + pad, shape.top + pad, shape.right - pad,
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
