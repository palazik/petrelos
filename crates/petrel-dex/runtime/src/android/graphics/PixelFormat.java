// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class PixelFormat {
    public static final int UNKNOWN = 0, TRANSLUCENT = -3, TRANSPARENT = -2, OPAQUE = -1, RGBA_8888 = 1, RGBX_8888 = 2, RGB_888 = 3, RGB_565 = 4;

    public static boolean formatHasAlpha(int format) { return format == TRANSLUCENT || format == TRANSPARENT || format == RGBA_8888; }
}
