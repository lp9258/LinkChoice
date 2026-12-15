package io.github.lp9258.linkchoice;

import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** The window stays still. Only the glass inside it follows the pointer. */
final class GlassTouchFrame extends FrameLayout {
    private static final OvershootInterpolator RETURN = new OvershootInterpolator(1.65f);
    private final View glass, plate;
    private final LinearLayout rows;
    private final Runnable outside;
    private final float density, slop;
    private final boolean reduced;
    private float downX, downY;
    private boolean pulling, tracking;
    private View pressed;

    GlassTouchFrame(FrameLayout glass, LinearLayout rows, Rect room, boolean dark, boolean reduced, Runnable outside) {
        super(glass.getContext());
        this.glass = glass;
        this.rows = rows;
        this.outside = outside;
        this.reduced = reduced;
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        LayoutParams size = new LayoutParams(rows.getMeasuredWidth(), rows.getMeasuredHeight(), Gravity.TOP | Gravity.LEFT);
        size.leftMargin = room.left;
        size.topMargin = room.top;
        addView(glass, size);

        // A single moving highlight sits below the text, without drawing a new bitmap per row.
        int h = Math.round(48 * density);
        LayoutParams band = new LayoutParams(-1, h, Gravity.TOP);
        band.leftMargin = rows.getPaddingLeft();
        band.rightMargin = rows.getPaddingRight();
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(dark ? 0x30ffffff : 0x221b293b);
        fill.setCornerRadius(h * .5f);
        plate = new View(getContext());
        plate.setBackground(fill);
        plate.setAlpha(0f);
        glass.addView(plate, glass.indexOfChild(rows), band);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        // Use a single coordinate system even if the finger crosses several actions.
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!inside(localX(x), localY(y))) {
                    outside.run();
                    return true;
                }
                glass.animate().cancel();
                tracking = true;
                downX = x;
                downY = y;
                highlight(rowAt(x, y));
                break;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) break;
                float dx = x - downX, dy = y - downY;
                if (!pulling && dx * dx + dy * dy <= slop * slop) break;
                pulling = true;
                if (!reduced) pull(dx, dy);
                highlight(rowAt(x, y));
                break;
            case MotionEvent.ACTION_UP:
                if (!tracking) break;
                View choice = rowAt(x, y);
                release(choice == null);
                if (choice != null) choice.performClick();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                release(true);
                break;
        }
        return true;
    }

    private float localX(float x) {
        return (x - glass.getX() - glass.getPivotX()) / glass.getScaleX() + glass.getPivotX();
    }

    private float localY(float y) {
        return (y - glass.getY() - glass.getPivotY()) / glass.getScaleY() + glass.getPivotY();
    }

    private boolean inside(float x, float y) {
        return x >= 0 && x < glass.getWidth() && y >= 0 && y < glass.getHeight();
    }

    private View rowAt(float x, float y) {
        x = localX(x);
        y = localY(y);
        if (!inside(x, y)) return null;
        for (int i = 0; i < rows.getChildCount(); i++) {
            View child = rows.getChildAt(i);
            if (child.isClickable() && child.isEnabled() && child.getVisibility() == VISIBLE
                    && y >= child.getTop() && y < child.getBottom()) return child;
        }
        return null;
    }

    private void highlight(View row) {
        if (pressed != row) {
            boolean sliding = pressed != null && row != null && !reduced;
            if (pressed != null) pressed.setPressed(false);
            pressed = row;
            plate.animate().cancel();
            if (row == null) {
                plate.setAlpha(0f);
            } else {
                row.setPressed(true);
                float middle = (row.getTop() + row.getBottom() - plate.getHeight()) * .5f;
                plate.setScaleY((float) row.getHeight() / plate.getHeight());
                if (sliding) plate.animate().translationY(middle).setDuration(95).start();
                else plate.setTranslationY(middle);
                plate.setAlpha(1f);
            }
        }
    }

    private void pull(float dx, float dy) {
        float x = (float) Math.tanh(dx / (138f * density));
        float y = (float) Math.tanh(dy / (138f * density));
        float extraX = (18f * Math.abs(x) - 11f * Math.abs(y)) * density;
        float extraY = (18f * Math.abs(y) - 11f * Math.abs(x)) * density;
        // Clamp to the available gutter in split-screen and near the edges.
        extraX = Math.min(getWidth() - glass.getWidth(), extraX);
        extraY = Math.min(getHeight() - glass.getHeight(), extraY);
        glass.setScaleX(1f + extraX / glass.getWidth());
        glass.setScaleY(1f + extraY / glass.getHeight());
        glass.setTranslationX(Math.max(extraX * .5f - glass.getLeft(),
                Math.min(18f * density * x, getWidth() - glass.getRight() - extraX * .5f)));
        glass.setTranslationY(Math.max(extraY * .5f - glass.getTop(),
                Math.min(18f * density * y, getHeight() - glass.getBottom() - extraY * .5f)));
    }

    private void release(boolean spring) {
        tracking = pulling = false;
        highlight(null);
        if (spring && !reduced && (glass.getScaleX() != 1f || glass.getScaleY() != 1f
                || glass.getTranslationX() != 0f || glass.getTranslationY() != 0f)) {
            glass.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setInterpolator(RETURN).setDuration(290).start();
        }
    }

    void stop() {
        glass.animate().cancel();
        plate.animate().cancel();
        release(false);
    }
}
