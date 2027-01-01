// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public final class Insets {
    public static final Insets NONE = new Insets(0, 0, 0, 0);
    public final int left, top, right, bottom;

    public static Insets add(Insets a, Insets b) { return of(a.left + b.left, a.top + b.top, a.right + b.right, a.bottom + b.bottom); }
    public static Insets subtract(Insets a, Insets b) { return of(a.left - b.left, a.top - b.top, a.right - b.right, a.bottom - b.bottom); }
    public static Insets max(Insets a, Insets b) { return of(Math.max(a.left, b.left), Math.max(a.top, b.top), Math.max(a.right, b.right), Math.max(a.bottom, b.bottom)); }
    public static Insets min(Insets a, Insets b) { return of(Math.min(a.left, b.left), Math.min(a.top, b.top), Math.min(a.right, b.right), Math.min(a.bottom, b.bottom)); }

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
