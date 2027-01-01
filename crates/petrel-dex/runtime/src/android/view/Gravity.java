// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;

public class Gravity {
    public static final int NO_GRAVITY = 0, AXIS_SPECIFIED = 1, AXIS_PULL_BEFORE = 2, AXIS_PULL_AFTER = 4, AXIS_CLIP = 8,
        AXIS_X_SHIFT = 0, AXIS_Y_SHIFT = 4, TOP = 48, BOTTOM = 80, LEFT = 3, RIGHT = 5, CENTER_VERTICAL = 16,
        FILL_VERTICAL = 112, CENTER_HORIZONTAL = 1, FILL_HORIZONTAL = 7, CENTER = 17, FILL = 119, CLIP_VERTICAL = 128,
        CLIP_HORIZONTAL = 8, RELATIVE_LAYOUT_DIRECTION = 8388608, HORIZONTAL_GRAVITY_MASK = 7, VERTICAL_GRAVITY_MASK = 112,
        DISPLAY_CLIP_VERTICAL = 268435456, DISPLAY_CLIP_HORIZONTAL = 16777216, START = 8388611, END = 8388613,
        RELATIVE_HORIZONTAL_GRAVITY_MASK = 8388615;

    public static void apply(int gravity, int width, int height, Rect in, Rect out) { apply(gravity, width, height, in, 0, 0, out); }
    public static void apply(int gravity, int width, int height, Rect in, Rect out, int direction) { apply(gravity, width, height, in, 0, 0, out); }
    public static void apply(int gravity, int width, int height, Rect in, int x, int y, Rect out, int direction) { apply(gravity, width, height, in, x, y, out); }

    public static void apply(int gravity, int width, int height, Rect in, int x, int y, Rect out) {
        int across = gravity >> AXIS_X_SHIFT, along = gravity >> AXIS_Y_SHIFT;
        boolean before = (across & AXIS_PULL_BEFORE) != 0, after = (across & AXIS_PULL_AFTER) != 0;
        if (before && after) {
            out.left = in.left + x;
            out.right = in.right - x;
        } else {
            out.left = before ? in.left + x : after ? in.right - width - x : in.left + (in.right - in.left - width) / 2 + x;
            out.right = out.left + width;
            if ((across & AXIS_CLIP) != 0) {
                out.left = Math.max(out.left, in.left);
                out.right = Math.min(out.right, in.right);
            }
        }
        before = (along & AXIS_PULL_BEFORE) != 0;
        after = (along & AXIS_PULL_AFTER) != 0;
        if (before && after) {
            out.top = in.top + y;
            out.bottom = in.bottom - y;
        } else {
            out.top = before ? in.top + y : after ? in.bottom - height - y : in.top + (in.bottom - in.top - height) / 2 + y;
            out.bottom = out.top + height;
            if ((along & AXIS_CLIP) != 0) {
                out.top = Math.max(out.top, in.top);
                out.bottom = Math.min(out.bottom, in.bottom);
            }
        }
    }

    public static void applyDisplay(int gravity, Rect screen, Rect out) {
        out.offset(Math.max(0, screen.left - out.left) - Math.max(0, out.right - screen.right), Math.max(0, screen.top - out.top) - Math.max(0, out.bottom - screen.bottom));
    }

    public static void applyDisplay(int gravity, Rect screen, Rect out, int direction) { applyDisplay(gravity, screen, out); }
    public static boolean isVertical(int gravity) { return gravity > 0 && (gravity & VERTICAL_GRAVITY_MASK) != 0; }
    public static boolean isHorizontal(int gravity) { return gravity > 0 && (gravity & RELATIVE_HORIZONTAL_GRAVITY_MASK) != 0; }
    /** What begins at the start begins at the left here. */
    public static int getAbsoluteGravity(int gravity, int direction) { return gravity & ~RELATIVE_LAYOUT_DIRECTION; }
}
