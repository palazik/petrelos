// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import java.util.HashMap;
import java.util.Locale;

public class Color {
    public static final int BLACK = 0xff000000, DKGRAY = 0xff444444, GRAY = 0xff888888, LTGRAY = 0xffcccccc,
        WHITE = 0xffffffff, RED = 0xffff0000, GREEN = 0xff00ff00, BLUE = 0xff0000ff, YELLOW = 0xffffff00,
        CYAN = 0xff00ffff, MAGENTA = 0xffff00ff, TRANSPARENT = 0;

    private static final HashMap<String, Integer> NAMES = new HashMap<>();

    static {
        Object[] all = {"black", BLACK, "darkgray", DKGRAY, "darkgrey", DKGRAY, "gray", GRAY, "grey", GRAY, "lightgray", LTGRAY,
            "lightgrey", LTGRAY, "white", WHITE, "red", RED, "green", GREEN, "blue", BLUE, "yellow", YELLOW, "cyan", CYAN,
            "magenta", MAGENTA, "aqua", CYAN, "fuchsia", MAGENTA, "lime", GREEN, "maroon", 0xff800000, "navy", 0xff000080,
            "olive", 0xff808000, "purple", 0xff800080, "silver", 0xffc0c0c0, "teal", 0xff008080};
        for (int i = 0; i < all.length; i += 2) NAMES.put((String) all[i], (Integer) all[i + 1]);
    }

    private int value;

    public static Color valueOf(int color) {
        Color out = new Color();
        out.value = color;
        return out;
    }

    public static Color valueOf(float r, float g, float b) { return valueOf(argb(1, r, g, b)); }
    public static Color valueOf(float r, float g, float b, float a) { return valueOf(argb(a, r, g, b)); }
    public float alpha() { return alpha(value) / 255f; }
    public float red() { return red(value) / 255f; }
    public float green() { return green(value) / 255f; }
    public float blue() { return blue(value) / 255f; }
    public int toArgb() { return value; }

    public static int alpha(int color) { return color >>> 24; }
    public static int red(int color) { return color >> 16 & 255; }
    public static int green(int color) { return color >> 8 & 255; }
    public static int blue(int color) { return color & 255; }
    public static int rgb(int r, int g, int b) { return argb(255, r, g, b); }
    public static int argb(int a, int r, int g, int b) { return a << 24 | r << 16 | g << 8 | b; }
    public static int rgb(float r, float g, float b) { return argb(1, r, g, b); }
    private static int part(float v) { return (int) (v * 255 + 0.5f); }
    public static int argb(float a, float r, float g, float b) { return argb(part(a), part(r), part(g), part(b)); }

    public static float luminance(int color) {
        return (float) (0.2126 * linear(red(color)) + 0.7152 * linear(green(color)) + 0.0722 * linear(blue(color)));
    }

    private static double linear(int part) {
        double v = part / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    public static int parseColor(String text) {
        if (text.startsWith("#") && (text.length() == 7 || text.length() == 9)) {
            try {
                long color = Long.parseLong(text.substring(1), 16);
                return (int) (text.length() == 7 ? color | 0xff000000L : color);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Unknown color");
            }
        }
        Integer color = NAMES.get(text.toLowerCase(Locale.ROOT));
        if (color == null) throw new IllegalArgumentException("Unknown color");
        return color;
    }

    /** Hue from 0 to 360, and how strong and how bright from 0 to 1. */
    public static void RGBToHSV(int r, int g, int b, float[] out) {
        int most = Math.max(r, Math.max(g, b)), span = most - Math.min(r, Math.min(g, b));
        float hue = 0;
        if (span > 0) {
            if (most == r) hue = (g - b) / (float) span;
            else if (most == g) hue = 2 + (b - r) / (float) span;
            else hue = 4 + (r - g) / (float) span;
            hue *= 60;
            if (hue < 0) hue += 360;
        }
        out[0] = hue;
        out[1] = most == 0 ? 0 : span / (float) most;
        out[2] = most / 255f;
    }

    public static void colorToHSV(int color, float[] out) { RGBToHSV(red(color), green(color), blue(color), out); }
    public static int HSVToColor(float[] hsv) { return HSVToColor(255, hsv); }

    public static int HSVToColor(int alpha, float[] hsv) {
        float s = Math.max(0, Math.min(1, hsv[1])), v = Math.max(0, Math.min(1, hsv[2]));
        float hue = hsv[0] < 0 || hsv[0] >= 360 ? 0 : hsv[0] / 60;
        int sector = (int) hue;
        float rest = hue - sector, p = v * (1 - s), q = v * (1 - s * rest), t = v * (1 - s * (1 - rest));
        float[][] all = {{v, t, p}, {q, v, p}, {p, v, t}, {p, q, v}, {t, p, v}, {v, p, q}};
        float[] rgb = all[sector];
        return argb(alpha, part(rgb[0]), part(rgb[1]), part(rgb[2]));
    }

    public boolean equals(Object other) { return other instanceof Color && ((Color) other).value == value; }
    public int hashCode() { return value; }
}
