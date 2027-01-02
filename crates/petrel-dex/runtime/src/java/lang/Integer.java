// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Integer extends Number implements Comparable<Integer> {
    public static final Class<Integer> TYPE = (Class<Integer>) Class.primitive("I");
    public static final int MIN_VALUE = 0x80000000;
    public static final int MAX_VALUE = 0x7fffffff;
    public static final int SIZE = 32;
    public static final int BYTES = 4;

    private static final Integer[] SMALL = new Integer[256];

    private final int value;

    public Integer(int value) {
        this.value = value;
    }

    public Integer(String text) {
        this(parseInt(text));
    }

    public static Integer valueOf(int value) {
        if (value < -128 || value > 127) return new Integer(value);
        Integer known = SMALL[value + 128];
        if (known == null) SMALL[value + 128] = known = new Integer(value);
        return known;
    }

    public static Integer valueOf(String text) {
        return valueOf(parseInt(text, 10));
    }

    public static Integer valueOf(String text, int radix) {
        return valueOf(parseInt(text, radix));
    }

    public int intValue() { return (int) value; }
    public long longValue() { return (long) value; }
    public float floatValue() { return (float) value; }
    public double doubleValue() { return (double) value; }
    public byte byteValue() { return (byte) value; }
    public short shortValue() { return (short) value; }

    public static native String toString(int value);

    public String toString() { return toString(value); }
    public int hashCode() { return value; }
    public static int hashCode(int value) { return value; }
    public int compareTo(Integer other) { return compare(value, other.value); }

    public boolean equals(Object other) {
        return other instanceof Integer && ((Integer) other).value == value;
    }

    public static int compare(int a, int b) {
        return a < b ? -1 : a == b ? 0 : 1;
    }

    public static int parseInt(String text) {
        return parseInt(text, 10);
    }

    public static int parseInt(String text, int radix) {
        long value = Long.parseLong(text, radix);
        if (value != (int) value) throw Long.wrong(text);
        return (int) value;
    }

    public static int parseUnsignedInt(String text) {
        return (int) Long.parseLong(text, 10);
    }

    public static int parseUnsignedInt(String text, int radix) {
        return (int) Long.parseLong(text, radix);
    }

    public static Integer decode(String text) {
        return valueOf((int) Long.decode(text).longValue());
    }

    public static Integer getInteger(String name) { return getInteger(name, null); }
    public static Integer getInteger(String name, int or) { return getInteger(name, Integer.valueOf(or)); }
    public static Integer getInteger(String name, Integer or) {
        Long value = Long.getLong(name, (Long) null);
        return value == null ? or : valueOf(value.intValue());
    }

    public static String toString(int value, int radix) { return Long.toString(value, radix); }
    public static String toHexString(int value) { return Long.power(value & 0xffffffffL, 4); }
    public static String toOctalString(int value) { return Long.power(value & 0xffffffffL, 3); }
    public static String toBinaryString(int value) { return Long.power(value & 0xffffffffL, 1); }
    public static String toUnsignedString(int value) { return Long.toString(value & 0xffffffffL); }
    public static long toUnsignedLong(int value) { return value & 0xffffffffL; }
    public static int compareUnsigned(int a, int b) { return compare(a + MIN_VALUE, b + MIN_VALUE); }

    public static int divideUnsigned(int a, int b) {
        return (int) ((a & 0xffffffffL) / (b & 0xffffffffL));
    }

    public static int remainderUnsigned(int a, int b) {
        return (int) ((a & 0xffffffffL) % (b & 0xffffffffL));
    }

    public static int sum(int a, int b) { return a + b; }
    public static int max(int a, int b) { return Math.max(a, b); }
    public static int min(int a, int b) { return Math.min(a, b); }
    public static int signum(int value) { return value >> 31 | -value >>> 31; }
    public static int rotateLeft(int value, int by) { return value << by | value >>> -by; }
    public static int rotateRight(int value, int by) { return value >>> by | value << -by; }

    public static int bitCount(int v) {
        v = v - (v >>> 1 & 0x55555555);
        v = (v & 0x33333333) + (v >>> 2 & 0x33333333);
        return (v + (v >>> 4) & 0x0f0f0f0f) * 0x01010101 >>> 24;
    }

    public static int highestOneBit(int value) {
        return value == 0 ? 0 : MIN_VALUE >>> numberOfLeadingZeros(value);
    }

    public static int lowestOneBit(int value) {
        return value & -value;
    }

    public static int numberOfLeadingZeros(int value) {
        if (value <= 0) return value == 0 ? 32 : 0;
        int count = 31;
        for (int step = 16; step > 0; step >>= 1) {
            if (value >= 1 << step) {
                count -= step;
                value >>>= step;
            }
        }
        return count;
    }

    public static int numberOfTrailingZeros(int value) {
        return value == 0 ? 32 : 31 - numberOfLeadingZeros(value & -value);
    }

    public static int reverseBytes(int v) {
        return v << 24 | (v & 0xff00) << 8 | v >>> 8 & 0xff00 | v >>> 24;
    }

    public static int reverse(int v) {
        v = (v & 0x55555555) << 1 | v >>> 1 & 0x55555555;
        v = (v & 0x33333333) << 2 | v >>> 2 & 0x33333333;
        v = (v & 0x0f0f0f0f) << 4 | v >>> 4 & 0x0f0f0f0f;
        return reverseBytes(v);
    }
    public static String toUnsignedString(int value, int radix) { return Long.toString(value & 0xffffffffL, radix); }

    public static int parseInt(CharSequence text, int from, int to, int radix) {
        java.util.Objects.checkFromToIndex(from, to, text.length());
        return parseInt(text.subSequence(from, to).toString(), radix);
    }

    public static int parseUnsignedInt(CharSequence text, int from, int to, int radix) {
        java.util.Objects.checkFromToIndex(from, to, text.length());
        return parseUnsignedInt(text.subSequence(from, to).toString(), radix);
    }
}
