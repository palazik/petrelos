// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public class ViewFlipper extends ViewAnimator {
    private static final int[] LOOK = {android.R.attr.flipInterval, android.R.attr.autoStart};

    private int interval = 3000;
    private boolean auto, started, running, visible, inhibited;
    private final Runnable flip = new Runnable() {
        @Override public void run() {
            if (!running) return;
            showNext();
            postDelayed(this, interval);
        }
    };

    public ViewFlipper(Context context) { this(context, null); }

    public ViewFlipper(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        interval = a.getInt(0, interval);
        auto = a.getBoolean(1, false);
        a.recycle();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (auto) startFlipping();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        visible = false;
        check(true);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        visible = visibility == VISIBLE;
        check(false);
    }

    public void setFlipInterval(int milliseconds) { interval = milliseconds; }
    public int getFlipInterval() { return interval; }
    public void startFlipping() { started = true; check(true); }
    public void stopFlipping() { started = false; check(true); }
    public void setInhibited(boolean inhibited) { this.inhibited = inhibited; check(true); }

    private void check(boolean now) {
        boolean run = visible && started && !inhibited;
        if (run == running) return;
        running = run;
        if (run) {
            showOnly(getDisplayedChild(), now);
            postDelayed(flip, interval);
        } else {
            removeCallbacks(flip);
        }
    }

    public boolean isFlipping() { return started; }
    public void setAutoStart(boolean autoStart) { auto = autoStart; }
    public boolean isAutoStart() { return auto; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ViewFlipper"; }
}
