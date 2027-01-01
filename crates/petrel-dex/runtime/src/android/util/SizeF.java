// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public final class SizeF {
    private final float width, height;

    public SizeF(float width, float height) {
        this.width = width;
        this.height = height;
    }

    public float getWidth() { return width; }
    public float getHeight() { return height; }
    public boolean equals(Object other) { return other instanceof SizeF && ((SizeF) other).width == width && ((SizeF) other).height == height; }
    public int hashCode() { return Float.floatToIntBits(width) * 31 ^ Float.floatToIntBits(height); }
    public String toString() { return width + "x" + height; }
}
