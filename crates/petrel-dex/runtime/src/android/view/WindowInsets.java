// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Insets;
import android.graphics.Rect;
import java.util.Collections;
import java.util.List;

/** What covers the edges of a window. An app on PetrelOS has its part of the screen for itself, and only the keyboard comes into it. */
public final class WindowInsets {
    public static final WindowInsets CONSUMED = new WindowInsets(0, 0, 0, 0, true);

    public static final class Side {
        public static final int LEFT = 1, TOP = 2, RIGHT = 4, BOTTOM = 8;
        private Side() {}
        public static int all() { return 15; }
    }

    public static final class Type {
        private Type() {}
        public static int statusBars() { return 1; }
        public static int navigationBars() { return 2; }
        public static int captionBar() { return 4; }
        public static int ime() { return 8; }
        public static int systemGestures() { return 16; }
        public static int mandatorySystemGestures() { return 32; }
        public static int tappableElement() { return 64; }
        public static int displayCutout() { return 128; }
        public static int systemOverlays() { return 512; }
        public static int systemBars() { return 7; }
    }

    public static final class Builder {
        private Insets bars = Insets.NONE;

        public Builder() {}
        public Builder(WindowInsets other) { bars = other.getSystemWindowInsets(); }
        public Builder setSystemWindowInsets(Insets insets) { bars = insets; return this; }
        public Builder setInsets(int types, Insets insets) { if ((types & 15) != 0) bars = insets; return this; }
        public Builder setInsetsIgnoringVisibility(int types, Insets insets) { return this; }
        public Builder setVisible(int types, boolean on) { return this; }
        public Builder setStableInsets(Insets insets) { return this; }
        public Builder setSystemGestureInsets(Insets insets) { return this; }
        public Builder setMandatorySystemGestureInsets(Insets insets) { return this; }
        public Builder setTappableElementInsets(Insets insets) { return this; }
        public Builder setDisplayCutout(DisplayCutout cutout) { return this; }
        public WindowInsets build() { return new WindowInsets(bars.left, bars.top, bars.right, bars.bottom, false); }
    }

    private final int left, top, right, bottom;
    private final boolean consumed;

    public WindowInsets(int left, int top, int right, int bottom, boolean consumed) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        this.consumed = consumed;
    }

    public WindowInsets(WindowInsets other) { this(other.left, other.top, other.right, other.bottom, other.consumed); }
    public int getSystemWindowInsetLeft() { return left; }
    public int getSystemWindowInsetTop() { return top; }
    public int getSystemWindowInsetRight() { return right; }
    public int getSystemWindowInsetBottom() { return bottom; }
    public Insets getSystemWindowInsets() { return Insets.of(left, top, right, bottom); }
    public boolean hasSystemWindowInsets() { return (left | top | right | bottom) != 0; }
    public boolean hasInsets() { return hasSystemWindowInsets(); }
    public int getStableInsetLeft() { return 0; }
    public int getStableInsetTop() { return 0; }
    public int getStableInsetRight() { return 0; }
    public int getStableInsetBottom() { return 0; }
    public boolean hasStableInsets() { return false; }
    public Insets getStableInsets() { return Insets.NONE; }
    public Insets getSystemGestureInsets() { return Insets.NONE; }
    public Insets getMandatorySystemGestureInsets() { return Insets.NONE; }
    public Insets getTappableElementInsets() { return Insets.NONE; }
    public Insets getInsets(int types) { return (types & Type.ime()) != 0 ? getSystemWindowInsets() : (types & Type.systemBars()) != 0 && bottom == 0 ? getSystemWindowInsets() : Insets.NONE; }
    public Insets getInsetsIgnoringVisibility(int types) { return Insets.NONE; }
    public boolean isVisible(int types) { return (types & Type.ime()) != 0 && bottom > 0; }
    public boolean isRound() { return false; }
    public boolean isConsumed() { return consumed; }
    public DisplayCutout getDisplayCutout() { return null; }
    public RoundedCorner getRoundedCorner(int position) { return null; }
    public WindowInsets consumeDisplayCutout() { return this; }
    public WindowInsets consumeSystemWindowInsets() { return CONSUMED; }
    public WindowInsets consumeStableInsets() { return this; }
    public WindowInsets replaceSystemWindowInsets(int left, int top, int right, int bottom) { return new WindowInsets(left, top, right, bottom, consumed); }
    public WindowInsets replaceSystemWindowInsets(Rect area) { return replaceSystemWindowInsets(area.left, area.top, area.right, area.bottom); }
    public WindowInsets inset(Insets by) { return inset(by.left, by.top, by.right, by.bottom); }
    public WindowInsets inset(int l, int t, int r, int b) { return new WindowInsets(Math.max(0, left - l), Math.max(0, top - t), Math.max(0, right - r), Math.max(0, bottom - b), consumed); }
    public boolean equals(Object other) {
        if (!(other instanceof WindowInsets)) return false;
        WindowInsets one = (WindowInsets) other;
        return one.left == left && one.top == top && one.right == right && one.bottom == bottom && one.consumed == consumed;
    }
    public int hashCode() { return left * 31 * 31 * 31 + top * 31 * 31 + right * 31 + bottom; }
    public String toString() { return "WindowInsets{systemWindowInsets=" + getSystemWindowInsets() + "}"; }
    List<Rect> none() { return Collections.emptyList(); }

    public List<Rect> getBoundingRects(int types) { return Collections.emptyList(); }
    public List<Rect> getBoundingRectsIgnoringVisibility(int types) { return Collections.emptyList(); }
}
