package io.github.lp9258.linkchoice;

import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

final class LinkAnchor {
    private static final int TOUCH = 0x6c430104;

    static void record(View window, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
            window.setTag(TOUCH, new long[]{event.getEventTime(), (int) event.getRawX(), (int) event.getRawY()});
        } else if (action == MotionEvent.ACTION_CANCEL) {
            window.setTag(TOUCH, null);
        }
    }

    static Point recent(View source) {
        Object tag = source.getRootView().getTag(TOUCH);
        if (!(tag instanceof long[])) return null;
        long[] mark = (long[]) tag;
        return SystemClock.uptimeMillis() - mark[0] < 3500 ? new Point((int) mark[1], (int) mark[2]) : null;
    }

    // Find only text at the gesture or the specific view supplied by a span callback.
    static Rect find(View view, Point tap, Uri url, Object clickedSpan) {
        if (view == null || !view.isShown()) return null;
        if (view instanceof TextView) return textLine((TextView) view, tap, url, clickedSpan);
        if (tap == null || !(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        int[] pos = new int[2];
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            child.getLocationOnScreen(pos);
            if (tap.x < pos[0] || tap.y < pos[1] || tap.x >= pos[0] + child.getWidth()
                    || tap.y >= pos[1] + child.getHeight()) continue;
            Rect line = find(child, tap, url, clickedSpan);
            if (line != null) return line;
        }
        return null;
    }

    private static Rect textLine(TextView view, Point tap, Uri url, Object clickedSpan) {
        Layout layout = view.getLayout();
        if (layout == null) return null;
        CharSequence text = layout.getText();
        int start = -1, end = -1;
        if (text instanceof Spanned) {
            Spanned spans = (Spanned) text;
            if (clickedSpan != null) {
                start = spans.getSpanStart(clickedSpan);
                end = spans.getSpanEnd(clickedSpan);
            }
            if (start < 0 && tap != null) {
                int[] p = new int[2];
                view.getLocationOnScreen(p);
                int offset = view.getOffsetForPosition(tap.x - p[0], tap.y - p[1]);
                if (offset >= 0) {
                    for (ClickableSpan span : spans.getSpans(offset, offset, ClickableSpan.class)) {
                        int s = spans.getSpanStart(span), e = spans.getSpanEnd(span);
                        String address = span instanceof URLSpan ? ((URLSpan) span).getURL()
                                : text.subSequence(s, e).toString();
                        if (url.equals(WebRoute.webUri(view.getContext().getPackageName(), address))) { start = s; end = e; break; }
                    }
                }
            }
        }
        if (start < 0) {
            String address = url.toString();
            start = TextUtils.indexOf(text, address);
            if (start < 0 && address.contains("://")) {
                address = address.substring(address.indexOf("://") + 3);
                start = TextUtils.indexOf(text, address);
            }
            if (start < 0 || address.isEmpty()) return null;
            if (tap != null) {
                int[] p = new int[2];
                view.getLocationOnScreen(p);
                int offset = view.getOffsetForPosition(tap.x - p[0], tap.y - p[1]);
                if (offset >= start + address.length()) {
                    int next = TextUtils.indexOf(text, address, Math.max(0, offset - address.length() + 1));
                    if (next >= 0 && next <= offset) start = next;
                }
            }
            end = start + address.length();
        }
        if (end <= start || end > text.length()) return null;
        int[] origin = new int[2];
        view.getLocationOnScreen(origin);
        int x = origin[0] + view.getTotalPaddingLeft() - view.getScrollX();
        int y = origin[1] + view.getTotalPaddingTop() - view.getScrollY();
        Rect visible = new Rect();
        view.getWindowVisibleDisplayFrame(visible);
        Rect local = new Rect();
        if (!view.getLocalVisibleRect(local)) return null;
        local.offset(origin[0] - view.getScrollX(), origin[1] - view.getScrollY());
        if (!visible.intersect(local)) return null;
        // Stay on the tapped line, even when the same link wraps onto several lines.
        int first = Math.max(layout.getLineForOffset(start), layout.getLineForVertical(visible.top - y));
        int last = Math.min(layout.getLineForOffset(end - 1), layout.getLineForVertical(visible.bottom - 1 - y));
        if (last < first) return null;
        int row = tap == null ? first : Math.max(first, Math.min(last, layout.getLineForVertical(tap.y - y)));
        Path selection = new Path();
        layout.getSelectionPath(Math.max(start, layout.getLineStart(row)), Math.min(end, layout.getLineEnd(row)), selection);
        RectF width = new RectF();
        selection.computeBounds(width, true);
        Rect line = new Rect(x + (int) Math.floor(width.left), y + layout.getLineTop(row),
                x + (int) Math.ceil(width.right), y + layout.getLineBottom(row));
        return line.intersect(visible) ? line : null;
    }
}
