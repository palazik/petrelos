// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public class AdapterViewFlipper extends AdapterViewAnimator {
    private static final int[] LOOK = {android.R.attr.flipInterval, android.R.attr.autoStart};

    private int interval = 10000;
    private boolean auto, started, running, visible, hosted;
    private final Runnable flip = () -> { if (running) showNext(); };

    public AdapterViewFlipper(Context context) { this(context, null); }
    public AdapterViewFlipper(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AdapterViewFlipper(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AdapterViewFlipper(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        interval = a.getInt(0, interval);
        auto = a.getBoolean(1, false);
        a.recycle();
        mLoops = true;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (auto) startFlipping();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        visible = false;
        check();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        visible = visibility == VISIBLE;
        check();
    }

    @Override public void setAdapter(Adapter adapter) {
        super.setAdapter(adapter);
        check();
    }

    public int getFlipInterval() { return interval; }
    public void setFlipInterval(int flipInterval) { interval = flipInterval; }
    public void startFlipping() { started = true; check(); }
    public void stopFlipping() { started = false; check(); }

    private void again() {
        if (!running) return;
        removeCallbacks(flip);
        postDelayed(flip, interval);
    }

    @Override public void showNext() {
        again();
        super.showNext();
    }

    @Override public void showPrevious() {
        again();
        super.showPrevious();
    }

    private void check() {
        boolean run = !hosted && visible && started && getAdapter() != null;
        if (run == running) return;
        running = run;
        if (run) postDelayed(flip, interval);
        else removeCallbacks(flip);
    }

    public boolean isFlipping() { return started; }
    public void setAutoStart(boolean autoStart) { auto = autoStart; }
    public boolean isAutoStart() { return auto; }

    @Override public void fyiWillBeAdvancedByHostKThx() {
        hosted = true;
        check();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.AdapterViewFlipper"; }
}
