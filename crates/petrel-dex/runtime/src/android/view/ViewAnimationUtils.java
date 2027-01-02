// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;

public final class ViewAnimationUtils {
    private ViewAnimationUtils() {}

    /** Shows a view only within a circle, which grows or shrinks. */
    public static Animator createCircularReveal(View view, int x, int y, float from, float to) {
        float[] circle = {x, y, from};
        ValueAnimator out = new ValueAnimator() {
            @Override public void start() {
                if (!view.isAttachedToWindow()) throw new IllegalStateException("Cannot start this animator on a detached view!");
                super.start();
            }
        };
        out.setFloatValues(from, to);
        out.addUpdateListener(now -> {
            circle[2] = (float) now.getAnimatedValue();
            view.petrelReveal(circle);
        });
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationStart(Animator now) { view.petrelReveal(circle); }
            public void onAnimationEnd(Animator now) { view.petrelReveal(null); }
        });
        return out;
    }
}
