// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.Property;
import android.view.View;
import android.view.ViewGroup;

public class Fade extends Visibility {
    public static final int IN = 1, OUT = 2;
    private static final int[] LOOK = {android.R.attr.fadingMode};
    private static final String ALPHA = "petrel:alpha";
    private static final Property<View, Float> FADE = new Property<View, Float>(Float.class, "transitionAlpha") {
        public Float get(View view) { return view.getTransitionAlpha(); }
        public void set(View view, Float value) { view.setTransitionAlpha(value); }
    };

    public Fade() {}

    public Fade(int mode) {
        setMode(mode);
    }

    public Fade(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        setMode(a.getInt(0, getMode()));
        a.recycle();
    }

    public void captureStartValues(TransitionValues values) {
        super.captureStartValues(values);
        values.values.put(ALPHA, values.view.getTransitionAlpha());
    }

    private static Animator fade(View view, float from, float to) {
        if (from == to) return null;
        view.setTransitionAlpha(from);
        ObjectAnimator out = ObjectAnimator.ofFloat(view, FADE, from, to);
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { view.setTransitionAlpha(1); }
        });
        return out;
    }

    /** One that was on its way goes on from where it was. */
    private static float from(TransitionValues start, float otherwise) {
        Object alpha = start == null ? null : start.values.get(ALPHA);
        return alpha == null ? otherwise : (Float) alpha;
    }

    public Animator onAppear(ViewGroup root, View view, TransitionValues start, TransitionValues end) {
        float from = from(start, 0);
        return fade(view, from == 1 ? 0 : from, 1);
    }

    public Animator onDisappear(ViewGroup root, View view, TransitionValues start, TransitionValues end) { return fade(view, from(start, 1), 0); }
}
