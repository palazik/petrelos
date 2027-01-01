// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.Arrays;

/** For views that come and go. */
public abstract class Visibility extends Transition {
    public static final int MODE_IN = 1, MODE_OUT = 2;
    static final String SHOWN = "petrel:visibility", PARENT = "petrel:parent", PLACE = "petrel:place";
    private static final int[] LOOK = {android.R.attr.transitionVisibilityMode};
    private static final String[] KEYS = {SHOWN, PARENT};

    private int mode = MODE_IN | MODE_OUT;

    public Visibility() {}

    public Visibility(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        int set = a.getInt(0, 0);
        a.recycle();
        if (set != 0) setMode(set);
    }

    public void setSuppressLayout(boolean suppress) {}

    public void setMode(int mode) {
        if ((mode & ~(MODE_IN | MODE_OUT)) != 0) throw new IllegalArgumentException("Only MODE_IN and MODE_OUT flags are allowed");
        this.mode = mode;
    }

    public int getMode() { return mode; }
    public String[] getTransitionProperties() { return KEYS; }

    private static void take(TransitionValues values) {
        int[] place = new int[2];
        values.view.getLocationOnScreen(place);
        values.values.put(SHOWN, values.view.getVisibility());
        values.values.put(PARENT, values.view.getParent());
        values.values.put(PLACE, place);
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }

    private static boolean seen(TransitionValues values) {
        return values != null && values.values.get(PARENT) != null && Integer.valueOf(View.VISIBLE).equals(values.values.get(SHOWN));
    }

    public boolean isVisible(TransitionValues values) { return seen(values); }

    /** The parent comes or goes too, and takes the view with it. */
    private boolean withParent(TransitionValues values) {
        Object parent = values.values.get(PARENT);
        if (!(parent instanceof View)) return false;
        TransitionValues start = getTransitionValues((View) parent, true), end = getTransitionValues((View) parent, false);
        return (start != null || end != null) && seen(start) != seen(end);
    }

    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        if (seen(start) == seen(end)) return null;
        int before = start == null ? -1 : (Integer) start.values.get(SHOWN), after = end == null ? -1 : (Integer) end.values.get(SHOWN);
        return seen(end) ? onAppear(root, start, before, end, after) : onDisappear(root, start, before, end, after);
    }

    public Animator onAppear(ViewGroup root, TransitionValues start, int startVisibility, TransitionValues end, int endVisibility) {
        return (mode & MODE_IN) == 0 || end == null || withParent(end) ? null : onAppear(root, end.view, start, end);
    }

    public Animator onAppear(ViewGroup root, View view, TransitionValues start, TransitionValues end) { return null; }

    public Animator onDisappear(ViewGroup root, TransitionValues start, int startVisibility, TransitionValues end, int endVisibility) {
        if ((mode & MODE_OUT) == 0 || start == null || withParent(start)) return null;
        View view = start.view;
        int[] place = (int[]) start.values.get(PLACE), origin = new int[2];
        root.getLocationOnScreen(origin);
        Ghost ghost = new Ghost(view);
        int x = place[0] - origin[0], y = place[1] - origin[1];
        ghost.measure(View.MeasureSpec.makeMeasureSpec(view.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(view.getHeight(), View.MeasureSpec.EXACTLY));
        ghost.layout(x, y, x + view.getWidth(), y + view.getHeight());
        root.getOverlay().add(ghost);
        Animator out = onDisappear(root, ghost, start, end);
        if (out == null) {
            root.getOverlay().remove(ghost);
            return null;
        }
        // Also when the animation is never started, the transition ends.
        addListener(new TransitionListenerAdapter() {
            public void onTransitionEnd(Transition transition) {
                root.getOverlay().remove(ghost);
                transition.removeListener(this);
            }
        });
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { root.getOverlay().remove(ghost); }
        });
        return out;
    }

    public Animator onDisappear(ViewGroup root, View view, TransitionValues start, TransitionValues end) { return null; }

    public boolean isTransitionRequired(TransitionValues start, TransitionValues end) {
        if (start == null && end == null) return false;
        if (start != null && end != null && start.values.containsKey(SHOWN) != end.values.containsKey(SHOWN)) return false;
        return seen(start) != seen(end);
    }
}
