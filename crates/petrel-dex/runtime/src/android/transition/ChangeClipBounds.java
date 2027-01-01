// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.RectEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class ChangeClipBounds extends Transition {
    private static final String CLIP = "petrel:clipBounds", WHOLE = "petrel:clipBounds.whole";
    private static final String[] KEYS = {CLIP};

    public ChangeClipBounds() {}

    public ChangeClipBounds(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public String[] getTransitionProperties() { return KEYS; }

    private static void take(TransitionValues values) {
        View view = values.view;
        if (view.getVisibility() == View.GONE) return;
        values.values.put(CLIP, view.getClipBounds());
        values.values.put(WHOLE, new Rect(0, 0, view.getWidth(), view.getHeight()));
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }

    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        if (start == null || end == null || !start.values.containsKey(CLIP) || !end.values.containsKey(CLIP)) return null;
        Rect a = (Rect) start.values.get(CLIP), b = (Rect) end.values.get(CLIP);
        if (a == null && b == null) return null;
        Rect from = a != null ? a : (Rect) start.values.get(WHOLE), to = b != null ? b : (Rect) end.values.get(WHOLE);
        if (from.equals(to)) return null;
        View view = end.view;
        view.setClipBounds(from);
        ValueAnimator out = ValueAnimator.ofObject(new RectEvaluator(new Rect()), from, to);
        out.addUpdateListener(animation -> view.setClipBounds((Rect) animation.getAnimatedValue()));
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { view.setClipBounds(b); }
        });
        return out;
    }
}
