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

    /** The parts as they are in their space, and how opaque the colour is at the end. */
    private final float[] parts;
    private final ColorSpace space;

    public Color() { this(new float[] {0, 0, 0, 1}, srgb()); }

    private Color(float[] parts, ColorSpace space) {
        this.parts = parts;
        this.space = space;
    }

    private static ColorSpace srgb() { return ColorSpace.get(ColorSpace.Named.SRGB); }
    public static Color valueOf(int color) { return new Color(new float[] {red(color) / 255f, green(color) / 255f, blue(color) / 255f, alpha(color) / 255f}, srgb()); }
    public static Color valueOf(long color) { return new Color(new float[] {red(color), green(color), blue(color), alpha(color)}, colorSpace(color)); }
    public static Color valueOf(float r, float g, float b) { return valueOf(r, g, b, 1); }
    public static Color valueOf(float r, float g, float b, float a) { return valueOf(r, g, b, a, srgb()); }

    private static float held(float v, float min, float max) { return v < min ? min : v > max ? max : v; }

    public static Color valueOf(float r, float g, float b, float a, ColorSpace space) {
        if (space.getComponentCount() > 3) throw new IllegalArgumentException("The specified color space must use a color model with at most 3 color components");
        return new Color(new float[] {held(r, space.getMinValue(0), space.getMaxValue(0)), held(g, space.getMinValue(1), space.getMaxValue(1)), held(b, space.getMinValue(2), space.getMaxValue(2)), held(a, 0, 1)}, space);
    }

    public static Color valueOf(float[] parts, ColorSpace space) {
        if (parts.length < space.getComponentCount() + 1) throw new IllegalArgumentException("Received a component array of length " + parts.length + " but the color model requires " + (space.getComponentCount() + 1) + " (including alpha)");
        return new Color(java.util.Arrays.copyOf(parts, space.getComponentCount() + 1), space);
    }

    public ColorSpace getColorSpace() { return space; }
    public ColorSpace.Model getModel() { return space.getModel(); }
    public boolean isWideGamut() { return space.isWideGamut(); }
    public boolean isSrgb() { return space.isSrgb(); }
    public int getComponentCount() { return space.getComponentCount() + 1; }
    public float alpha() { return parts[parts.length - 1]; }
    public float red() { return parts[0]; }
    public float green() { return parts[1]; }
    public float blue() { return parts[2]; }
    public float getComponent(int index) { return parts[index]; }
    public float[] getComponents() { return parts.clone(); }

    public float[] getComponents(float[] out) {
        if (out == null) return getComponents();
        if (out.length < parts.length) throw new IllegalArgumentException("The specified array's length must be at least " + parts.length);
        System.arraycopy(parts, 0, out, 0, parts.length);
        return out;
    }

    public long pack() { return pack(parts[0], parts[1], parts[2], parts[3], space); }

    public int toArgb() {
        if (space.isSrgb()) return argb(parts[3], parts[0], parts[1], parts[2]);
        float[] out = ColorSpace.connect(space).transform(new float[] {parts[0], parts[1], parts[2]});
        return argb(parts[3], out[0], out[1], out[2]);
    }

    public Color convert(ColorSpace to) {
        float[] out = ColorSpace.connect(space, to).transform(new float[] {parts[0], parts[1], parts[2], parts[3]});
        return new Color(out, to);
    }

    public float luminance() {
        if (space.getModel() != ColorSpace.Model.RGB) throw new IllegalArgumentException("The specified color must be encoded in an RGB color space. The supplied color space is " + space.getModel());
        float[] line = ((ColorSpace.Rgb) space).toLinear(red(), green(), blue());
        return held((float) (0.2126 * line[0] + 0.7152 * line[1] + 0.0722 * line[2]), 0, 1);
    }

    // In a long: four bytes as in an int for sRGB, or three halves, ten bits for opacity and six for the space.

    public static ColorSpace colorSpace(long color) { return ColorSpace.get((int) (color & 63)); }
    private static float half(long color, int from) { return android.util.Half.toFloat((short) (color >>> from)); }
    public static float red(long color) { return (color & 63) == 0 ? (color >>> 48 & 255) / 255f : half(color, 48); }
    public static float green(long color) { return (color & 63) == 0 ? (color >>> 40 & 255) / 255f : half(color, 32); }
    public static float blue(long color) { return (color & 63) == 0 ? (color >>> 32 & 255) / 255f : half(color, 16); }
    public static float alpha(long color) { return (color & 63) == 0 ? (color >>> 56) / 255f : (color >>> 6 & 1023) / 1023f; }
    public static boolean isSrgb(long color) { return colorSpace(color).isSrgb(); }
    public static boolean isWideGamut(long color) { return colorSpace(color).isWideGamut(); }
    public static boolean isInColorSpace(long color, ColorSpace space) { return (color & 63) == space.getId(); }
    public static int toArgb(long color) { return (color & 63) == 0 ? (int) (color >>> 32) : valueOf(color).toArgb(); }
    public static long pack(int color) { return (color & 0xffffffffL) << 32; }
    public static long pack(float r, float g, float b) { return pack(r, g, b, 1, srgb()); }
    public static long pack(float r, float g, float b, float a) { return pack(r, g, b, a, srgb()); }

    public static long pack(float r, float g, float b, float a, ColorSpace space) {
        if (space.isSrgb()) return pack(argb(held(a, 0, 1), r, g, b));
        int id = space.getId();
        if (id == ColorSpace.MIN_ID) throw new IllegalArgumentException("Unknown color space, please use a color space returned by ColorSpace.get()");
        if (space.getComponentCount() > 3) throw new IllegalArgumentException("The color space must use a color model with at most 3 components");
        return (bits(r, 0, space) << 48) | (bits(g, 1, space) << 32) | (bits(b, 2, space) << 16) | (long) (held(a, 0, 1) * 1023 + 0.5f) << 6 | id;
    }

    private static long bits(float v, int part, ColorSpace space) { return android.util.Half.toHalf(held(v, space.getMinValue(part), space.getMaxValue(part))) & 0xffffL; }
    public static long convert(int color, ColorSpace to) { return convert(red(color) / 255f, green(color) / 255f, blue(color) / 255f, alpha(color) / 255f, srgb(), to); }
    public static long convert(long color, ColorSpace to) { return convert(red(color), green(color), blue(color), alpha(color), colorSpace(color), to); }
    public static long convert(float r, float g, float b, float a, ColorSpace from, ColorSpace to) { return convert(r, g, b, a, ColorSpace.connect(from, to)); }
    public static long convert(long color, ColorSpace.Connector how) { return convert(red(color), green(color), blue(color), alpha(color), how); }

    public static long convert(float r, float g, float b, float a, ColorSpace.Connector how) {
        float[] out = how.transform(r, g, b);
        return pack(out[0], out[1], out[2], a, how.getDestination());
    }

    public static float luminance(long color) { return valueOf(color).luminance(); }

    public static int alpha(int color) { return color >>> 24; }
    public static int red(int color) { return color >> 16 & 255; }
    public static int green(int color) { return color >> 8 & 255; }
    public static int blue(int color) { return color & 255; }
    public static int rgb(int r, int g, int b) { return argb(255, r, g, b); }
    public static int argb(int a, int r, int g, int b) { return a << 24 | r << 16 | g << 8 | b; }
    public static int rgb(float r, float g, float b) { return argb(1, r, g, b); }
    private static int part(float v) { return v <= 0 ? 0 : v >= 1 ? 255 : (int) (v * 255 + 0.5f); }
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

    public boolean equals(Object other) { return other instanceof Color && java.util.Arrays.equals(((Color) other).parts, parts) && ((Color) other).space.equals(space); }
    public int hashCode() { return 31 * java.util.Arrays.hashCode(parts) + space.hashCode(); }

    public String toString() {
        StringBuilder out = new StringBuilder("Color(");
        for (float part : parts) out.append(part).append(", ");
        return out.append(space.getName()).append(')').toString();
    }
}
