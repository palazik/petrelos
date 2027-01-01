// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.os.Handler;

public class GestureDetector {
    public interface OnGestureListener {
        boolean onDown(MotionEvent event);
        void onShowPress(MotionEvent event);
        boolean onSingleTapUp(MotionEvent event);
        boolean onScroll(MotionEvent down, MotionEvent now, float dx, float dy);
        void onLongPress(MotionEvent event);
        boolean onFling(MotionEvent down, MotionEvent up, float vx, float vy);
    }

    public interface OnDoubleTapListener {
        boolean onSingleTapConfirmed(MotionEvent event);
        boolean onDoubleTap(MotionEvent event);
        boolean onDoubleTapEvent(MotionEvent event);
    }

    public interface OnContextClickListener { boolean onContextClick(MotionEvent event); }

    public static class SimpleOnGestureListener implements OnGestureListener, OnDoubleTapListener, OnContextClickListener {
        public boolean onSingleTapUp(MotionEvent event) { return false; }
        public void onLongPress(MotionEvent event) {}
        public boolean onScroll(MotionEvent down, MotionEvent now, float dx, float dy) { return false; }
        public boolean onFling(MotionEvent down, MotionEvent up, float vx, float vy) { return false; }
        public void onShowPress(MotionEvent event) {}
        public boolean onDown(MotionEvent event) { return false; }
        public boolean onDoubleTap(MotionEvent event) { return false; }
        public boolean onDoubleTapEvent(MotionEvent event) { return false; }
        public boolean onSingleTapConfirmed(MotionEvent event) { return false; }
        public boolean onContextClick(MotionEvent event) { return false; }
    }

    private final OnGestureListener listener;
    private final Handler handler;
    private final ViewConfiguration rules;
    private OnDoubleTapListener doubles;
    private boolean longOn = true, held, still, near, second, touching, later;
    private MotionEvent down, up;
    private float x, y, startX, startY;
    private VelocityTracker speed;
    private final Runnable show = this::showPress, hold = this::longPress, alone = this::tapped;

    public GestureDetector(OnGestureListener listener, Handler handler) { this(null, listener, handler); }
    public GestureDetector(OnGestureListener listener) { this(null, listener, null); }
    public GestureDetector(Context context, OnGestureListener listener) { this(context, listener, null); }
    public GestureDetector(Context context, OnGestureListener listener, Handler handler, boolean unused) { this(context, listener, handler); }

    public GestureDetector(Context context, OnGestureListener listener, Handler handler) {
        if (listener == null) throw new NullPointerException("OnGestureListener must not be null");
        this.listener = listener;
        this.handler = handler == null ? new Handler() : handler;
        rules = ViewConfiguration.get(context);
        if (listener instanceof OnDoubleTapListener) doubles = (OnDoubleTapListener) listener;
    }

    public void setOnDoubleTapListener(OnDoubleTapListener one) { doubles = one; }
    public void setContextClickListener(OnContextClickListener one) {}
    public void setIsLongpressEnabled(boolean on) { longOn = on; }
    public boolean isLongpressEnabled() { return longOn; }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }

    private void showPress() { if (down != null) listener.onShowPress(down); }

    private void longPress() {
        handler.removeCallbacks(alone);
        later = false;
        held = true;
        if (down != null) listener.onLongPress(down);
    }

    private void tapped() {
        if (doubles == null || down == null) return;
        if (touching) later = true;
        else doubles.onSingleTapConfirmed(down);
    }

    private void stop() {
        handler.removeCallbacks(show);
        handler.removeCallbacks(hold);
        handler.removeCallbacks(alone);
        held = still = near = second = later = false;
    }

    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked(), count = event.getPointerCount(), gone = action == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;
        float midX = 0, midY = 0;
        for (int i = 0; i < count; i++) {
            if (i == gone) continue;
            midX += event.getX(i);
            midY += event.getY(i);
        }
        int rest = gone < 0 ? count : count - 1;
        midX /= rest;
        midY /= rest;
        if (speed == null) speed = VelocityTracker.obtain();
        speed.addMovement(event);
        boolean done = false;
        switch (action) {
            case MotionEvent.ACTION_POINTER_DOWN:
                x = startX = midX;
                y = startY = midY;
                stop();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                x = startX = midX;
                y = startY = midY;
                break;
            case MotionEvent.ACTION_DOWN:
                if (doubles != null) {
                    boolean waited = handler.hasCallbacks(alone);
                    handler.removeCallbacks(alone);
                    if (waited && down != null && up != null && isSecond(event)) {
                        second = true;
                        done = doubles.onDoubleTap(down) | doubles.onDoubleTapEvent(event);
                    } else {
                        handler.postDelayed(alone, ViewConfiguration.getDoubleTapTimeout());
                    }
                }
                x = startX = midX;
                y = startY = midY;
                if (down != null) down.recycle();
                down = MotionEvent.obtain(event);
                still = near = touching = true;
                held = later = false;
                if (longOn) {
                    handler.removeCallbacks(hold);
                    handler.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                }
                handler.postDelayed(show, ViewConfiguration.getTapTimeout());
                done |= listener.onDown(event);
                break;
            case MotionEvent.ACTION_MOVE:
                if (held) break;
                float dx = x - midX, dy = y - midY;
                if (second) {
                    done = doubles.onDoubleTapEvent(event);
                } else if (still) {
                    float fx = midX - startX, fy = midY - startY, far = fx * fx + fy * fy;
                    int slop = rules.getScaledTouchSlop();
                    if (far > slop * slop) {
                        done = listener.onScroll(down, event, dx, dy);
                        x = midX;
                        y = midY;
                        still = near = false;
                        handler.removeCallbacks(alone);
                        handler.removeCallbacks(show);
                        handler.removeCallbacks(hold);
                    }
                } else if (Math.abs(dx) >= 1 || Math.abs(dy) >= 1) {
                    done = listener.onScroll(down, event, dx, dy);
                    x = midX;
                    y = midY;
                }
                break;
            case MotionEvent.ACTION_UP:
                touching = false;
                MotionEvent now = MotionEvent.obtain(event);
                if (second) {
                    done = doubles.onDoubleTapEvent(event);
                } else if (held) {
                    held = false;
                } else if (still) {
                    done = listener.onSingleTapUp(event);
                    if (later && doubles != null) doubles.onSingleTapConfirmed(event);
                } else {
                    speed.computeCurrentVelocity(1000, rules.getScaledMaximumFlingVelocity());
                    float vx = speed.getXVelocity(event.getPointerId(0)), vy = speed.getYVelocity(event.getPointerId(0));
                    if (Math.abs(vx) > rules.getScaledMinimumFlingVelocity() || Math.abs(vy) > rules.getScaledMinimumFlingVelocity()) done = listener.onFling(down, event, vx, vy);
                }
                if (up != null) up.recycle();
                up = now;
                speed.recycle();
                speed = null;
                second = later = false;
                handler.removeCallbacks(show);
                handler.removeCallbacks(hold);
                break;
            case MotionEvent.ACTION_CANCEL:
                stop();
                touching = false;
                speed.recycle();
                speed = null;
                break;
        }
        return done;
    }

    private boolean isSecond(MotionEvent event) {
        long pause = event.getEventTime() - up.getEventTime();
        if (!near || pause > ViewConfiguration.getDoubleTapTimeout() || pause < 40) return false;
        float dx = down.getX() - event.getX(), dy = down.getY() - event.getY(), slop = rules.getScaledDoubleTapSlop();
        return dx * dx + dy * dy < slop * slop;
    }
}
