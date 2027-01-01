// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.PathMeasure;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** Moves and sizes the views to their new places. */
public class ChangeBounds extends Transition {
    private static final String BOUNDS = "petrel:bounds", CLIP = "petrel:clip", PARENT = "petrel:bounds.parent";
    private static final String[] KEYS = {BOUNDS, CLIP, PARENT};
    private static final int[] LOOK = {android.R.attr.resizeClip};

    private boolean resizeClip;

    public ChangeBounds() {}

    public ChangeBounds(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        setResizeClip(a.getBoolean(0, false));
        a.recycle();
    }

    public String[] getTransitionProperties() { return KEYS; }
    public void setResizeClip(boolean clip) { resizeClip = clip; }
    public boolean getResizeClip() { return resizeClip; }
    @Deprecated
    public void setReparent(boolean reparent) {}

    private void take(TransitionValues values) {
        View view = values.view;
        if (!view.isLaidOut() && view.getWidth() == 0 && view.getHeight() == 0) return;
        values.values.put(BOUNDS, new Rect(view.getLeft(), view.getTop(), view.getRight(), view.getBottom()));
        values.values.put(PARENT, view.getParent());
        if (resizeClip) values.values.put(CLIP, view.getClipBounds());
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }

    private static int mix(float at, int a, int b) { return Math.round(a + (b - a) * at); }

    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        if (start == null || end == null) return null;
        Rect a = (Rect) start.values.get(BOUNDS), b = (Rect) end.values.get(BOUNDS);
        Object parent = end.values.get(PARENT);
        if (a == null || b == null || start.values.get(PARENT) == null || parent == null || a.equals(b)) return null;
        View view = end.view;
        boolean still = a.left == b.left && a.top == b.top, clip = resizeClip && (a.width() != b.width() || a.height() != b.height());
        // What only moves at its lower right corner is measured from there.
        boolean corner = !still && a.right == b.right && a.bottom == b.bottom;
        PathMeasure way = still ? null : new PathMeasure(corner || clip || a.width() == b.width() && a.height() == b.height() ? getPathMotion().getPath(a.left, a.top, b.left, b.top)
            : getPathMotion().getPath(a.exactCenterX(), a.exactCenterY(), b.exactCenterX(), b.exactCenterY()), false);
        boolean center = way != null && !corner && !clip && (a.width() != b.width() || a.height() != b.height());
        // A path that goes nowhere has no place to tell.
        float[] at = {center ? a.exactCenterX() : a.left, center ? a.exactCenterY() : a.top};
        int mostWide = Math.max(a.width(), b.width()), mostHigh = Math.max(a.height(), b.height());
        Rect oldClip = (Rect) start.values.get(CLIP), newClip = (Rect) end.values.get(CLIP), window = new Rect();
        ValueAnimator out = ValueAnimator.ofFloat(0, 1);
        ValueAnimator.AnimatorUpdateListener step = animation -> {
            float f = animation.getAnimatedFraction();
            int left = a.left, top = a.top, wide = mix(f, a.width(), b.width()), high = mix(f, a.height(), b.height());
            if (way != null) {
                way.getPosTan(way.getLength() * f, at, null);
                left = Math.round(center ? at[0] - wide / 2f : at[0]);
                top = Math.round(center ? at[1] - high / 2f : at[1]);
            }
            if (clip) {
                view.setLeftTopRightBottom(left, top, left + mostWide, top + mostHigh);
                window.set(0, 0, wide, high);
                if (oldClip != null && newClip != null) {
                    window.set(mix(f, oldClip.left, newClip.left), mix(f, oldClip.top, newClip.top), mix(f, oldClip.right, newClip.right), mix(f, oldClip.bottom, newClip.bottom));
                }
                view.setClipBounds(window);
            } else {
                view.setLeftTopRightBottom(left, top, corner ? b.right : left + wide, corner ? b.bottom : top + high);
            }
        };
        out.addUpdateListener(step);
        // The first picture already shows the old place.
        view.setLeftTopRightBottom(a.left, a.top, clip ? a.left + mostWide : a.right, clip ? a.top + mostHigh : a.bottom);
        if (clip) view.setClipBounds(oldClip != null ? oldClip : new Rect(0, 0, a.width(), a.height()));
        out.addListener(new AnimatorListenerAdapter() {
            private boolean stopped;

            public void onAnimationCancel(Animator animation) { stopped = true; }

            public void onAnimationEnd(Animator animation) {
                if (clip) view.setClipBounds(newClip);
                if (!stopped) view.setLeftTopRightBottom(b.left, b.top, b.right, b.bottom);
            }
        });
        if (parent instanceof ViewGroup) hold((ViewGroup) parent);
        return out;
    }

    /** A layout during the animation would put the children where they belong too early. */
    private void hold(ViewGroup parent) {
        parent.suppressLayout(true);
        addListener(new TransitionListenerAdapter() {
            public void onTransitionEnd(Transition transition) {
                parent.suppressLayout(false);
                transition.removeListener(this);
            }

            public void onTransitionCancel(Transition transition) { parent.suppressLayout(false); }
            public void onTransitionPause(Transition transition) { parent.suppressLayout(false); }
            public void onTransitionResume(Transition transition) { parent.suppressLayout(true); }
        });
    }
}
