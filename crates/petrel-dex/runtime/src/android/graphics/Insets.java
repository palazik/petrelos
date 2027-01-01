// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public final class Insets {
    public static final Insets NONE = new Insets(0, 0, 0, 0);
    public final int left, top, right, bottom;

    private Insets(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public static Insets of(int left, int top, int right, int bottom) { return new Insets(left, top, right, bottom); }
    public static Insets of(Rect r) { return of(r.left, r.top, r.right, r.bottom); }

    public boolean equals(Object other) {
        if (!(other instanceof Insets)) return false;
        Insets one = (Insets) other;
        return one.left == left && one.top == top && one.right == right && one.bottom == bottom;
    }

    public int hashCode() { return ((left * 31 + top) * 31 + right) * 31 + bottom; }
}
