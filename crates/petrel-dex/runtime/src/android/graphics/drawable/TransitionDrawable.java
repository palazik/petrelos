// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.graphics.Canvas;
import android.os.SystemClock;

/** Goes from its first layer to its second one. */
public class TransitionDrawable extends LayerDrawable implements Drawable.Callback {
    private long begun;
    private int duration, was, from, to, alpha;
    private boolean moving, cross;

    public TransitionDrawable(Drawable[] layers) {
        super(layers);
    }

    TransitionDrawable() {}

    LayerDrawable fresh() {
        TransitionDrawable out = new TransitionDrawable();
        out.cross = cross;
        return out;
    }

    private void go(int from, int to, int duration) {
        this.from = from;
        this.to = to;
        was = this.duration = duration;
        begun = SystemClock.uptimeMillis();
        moving = duration > 0;
        alpha = moving ? from : to;
        invalidateSelf();
    }

    public void startTransition(int duration) { go(0, 255, duration); }
    public void showSecondLayer() { go(255, 255, 0); }
    public void resetTransition() { go(0, 0, 0); }

    public void reverseTransition(int time) {
        long passed = SystemClock.uptimeMillis() - begun;
        if (passed > duration) {
            go(to == 0 ? 0 : 255, to == 0 ? 255 : 0, time);
            return;
        }
        int goal = to > from ? 0 : 255;
        go(alpha, goal, goal == 0 ? (int) passed : (int) (was - passed));
    }

    public void draw(Canvas canvas) {
        if (moving) {
            float part = Math.min(1, (float) (SystemClock.uptimeMillis() - begun) / duration);
            moving = part < 1;
            alpha = (int) (from + (to - from) * part);
        }
        Drawable first = layers.length > 0 ? layers[0].one : null, second = layers.length > 1 ? layers[1].one : null;
        Callback held = getCallback();
        // Their new alpha is for this picture only, and nobody has to hear of it.
        setCallback(null);
        if (first != null && (!cross || alpha < 255)) {
            if (cross) first.setAlpha(255 - alpha);
            first.draw(canvas);
            if (cross) first.setAlpha(255);
        }
        if (second != null && alpha > 0) {
            second.setAlpha(alpha);
            second.draw(canvas);
            second.setAlpha(255);
        }
        setCallback(held);
        if (moving) scheduleSelf(next, SystemClock.uptimeMillis() + 16);
    }

    private final Runnable next = this::invalidateSelf;

    public void setCrossFadeEnabled(boolean on) { cross = on; }
    public boolean isCrossFadeEnabled() { return cross; }
}
