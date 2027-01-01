// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/** Those that are nearest to a side go first, or come last. */
public class SidePropagation extends VisibilityPropagation {
    private float speed = 3;
    private int side = Gravity.BOTTOM;

    public void setSide(int side) { this.side = side; }

    public void setPropagationSpeed(float speed) {
        if (speed == 0) throw new IllegalArgumentException("propagationSpeed may not be 0");
        this.speed = speed;
    }

    public long getStartDelay(ViewGroup root, Transition transition, TransitionValues start, TransitionValues end) {
        if (start == null && end == null) return 0;
        boolean leaves = end == null || getViewVisibility(start) == View.VISIBLE;
        TransitionValues values = leaves ? start : end;
        int[] origin = new int[2];
        root.getLocationOnScreen(origin);
        int left = origin[0], top = origin[1], right = left + root.getWidth(), bottom = top + root.getHeight(), x = getViewX(values), y = getViewY(values);
        Rect center = transition.getEpicenter();
        int fromX = center == null ? (left + right) / 2 : center.centerX(), fromY = center == null ? (top + bottom) / 2 : center.centerY();
        int to = Gravity.getAbsoluteGravity(side, root.getLayoutDirection());
        boolean across = to == Gravity.LEFT || to == Gravity.RIGHT;
        int far = across ? (to == Gravity.LEFT ? right - x : x - left) + Math.abs(fromY - y) : (to == Gravity.TOP ? bottom - y : y - top) + Math.abs(fromX - x);
        float most = across ? root.getWidth() : root.getHeight();
        long duration = transition.getDuration() < 0 ? 300 : transition.getDuration();
        return most == 0 ? 0 : Math.round(duration * (leaves ? -1 : 1) / speed * (far / most));
    }
}
