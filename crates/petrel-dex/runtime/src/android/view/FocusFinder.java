// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;
import java.util.ArrayList;

public class FocusFinder {
    private static final FocusFinder ONE = new FocusFinder();

    private FocusFinder() {}
    public static FocusFinder getInstance() { return ONE; }

    public final View findNextFocus(ViewGroup root, View from, int direction) {
        if (from != null) {
            int id = direction == View.FOCUS_UP ? from.getNextFocusUpId() : direction == View.FOCUS_DOWN ? from.getNextFocusDownId() : direction == View.FOCUS_LEFT ? from.getNextFocusLeftId()
                : direction == View.FOCUS_RIGHT ? from.getNextFocusRightId() : direction == View.FOCUS_FORWARD ? from.getNextFocusForwardId() : View.NO_ID;
            View named = id == View.NO_ID ? null : root.getRootView().findViewById(id);
            if (named != null && named.isFocusable() && named.getVisibility() == View.VISIBLE) return named;
        }
        ArrayList<View> all = new ArrayList<>();
        root.addFocusables(all, direction);
        int at = all.indexOf(from), n = all.size();
        if (n == 0) return null;
        if (direction == View.FOCUS_FORWARD) return all.get((at + 1) % n);
        if (direction == View.FOCUS_BACKWARD) return all.get((Math.max(at, 0) + n - 1) % n);
        if (from == null) return all.get(0);
        Rect area = new Rect();
        from.getDrawingRect(area);
        root.offsetDescendantRectToMyCoords(from, area);
        return nearest(root, all, from, area, direction);
    }

    public View findNextFocusFromRect(ViewGroup root, Rect area, int direction) {
        ArrayList<View> all = new ArrayList<>();
        root.addFocusables(all, direction);
        return nearest(root, all, null, area, direction);
    }

    private static View nearest(ViewGroup root, ArrayList<View> all, View from, Rect area, int direction) {
        View best = null;
        long least = Long.MAX_VALUE;
        Rect one = new Rect();
        for (View view : all) {
            if (view == from || view == root) continue;
            view.getDrawingRect(one);
            root.offsetDescendantRectToMyCoords(view, one);
            int dx = one.centerX() - area.centerX(), dy = one.centerY() - area.centerY();
            int ahead = direction == View.FOCUS_UP ? area.top - one.bottom + 1 : direction == View.FOCUS_DOWN ? one.top - area.bottom + 1
                : direction == View.FOCUS_LEFT ? area.left - one.right + 1 : one.left - area.right + 1;
            if (ahead <= 0) continue;
            long aside = direction == View.FOCUS_UP || direction == View.FOCUS_DOWN ? dx : dy, far = 13L * ahead * ahead + aside * aside;
            if (far < least) {
                least = far;
                best = view;
            }
        }
        return best;
    }

    public View findNearestTouchable(ViewGroup root, int x, int y, int direction, int[] deltas) { return null; }
}
