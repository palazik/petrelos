// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class ChangeScroll extends Transition {
    private static final String X = "petrel:scrollX", Y = "petrel:scrollY";
    private static final String[] KEYS = {X, Y};

    public ChangeScroll() {}

    public ChangeScroll(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private static void take(TransitionValues values) {
        values.values.put(X, values.view.getScrollX());
        values.values.put(Y, values.view.getScrollY());
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }
    public String[] getTransitionProperties() { return KEYS; }

    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        if (start == null || end == null) return null;
        View view = end.view;
        int x = (Integer) start.values.get(X), y = (Integer) start.values.get(Y), toX = (Integer) end.values.get(X), toY = (Integer) end.values.get(Y);
        if (x == toX && y == toY) return null;
        view.scrollTo(x, y);
        ValueAnimator out = ValueAnimator.ofFloat(0, 1);
        out.addUpdateListener(animation -> {
            float f = animation.getAnimatedFraction();
            view.scrollTo(Math.round(x + (toX - x) * f), Math.round(y + (toY - y) * f));
        });
        return out;
    }
}
