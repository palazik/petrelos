// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** One value of a resource: its kind and 32 bits. */
public class TypedValue {
    public static final int TYPE_NULL = 0, TYPE_REFERENCE = 1, TYPE_ATTRIBUTE = 2, TYPE_STRING = 3, TYPE_FLOAT = 4,
        TYPE_DIMENSION = 5, TYPE_FRACTION = 6, TYPE_FIRST_INT = 16, TYPE_INT_DEC = 16, TYPE_INT_HEX = 17,
        TYPE_INT_BOOLEAN = 18, TYPE_FIRST_COLOR_INT = 28, TYPE_INT_COLOR_ARGB8 = 28, TYPE_INT_COLOR_RGB8 = 29,
        TYPE_INT_COLOR_ARGB4 = 30, TYPE_INT_COLOR_RGB4 = 31, TYPE_LAST_COLOR_INT = 31, TYPE_LAST_INT = 31;
    public static final int COMPLEX_UNIT_PX = 0, COMPLEX_UNIT_DIP = 1, COMPLEX_UNIT_SP = 2, COMPLEX_UNIT_PT = 3,
        COMPLEX_UNIT_IN = 4, COMPLEX_UNIT_MM = 5, COMPLEX_UNIT_FRACTION = 0, COMPLEX_UNIT_FRACTION_PARENT = 1;
    public static final int DENSITY_DEFAULT = 0, DENSITY_NONE = 0xffff;

    public int type, data, resourceId, density, assetCookie, changingConfigurations, sourceResourceId;
    public CharSequence string;

    /** A number with a point: 24 bits, where the point is (2), and the unit (4). */
    public static float complexToFloat(int complex) {
        float[] scales = {1f / (1 << 8), 1f / (1 << 15), 1f / (1 << 23), 1f / (1L << 31)};
        return (complex & 0xffffff00) * scales[complex >> 4 & 3];
    }

    public static float applyDimension(int unit, float value, DisplayMetrics metrics) {
        switch (unit) {
            case COMPLEX_UNIT_PX: return value;
            case COMPLEX_UNIT_DIP: return value * metrics.density;
            case COMPLEX_UNIT_SP: return value * metrics.scaledDensity;
            case COMPLEX_UNIT_PT: return value * metrics.xdpi / 72;
            case COMPLEX_UNIT_IN: return value * metrics.xdpi;
            case COMPLEX_UNIT_MM: return value * metrics.xdpi / 25.4f;
        }
        return 0;
    }

    public static float complexToDimension(int data, DisplayMetrics metrics) { return applyDimension(data & 15, complexToFloat(data), metrics); }
    public static int complexToDimensionPixelOffset(int data, DisplayMetrics metrics) { return (int) complexToDimension(data, metrics); }

    public static int complexToDimensionPixelSize(int data, DisplayMetrics metrics) {
        float value = complexToFloat(data), size = applyDimension(data & 15, value, metrics);
        int whole = (int) (size + (size < 0 ? -0.5f : 0.5f));
        return whole != 0 || value == 0 ? whole : value > 0 ? 1 : -1;
    }

    public static float complexToFraction(int data, float base, float parent) {
        return complexToFloat(data) * ((data & 15) == COMPLEX_UNIT_FRACTION_PARENT ? parent : base);
    }

    public final float getFloat() { return Float.intBitsToFloat(data); }
    public float getDimension(DisplayMetrics metrics) { return complexToDimension(data, metrics); }
    public float getFraction(float base, float parent) { return complexToFraction(data, base, parent); }
    public int getComplexUnit() { return data & 15; }

    public void setTo(TypedValue other) {
        type = other.type;
        data = other.data;
        resourceId = other.resourceId;
        density = other.density;
        string = other.string;
        assetCookie = other.assetCookie;
        changingConfigurations = other.changingConfigurations;
    }

    public final CharSequence coerceToString() { return type == TYPE_STRING ? string : coerceToString(type, data); }

    public static final String coerceToString(int type, int data) {
        if (type == TYPE_REFERENCE) return "@" + data;
        if (type == TYPE_ATTRIBUTE) return "?" + data;
        if (type == TYPE_FLOAT) return Float.toString(Float.intBitsToFloat(data));
        if (type == TYPE_DIMENSION) return complexToFloat(data) + new String[] {"px", "dip", "sp", "pt", "in", "mm"}[Math.min(5, data & 15)];
        if (type == TYPE_FRACTION) return complexToFloat(data) * 100 + ((data & 15) == 0 ? "%" : "%p");
        if (type == TYPE_INT_HEX) return "0x" + Integer.toHexString(data);
        if (type == TYPE_INT_BOOLEAN) return data != 0 ? "true" : "false";
        if (type >= TYPE_FIRST_COLOR_INT && type <= TYPE_LAST_COLOR_INT) return "#" + Integer.toHexString(data);
        return type >= TYPE_FIRST_INT && type <= TYPE_LAST_INT ? Integer.toString(data) : null;
    }

    public String toString() { return "TypedValue{t=0x" + Integer.toHexString(type) + "/d=0x" + Integer.toHexString(data) + " r=0x" + Integer.toHexString(resourceId) + "}"; }
}
