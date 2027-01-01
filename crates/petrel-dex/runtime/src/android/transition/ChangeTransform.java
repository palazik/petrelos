// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

/** Turns, sizes and shifts a view from how it was. */
public class ChangeTransform extends Transition {
    private static final String LOOKS = "petrel:transform";
    private static final String[] KEYS = {LOOKS};
    private static final int[] LOOK = {android.R.attr.reparent, android.R.attr.reparentWithOverlay};

    private boolean reparent = true, overlay = true;

    public ChangeTransform() {}

    public ChangeTransform(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        reparent = a.getBoolean(0, true);
        overlay = a.getBoolean(1, true);
        a.recycle();
    }

    public boolean getReparentWithOverlay() { return overlay; }
    public void setReparentWithOverlay(boolean with) { overlay = with; }
    public boolean getReparent() { return reparent; }
    public void setReparent(boolean reparent) { this.reparent = reparent; }
    public String[] getTransitionProperties() { return KEYS; }

    /** A list, as that one can be compared. */
    private static void take(TransitionValues values) {
        View v = values.view;
        if (v.getVisibility() == View.GONE) return;
        ArrayList<Float> all = new ArrayList<>(8);
        for (float one : new float[] {v.getTranslationX(), v.getTranslationY(), v.getTranslationZ(), v.getScaleX(), v.getScaleY(), v.getRotationX(), v.getRotationY(), v.getRotation()}) all.add(one);
        values.values.put(LOOKS, all);
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }

    private static void put(View v, ArrayList<Float> a, ArrayList<Float> b, float at) {
        v.setTranslationX(mix(a, b, 0, at));
        v.setTranslationY(mix(a, b, 1, at));
        v.setTranslationZ(mix(a, b, 2, at));
        v.setScaleX(mix(a, b, 3, at));
        v.setScaleY(mix(a, b, 4, at));
        v.setRotationX(mix(a, b, 5, at));
        v.setRotationY(mix(a, b, 6, at));
        v.setRotation(mix(a, b, 7, at));
    }

    private static float mix(ArrayList<Float> a, ArrayList<Float> b, int i, float at) { return a.get(i) + (b.get(i) - a.get(i)) * at; }

    @SuppressWarnings("unchecked")
    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        ArrayList<Float> a = start == null ? null : (ArrayList<Float>) start.values.get(LOOKS), b = end == null ? null : (ArrayList<Float>) end.values.get(LOOKS);
        if (a == null || b == null || a.equals(b)) return null;
        View view = end.view;
        put(view, a, b, 0);
        ValueAnimator out = ValueAnimator.ofFloat(0, 1);
        out.addUpdateListener(animation -> put(view, a, b, animation.getAnimatedFraction()));
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { put(view, a, b, 1); }
        });
        return out;
    }
}
