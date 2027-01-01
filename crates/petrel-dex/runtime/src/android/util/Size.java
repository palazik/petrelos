// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public final class Size {
    private final int width, height;

    public Size(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean equals(Object other) { return other instanceof Size && ((Size) other).width == width && ((Size) other).height == height; }
    public int hashCode() { return height ^ (width << 16 | width >>> 16); }
    public String toString() { return width + "x" + height; }
}
