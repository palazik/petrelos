// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.os.Handler;

/** Two fingers that go apart or together. */
public class ScaleGestureDetector {
    public interface OnScaleGestureListener {
        boolean onScale(ScaleGestureDetector detector);
        boolean onScaleBegin(ScaleGestureDetector detector);
        void onScaleEnd(ScaleGestureDetector detector);
    }

    public static class SimpleOnScaleGestureListener implements OnScaleGestureListener {
        public boolean onScale(ScaleGestureDetector detector) { return false; }
        public boolean onScaleBegin(ScaleGestureDetector detector) { return true; }
        public void onScaleEnd(ScaleGestureDetector detector) {}
    }

    private final OnScaleGestureListener listener;
    private final int slop;
    private float x, y, span, spanX, spanY, lastSpan, lastX, lastY, first;
    private boolean on, quick = true, stylus = true;
    private long time, last;

    public ScaleGestureDetector(Context context, OnScaleGestureListener listener) { this(context, listener, null); }

    public ScaleGestureDetector(Context context, OnScaleGestureListener listener, Handler handler) {
        this.listener = listener;
        slop = 2 * ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public boolean onTouchEvent(MotionEvent event) {
        time = event.getEventTime();
        int action = event.getActionMasked(), count = event.getPointerCount(), gone = action == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;
        boolean ends = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (action == MotionEvent.ACTION_DOWN || ends) {
            if (on) listener.onScaleEnd(this);
            on = false;
            first = 0;
            if (ends) return true;
        }
        int rest = gone < 0 ? count : count - 1;
        float mx = 0, my = 0, wide = 0, high = 0;
        for (int i = 0; i < count; i++) if (i != gone) {
            mx += event.getX(i) / rest;
            my += event.getY(i) / rest;
        }
        for (int i = 0; i < count; i++) if (i != gone) {
            wide += Math.abs(event.getX(i) - mx) / rest * 2;
            high += Math.abs(event.getY(i) - my) / rest * 2;
        }
        float all = (float) Math.hypot(wide, high);
        boolean changed = action == MotionEvent.ACTION_POINTER_DOWN || gone >= 0;
        x = mx;
        y = my;
        if (on && (rest < 2 || changed)) {
            listener.onScaleEnd(this);
            on = false;
            first = all;
        }
        if (changed) first = lastSpan = all;
        spanX = wide;
        spanY = high;
        span = all;
        if (!on && rest >= 2 && Math.abs(all - first) > slop) {
            lastSpan = all;
            lastX = wide;
            lastY = high;
            last = time;
            on = listener.onScaleBegin(this);
        }
        if (action == MotionEvent.ACTION_MOVE && on && listener.onScale(this)) {
            lastSpan = span;
            lastX = spanX;
            lastY = spanY;
            last = time;
        }
        return true;
    }

    public boolean isInProgress() { return on; }
    public float getFocusX() { return x; }
    public float getFocusY() { return y; }
    public float getCurrentSpan() { return span; }
    public float getCurrentSpanX() { return spanX; }
    public float getCurrentSpanY() { return spanY; }
    public float getPreviousSpan() { return lastSpan; }
    public float getPreviousSpanX() { return lastX; }
    public float getPreviousSpanY() { return lastY; }
    public float getScaleFactor() { return lastSpan > 0 ? span / lastSpan : 1; }
    public long getTimeDelta() { return time - last; }
    public long getEventTime() { return time; }
    public void setQuickScaleEnabled(boolean on) { quick = on; }
    public boolean isQuickScaleEnabled() { return quick; }
    public void setStylusScaleEnabled(boolean on) { stylus = on; }
    public boolean isStylusScaleEnabled() { return stylus; }
}
