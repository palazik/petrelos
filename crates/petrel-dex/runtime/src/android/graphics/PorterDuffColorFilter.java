// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class PorterDuffColorFilter extends ColorFilter {
    final int color;
    final PorterDuff.Mode mode;

    public PorterDuffColorFilter(int color, PorterDuff.Mode mode) {
        this.color = color;
        this.mode = mode;
    }

    public boolean equals(Object other) {
        return other instanceof PorterDuffColorFilter && ((PorterDuffColorFilter) other).color == color && ((PorterDuffColorFilter) other).mode == mode;
    }

    public int hashCode() { return color * 31 + mode.hashCode(); }
}
