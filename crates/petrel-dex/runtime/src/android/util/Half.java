// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Numbers in two bytes: a sign, five bits of size and ten of detail. */
public final class Half extends Number implements Comparable<Half> {
    public static final int SIZE = 16, MAX_EXPONENT = 15, MIN_EXPONENT = -14;
    public static final short EPSILON = 0x1400, LOWEST_VALUE = (short) 0xfbff, MAX_VALUE = 0x7bff, MIN_NORMAL = 0x0400, MIN_VALUE = 1, NaN = 0x7e00, NEGATIVE_INFINITY = (short) 0xfc00,
        NEGATIVE_ZERO = (short) 0x8000, POSITIVE_INFINITY = 0x7c00, POSITIVE_ZERO = 0;
    private final short bits;

    public Half(short bits) { this.bits = bits; }
    public Half(float value) { bits = toHalf(value); }
    public Half(double value) { bits = toHalf((float) value); }
    public Half(String text) { this(Float.parseFloat(text)); }

    public static short toHalf(float value) {
        int all = Float.floatToRawIntBits(value), sign = all >>> 16 & 0x8000, size = all >>> 23 & 255, detail = all & 0x7fffff;
        if (size == 255) return (short) (sign | (detail != 0 ? 0x7e00 : 0x7c00));
        size -= 112;
        if (size >= 31) return (short) (sign | 0x7c00);
        if (size > 0) return (short) ((sign | size << 10 | detail >> 13) + ((detail & 0x1000) != 0 ? 1 : 0));
        if (size < -10) return (short) sign;
        detail = (detail | 0x800000) >> 1 - size;
        return (short) (sign | detail + 0x1000 >> 13);
    }

    public static float toFloat(short half) {
        int sign = (half & 0x8000) << 16, size = half >>> 10 & 31, detail = half & 0x3ff;
        if (size == 31) return Float.intBitsToFloat(sign | 0x7f800000 | detail << 13);
        if (size != 0) return Float.intBitsToFloat(sign | size + 112 << 23 | detail << 13);
        float small = detail * 5.9604645e-8f;
        return sign != 0 ? -small : small;
    }

    public static Half valueOf(short bits) { return new Half(bits); }
    public static Half valueOf(float value) { return new Half(value); }
    public static Half valueOf(String text) { return new Half(text); }
    public static short parseHalf(String text) { return toHalf(Float.parseFloat(text)); }
    public static int halfToShortBits(short half) { return isNaN(half) ? 0x7e00 : half & 0xffff; }
    public static int halfToRawIntBits(short half) { return half & 0xffff; }
    public static int halfToIntBits(short half) { return halfToShortBits(half); }
    public static short intBitsToHalf(int bits) { return (short) bits; }
    public static boolean isNaN(short half) { return (half & 0x7fff) > 0x7c00; }
    public static boolean isInfinite(short half) { return (half & 0x7fff) == 0x7c00; }
    public static boolean isNormalized(short half) { return (half & 0x7c00) != 0 && (half & 0x7c00) != 0x7c00; }
    public static short abs(short half) { return (short) (half & 0x7fff); }
    public static short min(short a, short b) { return isNaN(a) || isNaN(b) ? NaN : toFloat(a) < toFloat(b) || a == NEGATIVE_ZERO && b == 0 ? a : b; }
    public static short max(short a, short b) { return isNaN(a) || isNaN(b) ? NaN : toFloat(a) > toFloat(b) || b == NEGATIVE_ZERO && a == 0 ? a : b; }
    public static short round(short half) { return (short) (half & 0x8000 | toHalf((float) Math.floor(toFloat(abs(half)) + 0.5))); }
    public static short ceil(short half) { return toHalf((float) Math.ceil(toFloat(half))); }
    public static short floor(short half) { return toHalf((float) Math.floor(toFloat(half))); }
    public static short trunc(short half) { return toFloat(half) < 0 ? ceil(half) : floor(half); }
    public static int getSign(short half) { return (half & 0x8000) == 0 ? 1 : -1; }
    public static int getExponent(short half) { return (half >>> 10 & 31) - 15; }
    public static int getSignificand(short half) { return half & 0x3ff; }
    public static boolean equals(short a, short b) { return !isNaN(a) && !isNaN(b) && toFloat(a) == toFloat(b); }
    public static boolean less(short a, short b) { return toFloat(a) < toFloat(b); }
    public static boolean lessEquals(short a, short b) { return toFloat(a) <= toFloat(b); }
    public static boolean greater(short a, short b) { return toFloat(a) > toFloat(b); }
    public static boolean greaterEquals(short a, short b) { return toFloat(a) >= toFloat(b); }
    public static int compare(short a, short b) { return Float.compare(toFloat(a), toFloat(b)); }
    public static int hashCode(short half) { return halfToShortBits(half); }
    public static String toString(short half) { return Float.toString(toFloat(half)); }
    public boolean isNaN() { return isNaN(bits); }
    public byte byteValue() { return (byte) floatValue(); }
    public short shortValue() { return (short) floatValue(); }
    public int intValue() { return (int) floatValue(); }
    public long longValue() { return (long) floatValue(); }
    public float floatValue() { return toFloat(bits); }
    public double doubleValue() { return toFloat(bits); }
    public short halfValue() { return bits; }
    public int hashCode() { return hashCode(bits); }
    public boolean equals(Object other) { return other instanceof Half && halfToShortBits(((Half) other).bits) == halfToShortBits(bits); }
    public int compareTo(Half other) { return compare(bits, other.bits); }
    public String toString() { return toString(bits); }
}
