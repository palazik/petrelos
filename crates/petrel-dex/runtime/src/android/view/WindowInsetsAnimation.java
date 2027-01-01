// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Insets;
import android.view.animation.Interpolator;
import java.util.List;

public final class WindowInsetsAnimation {
    public abstract static class Callback {
        public static final int DISPATCH_MODE_STOP = 0, DISPATCH_MODE_CONTINUE_ON_SUBTREE = 1;
        private final int mode;
        public Callback(int mode) { this.mode = mode; }
        public final int getDispatchMode() { return mode; }
        public void onPrepare(WindowInsetsAnimation animation) {}
        public Bounds onStart(WindowInsetsAnimation animation, Bounds bounds) { return bounds; }
        public abstract WindowInsets onProgress(WindowInsets insets, List<WindowInsetsAnimation> running);
        public void onEnd(WindowInsetsAnimation animation) {}
    }

    public static final class Bounds {
        private final Insets lower, upper;
        public Bounds(Insets lower, Insets upper) { this.lower = lower; this.upper = upper; }
        public Insets getLowerBound() { return lower; }
        public Insets getUpperBound() { return upper; }
        public Bounds inset(Insets by) { return this; }
    }

    private final int types;
    private final Interpolator pace;
    private final long time;
    private float part, alpha = 1;

    public WindowInsetsAnimation(int types, Interpolator pace, long time) { this.types = types; this.pace = pace; this.time = time; }
    public int getTypeMask() { return types; }
    public float getFraction() { return part; }
    public float getInterpolatedFraction() { return pace == null ? part : pace.getInterpolation(part); }
    public Interpolator getInterpolator() { return pace; }
    public long getDurationMillis() { return time; }
    public void setFraction(float part) { this.part = part; }
    public float getAlpha() { return alpha; }
    public void setAlpha(float alpha) { this.alpha = alpha; }
}
