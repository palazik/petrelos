// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

/** From the epicentre outwards, and back into it. */
public class CircularPropagation extends VisibilityPropagation {
    private float speed = 3;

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
        Rect center = transition.getEpicenter();
        float x = center == null ? origin[0] + root.getWidth() / 2f : center.exactCenterX(), y = center == null ? origin[1] + root.getHeight() / 2f : center.exactCenterY();
        double far = Math.hypot(getViewX(values) - x, getViewY(values) - y), most = Math.hypot(root.getWidth(), root.getHeight());
        long duration = transition.getDuration() < 0 ? 300 : transition.getDuration();
        return most == 0 ? 0 : Math.round(duration * (leaves ? -1 : 1) / speed * (far / most));
    }
}
