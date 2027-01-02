// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Float extends Number implements Comparable<Float> {
    public static final Class<Float> TYPE = (Class<Float>) Class.primitive("F");
    public static final float POSITIVE_INFINITY = 1.0f / 0.0f;
    public static final float NEGATIVE_INFINITY = -1.0f / 0.0f;
    public static final float NaN = 0.0f / 0.0f;
    public static final float MAX_VALUE = 0x1.fffffeP+127f;
    public static final float MIN_NORMAL = 0x1.0p-126f;
    public static final float MIN_VALUE = 0x0.000002P-126f;
    public static final int MAX_EXPONENT = 127;
    public static final int MIN_EXPONENT = -126;
    public static final int SIZE = 32;
    public static final int BYTES = 4;

    private final float value;

    public Float(float value) {
        this.value = value;
    }

    public Float(double value) {
        this((float) value);
    }

    public static native String toString(float value);
    public static native float parseFloat(String text);
    public static native int floatToRawIntBits(float value);
    public static native float intBitsToFloat(int bits);

    public static Float valueOf(float value) { return new Float(value); }
    public static Float valueOf(String text) { return new Float(parseFloat(text)); }

    public int intValue() { return (int) value; }
    public long longValue() { return (long) value; }
    public float floatValue() { return (float) value; }
    public double doubleValue() { return (double) value; }
    public byte byteValue() { return (byte) value; }
    public short shortValue() { return (short) value; }

    public String toString() { return toString(value); }
    public int hashCode() { return floatToIntBits(value); }
    public static int hashCode(float value) { return floatToIntBits(value); }
    public int compareTo(Float other) { return compare(value, other.value); }
    public boolean isNaN() { return value != value; }
    public boolean isInfinite() { return isInfinite(value); }
    public static boolean isNaN(float value) { return value != value; }
    public static boolean isFinite(float value) { return Math.abs(value) <= MAX_VALUE; }
    public static float sum(float a, float b) { return a + b; }
    public static float max(float a, float b) { return Math.max(a, b); }
    public static float min(float a, float b) { return Math.min(a, b); }

    public static boolean isInfinite(float value) {
        return value == POSITIVE_INFINITY || value == NEGATIVE_INFINITY;
    }

    public static int floatToIntBits(float value) {
        return value != value ? 0x7fc00000 : floatToRawIntBits(value);
    }

    public boolean equals(Object other) {
        return other instanceof Float && floatToIntBits(((Float) other).value) == floatToIntBits(value);
    }

    public static int compare(float a, float b) {
        if (a < b) return -1;
        if (a > b) return 1;
        return Integer.compare(floatToIntBits(a), floatToIntBits(b));
    }
    public static String toHexString(float value) {
        if (abs(value) >= MIN_NORMAL || value == 0 || value != value || value - value != 0) return Double.toHexString(value);
        // So small that a float writes it in another way than a double.
        return Double.toHexString(Math.scalb((double) value, Double.MIN_EXPONENT - MIN_EXPONENT)).replaceFirst("p-1022$", "p-126");
    }

    private static float abs(float value) { return Math.abs(value); }
    @Deprecated public Float(String text) { this(parseFloat(text)); }
    public static float float16ToFloat(short bits) {
        int sign = bits & 0x8000, size = bits >> 10 & 31, rest = bits & 1023;
        if (size == 31) return intBitsToFloat(sign << 16 | 0x7f800000 | rest << 13);
        float value = size == 0 ? rest * 0x1p-24f : (1024 + rest) * (float) Math.pow(2, size - 25);
        return sign == 0 ? value : -value;
    }

    public static short floatToFloat16(float value) {
        int sign = floatToRawIntBits(value) >> 16 & 0x8000;
        if (value != value) return (short) (sign | 0x7c00 | 512 | (floatToRawIntBits(value) & 0x7fffff) >> 13);
        double size = Math.abs((double) value);
        if (size >= 65520) return (short) (sign | 0x7c00);
        if (size < 0x1p-14) return (short) (sign | (int) Math.rint(size * 0x1p24));
        int power = Math.getExponent(size);
        return (short) (sign | (power + 15 << 10) + (int) Math.rint((size / Math.pow(2, power) - 1) * 1024));
    }
}
