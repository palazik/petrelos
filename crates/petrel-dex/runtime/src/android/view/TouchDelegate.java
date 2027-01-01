// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;

/** Lets a view be touched in a larger area than it has. */
public class TouchDelegate {
    public static final int ABOVE = 1, BELOW = 2, TO_LEFT = 4, TO_RIGHT = 8;
    private final Rect area, far;
    private final View view;
    private boolean on;

    public TouchDelegate(Rect area, View view) {
        this.area = area;
        this.view = view;
        int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        far = new Rect(area);
        far.inset(-slop, -slop);
    }

    public boolean onTouchEvent(MotionEvent event) {
        int x = (int) event.getX(), y = (int) event.getY(), action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) on = area.contains(x, y);
        if (!on) return false;
        boolean near = far.contains(x, y);
        float oldX = event.getX(), oldY = event.getY();
        if (near) event.setLocation(view.getWidth() / 2f, view.getHeight() / 2f);
        else event.setLocation(-10000, -10000);
        boolean done = view.dispatchTouchEvent(event);
        event.setLocation(oldX, oldY);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) on = false;
        return done;
    }
}
