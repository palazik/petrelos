// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Byte extends Number implements Comparable<Byte> {
    public static final Class<Byte> TYPE = (Class<Byte>) Class.primitive("B");
    public static final byte MIN_VALUE = -128;
    public static final byte MAX_VALUE = 127;
    public static final int SIZE = 8;
    public static final int BYTES = SIZE / 8;

    private final byte value;

    public Byte(byte value) {
        this.value = value;
    }

    public static Byte valueOf(byte value) { return new Byte(value); }
    public static Byte valueOf(String text) { return new Byte(parseByte(text)); }

    public int intValue() { return (int) value; }
    public long longValue() { return (long) value; }
    public float floatValue() { return (float) value; }
    public double doubleValue() { return (double) value; }
    public byte byteValue() { return (byte) value; }
    public short shortValue() { return (short) value; }

    public static String toString(byte value) { return Integer.toString(value); }
    public String toString() { return Integer.toString(value); }
    public int hashCode() { return value; }
    public static int hashCode(byte value) { return value; }
    public int compareTo(Byte other) { return value - other.value; }
    public static int compare(byte a, byte b) { return a - b; }
    public static int toUnsignedInt(byte value) { return value & (1 << SIZE) - 1; }
    public static long toUnsignedLong(byte value) { return value & (1 << SIZE) - 1; }

    public boolean equals(Object other) {
        return other instanceof Byte && ((Byte) other).value == value;
    }

    public static byte parseByte(String text) {
        return parseByte(text, 10);
    }

    public static byte parseByte(String text, int radix) {
        int value = Integer.parseInt(text, radix);
        if (value != (byte) value) throw new NumberFormatException("Value out of range: " + text);
        return (byte) value;
    }
    public static Byte valueOf(String text, int radix) { return valueOf(parseByte(text, radix)); }

    public static Byte decode(String text) {
        int value = Integer.decode(text);
        if (value < MIN_VALUE || value > MAX_VALUE) throw new NumberFormatException("Value " + value + " out of range from input " + text);
        return (byte) value;
    }

    @Deprecated public Byte(String text) { this(parseByte(text, 10)); }
    public static int compareUnsigned(byte a, byte b) { return (a & 255) - (b & 255); }
}
