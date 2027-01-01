// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.TimeInterpolator;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** All fly away from the epicentre, or come from there. */
public class Explode extends Visibility {
    private static final TimeInterpolator SLOWER = new DecelerateInterpolator(), FASTER = new AccelerateInterpolator();

    public Explode() {
        setPropagation(new CircularPropagation());
    }

    public Explode(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPropagation(new CircularPropagation());
    }

    public void captureStartValues(TransitionValues values) { super.captureStartValues(values); }
    public void captureEndValues(TransitionValues values) { super.captureEndValues(values); }

    /** Far enough to be out of the root from wherever it is. */
    private void away(ViewGroup root, View view, TransitionValues values, float[] out) {
        int[] origin = new int[2], place = (int[]) values.values.get(PLACE);
        root.getLocationOnScreen(origin);
        Rect from = getEpicenter();
        float centerX = from == null ? origin[0] + root.getWidth() / 2f : from.exactCenterX(), centerY = from == null ? origin[1] + root.getHeight() / 2f : from.exactCenterY();
        float x = place[0] + view.getWidth() / 2f - centerX, y = place[1] + view.getHeight() / 2f - centerY;
        if (x == 0 && y == 0) {
            x = (float) Math.random() * 2 - 1;
            y = (float) Math.random() * 2 - 1;
        }
        float length = (float) Math.hypot(x, y), far = (float) Math.hypot(Math.max(centerX - origin[0], origin[0] + root.getWidth() - centerX), Math.max(centerY - origin[1], origin[1] + root.getHeight() - centerY));
        out[0] = view.getTranslationX() + x / length * far;
        out[1] = view.getTranslationY() + y / length * far;
    }

    public Animator onAppear(ViewGroup root, View view, TransitionValues start, TransitionValues end) {
        if (end == null) return null;
        float[] far = new float[2];
        away(root, view, end, far);
        return Moves.shift(view, far[0], far[1], view.getTranslationX(), view.getTranslationY(), this, SLOWER);
    }

    public Animator onDisappear(ViewGroup root, View view, TransitionValues start, TransitionValues end) {
        if (start == null) return null;
        float[] far = new float[2];
        away(root, view, start, far);
        return Moves.shift(view, view.getTranslationX(), view.getTranslationY(), far[0], far[1], this, FASTER);
    }
}
