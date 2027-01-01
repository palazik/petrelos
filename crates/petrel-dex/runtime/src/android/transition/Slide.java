// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.TimeInterpolator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

public class Slide extends Visibility {
    private static final int[] LOOK = {android.R.attr.slideEdge};
    private static final TimeInterpolator SLOWER = new DecelerateInterpolator(), FASTER = new AccelerateInterpolator();

    private int edge = Gravity.BOTTOM;
    private float fraction = 1;

    public Slide() {
        setSlideEdge(Gravity.BOTTOM);
    }

    public Slide(int slideEdge) {
        setSlideEdge(slideEdge);
    }

    public Slide(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        setSlideEdge(a.getInt(0, Gravity.BOTTOM));
        a.recycle();
    }

    public void captureStartValues(TransitionValues values) { super.captureStartValues(values); }
    public void captureEndValues(TransitionValues values) { super.captureEndValues(values); }

    public void setSlideEdge(int slideEdge) {
        if (slideEdge != Gravity.LEFT && slideEdge != Gravity.TOP && slideEdge != Gravity.RIGHT && slideEdge != Gravity.BOTTOM && slideEdge != Gravity.START && slideEdge != Gravity.END) {
            throw new IllegalArgumentException("Invalid slide direction");
        }
        edge = slideEdge;
        SidePropagation propagation = new SidePropagation();
        propagation.setSide(slideEdge);
        setPropagation(propagation);
    }

    public int getSlideEdge() { return edge; }

    private float away(ViewGroup root, View view, boolean across) {
        int side = Gravity.getAbsoluteGravity(edge, root.getLayoutDirection());
        float x = view.getTranslationX(), y = view.getTranslationY();
        if (across) return side == Gravity.LEFT ? x - root.getWidth() * fraction : side == Gravity.RIGHT ? x + root.getWidth() * fraction : x;
        return side == Gravity.TOP ? y - root.getHeight() * fraction : side == Gravity.BOTTOM ? y + root.getHeight() * fraction : y;
    }

    public Animator onAppear(ViewGroup root, View view, TransitionValues start, TransitionValues end) {
        return end == null ? null : Moves.shift(view, away(root, view, true), away(root, view, false), view.getTranslationX(), view.getTranslationY(), this, SLOWER);
    }

    public Animator onDisappear(ViewGroup root, View view, TransitionValues start, TransitionValues end) {
        return start == null ? null : Moves.shift(view, view.getTranslationX(), view.getTranslationY(), away(root, view, true), away(root, view, false), this, FASTER);
    }

    public void setSlideFraction(float slideFraction) { fraction = slideFraction; }
}
