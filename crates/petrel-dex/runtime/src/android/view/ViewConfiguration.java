// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;

public class ViewConfiguration {
    private static final ViewConfiguration ONE = new ViewConfiguration();
    private final float unit = petrel.Host.density();
    private final int touchSlop = Math.round(8 * unit), pagingSlop = 2 * touchSlop, slow = Math.round(50 * unit), fast = Math.round(8000 * unit);

    public ViewConfiguration() {}
    public static ViewConfiguration get(Context context) { return ONE; }
    public static int getScrollBarSize() { return 4; }
    public static int getScrollBarFadeDuration() { return 250; }
    public static int getScrollDefaultDelay() { return 300; }
    public static int getFadingEdgeLength() { return 12; }
    public static int getPressedStateDuration() { return 64; }
    public static int getLongPressTimeout() { return 400; }
    public static int getMultiPressTimeout() { return 300; }
    public static int getKeyRepeatTimeout() { return 400; }
    public static int getKeyRepeatDelay() { return 50; }
    public static int getTapTimeout() { return 100; }
    public static int getJumpTapTimeout() { return 500; }
    public static int getDoubleTapTimeout() { return 300; }
    public static int getEdgeSlop() { return 12; }
    public static int getTouchSlop() { return 8; }
    public static int getWindowTouchSlop() { return 16; }
    public static int getMinimumFlingVelocity() { return 50; }
    public static int getMaximumFlingVelocity() { return 8000; }
    public static int getMaximumDrawingCacheSize() { return 1 << 24; }
    public static long getZoomControlsTimeout() { return 3000; }
    public static long getGlobalActionKeyTimeout() { return 500; }
    public static long getDefaultActionModeHideDuration() { return 2000; }
    public static float getScrollFriction() { return 0.015f; }
    public static float getAmbiguousGestureMultiplier() { return 2; }
    public int getScaledScrollBarSize() { return Math.round(4 * unit); }
    public int getScaledFadingEdgeLength() { return Math.round(12 * unit); }
    public int getScaledEdgeSlop() { return Math.round(12 * unit); }
    public int getScaledTouchSlop() { return touchSlop; }
    public int getScaledHandwritingSlop() { return Math.round(2 * unit); }
    public int getScaledHandwritingGestureLineMargin() { return Math.round(16 * unit); }
    public int getScaledHoverSlop() { return touchSlop / 2; }
    public int getScaledPagingTouchSlop() { return pagingSlop; }
    public int getScaledDoubleTapSlop() { return Math.round(100 * unit); }
    public int getScaledWindowTouchSlop() { return Math.round(16 * unit); }
    public int getScaledMinimumFlingVelocity() { return slow; }
    public int getScaledMaximumFlingVelocity() { return fast; }
    public int getScaledMinimumFlingVelocity(int device, int axis, int source) { return slow; }
    public int getScaledMaximumFlingVelocity(int device, int axis, int source) { return fast; }
    public int getScaledMaximumDrawingCacheSize() { return 1 << 24; }
    public int getScaledOverscrollDistance() { return 0; }
    public int getScaledOverflingDistance() { return Math.round(6 * unit); }
    public int getScaledMinimumScalingSpan() { return Math.round(170 * unit); }
    public float getScaledHorizontalScrollFactor() { return 64 * unit; }
    public float getScaledVerticalScrollFactor() { return 64 * unit; }
    public boolean hasPermanentMenuKey() { return false; }
    public boolean shouldShowMenuShortcutsWhenKeyboardPresent() { return false; }
}
