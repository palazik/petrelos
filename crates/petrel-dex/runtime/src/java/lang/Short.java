// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Short extends Number implements Comparable<Short> {
    public static final Class<Short> TYPE = (Class<Short>) Class.primitive("S");
    public static final short MIN_VALUE = -32768;
    public static final short MAX_VALUE = 32767;
    public static final int SIZE = 16;
    public static final int BYTES = SIZE / 8;

    private final short value;

    public Short(short value) {
        this.value = value;
    }

    public static Short valueOf(short value) { return new Short(value); }
    public static Short valueOf(String text) { return new Short(parseShort(text)); }

    public int intValue() { return (int) value; }
    public long longValue() { return (long) value; }
    public float floatValue() { return (float) value; }
    public double doubleValue() { return (double) value; }
    public byte byteValue() { return (byte) value; }
    public short shortValue() { return (short) value; }

    public static String toString(short value) { return Integer.toString(value); }
    public String toString() { return Integer.toString(value); }
    public int hashCode() { return value; }
    public static int hashCode(short value) { return value; }
    public int compareTo(Short other) { return value - other.value; }
    public static int compare(short a, short b) { return a - b; }
    public static int toUnsignedInt(short value) { return value & (1 << SIZE) - 1; }
    public static long toUnsignedLong(short value) { return value & (1 << SIZE) - 1; }

    public boolean equals(Object other) {
        return other instanceof Short && ((Short) other).value == value;
    }

    public static short parseShort(String text) {
        return parseShort(text, 10);
    }

    public static short parseShort(String text, int radix) {
        int value = Integer.parseInt(text, radix);
        if (value != (short) value) throw new NumberFormatException("Value out of range: " + text);
        return (short) value;
    }

    public static short reverseBytes(short value) {
        return (short) (value << 8 | value >>> 8 & 0xff);
    }
    public static Short valueOf(String text, int radix) { return valueOf(parseShort(text, radix)); }

    public static Short decode(String text) {
        int value = Integer.decode(text);
        if (value < MIN_VALUE || value > MAX_VALUE) throw new NumberFormatException("Value " + value + " out of range from input " + text);
        return (short) value;
    }

    @Deprecated public Short(String text) { this(parseShort(text, 10)); }
    public static int compareUnsigned(short a, short b) { return (a & 0xffff) - (b & 0xffff); }
}
