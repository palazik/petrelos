// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Long extends Number implements Comparable<Long> {
    public static final Class<Long> TYPE = (Class<Long>) Class.primitive("J");
    public static final long MIN_VALUE = 0x8000000000000000L;
    public static final long MAX_VALUE = 0x7fffffffffffffffL;
    public static final int SIZE = 64;
    public static final int BYTES = 8;

    private final long value;

    public Long(long value) {
        this.value = value;
    }

    public Long(String text) {
        this(parseLong(text));
    }

    public static Long valueOf(long value) {
        return new Long(value);
    }

    public static Long valueOf(String text) {
        return new Long(parseLong(text, 10));
    }

    public static Long valueOf(String text, int radix) {
        return new Long(parseLong(text, radix));
    }

    public int intValue() { return (int) value; }
    public long longValue() { return (long) value; }
    public float floatValue() { return (float) value; }
    public double doubleValue() { return (double) value; }
    public byte byteValue() { return (byte) value; }
    public short shortValue() { return (short) value; }

    public static native String toString(long value);

    public String toString() { return toString(value); }
    public int hashCode() { return hashCode(value); }
    public static int hashCode(long value) { return (int) (value ^ value >>> 32); }
    public int compareTo(Long other) { return compare(value, other.value); }

    public boolean equals(Object other) {
        return other instanceof Long && ((Long) other).value == value;
    }

    public static int compare(long a, long b) {
        return a < b ? -1 : a == b ? 0 : 1;
    }

    static NumberFormatException wrong(String text) {
        return new NumberFormatException("For input string: \"" + text + "\"");
    }

    public static long parseLong(String text) {
        return parseLong(text, 10);
    }

    public static long parseLong(String text, int radix) {
        if (text == null) throw new NumberFormatException("s == null");
        int i = 0, end = text.length();
        boolean minus = end > 0 && text.charAt(0) == '-';
        if (minus || end > 0 && text.charAt(0) == '+') i++;
        if (i == end) throw wrong(text);
        // Counted downwards, because there is one more number below zero.
        long value = 0, most = minus ? MIN_VALUE : -MAX_VALUE;
        for (; i < end; i++) {
            int digit = Character.digit(text.charAt(i), radix);
            if (digit < 0 || value < most / radix) throw wrong(text);
            value *= radix;
            if (value < most + digit) throw wrong(text);
            value -= digit;
        }
        return minus ? value : -value;
    }

    public static long parseUnsignedLong(String text) { return parseUnsignedLong(text, 10); }

    public static long parseUnsignedLong(String text, int radix) {
        if (text == null) throw new NumberFormatException("s == null");
        int i = text.startsWith("+") ? 1 : 0, end = text.length();
        if (i == end) throw wrong(text);
        long value = 0, most = divideUnsigned(-1, radix);
        for (; i < end; i++) {
            int digit = Character.digit(text.charAt(i), radix);
            if (digit < 0 || compareUnsigned(value, most) > 0) throw wrong(text);
            value *= radix;
            if (compareUnsigned(value, -1 - digit) > 0) throw wrong(text);
            value += digit;
        }
        return value;
    }

    public static String toUnsignedString(long value) { return toUnsignedString(value, 10); }

    public static String toUnsignedString(long value, int radix) {
        if (value >= 0) return toString(value, radix);
        return toString(divideUnsigned(value, radix), radix) + Character.forDigit((int) remainderUnsigned(value, radix), radix);
    }

    public static Long getLong(String name) { return getLong(name, null); }
    public static Long getLong(String name, long or) { return getLong(name, Long.valueOf(or)); }
    public static Long getLong(String name, Long or) {
        String text = name == null || name.isEmpty() ? null : System.getProperty(name);
        if (text == null) return or;
        try {
            return decode(text);
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public static Long decode(String text) {
        boolean minus = text.startsWith("-");
        String rest = minus || text.startsWith("+") ? text.substring(1) : text;
        int radix = 10;
        if (rest.startsWith("0x") || rest.startsWith("0X")) {
            rest = rest.substring(2);
            radix = 16;
        } else if (rest.startsWith("#")) {
            rest = rest.substring(1);
            radix = 16;
        } else if (rest.startsWith("0") && rest.length() > 1) {
            rest = rest.substring(1);
            radix = 8;
        }
        return parseLong(minus ? "-" + rest : rest, radix);
    }

    public static String toString(long value, int radix) {
        if (radix == 10 || radix < 2 || radix > 36) return toString(value);
        StringBuilder out = new StringBuilder();
        long left = value < 0 ? value : -value;
        do {
            out.append(Character.forDigit((int) -(left % radix), radix));
            left /= radix;
        } while (left != 0);
        if (value < 0) out.append('-');
        return out.reverse().toString();
    }

    /** Digits that are some bits each. */
    static String power(long value, int bits) {
        StringBuilder out = new StringBuilder();
        do {
            out.append(Character.forDigit((int) value & (1 << bits) - 1, 16));
            value >>>= bits;
        } while (value != 0);
        return out.reverse().toString();
    }

    public static String toHexString(long value) { return power(value, 4); }
    public static String toOctalString(long value) { return power(value, 3); }
    public static String toBinaryString(long value) { return power(value, 1); }
    public static int compareUnsigned(long a, long b) { return compare(a + MIN_VALUE, b + MIN_VALUE); }
    public static long sum(long a, long b) { return a + b; }
    public static long max(long a, long b) { return Math.max(a, b); }
    public static long min(long a, long b) { return Math.min(a, b); }
    public static int signum(long value) { return (int) (value >> 63 | -value >>> 63); }
    public static long rotateLeft(long value, int by) { return value << by | value >>> -by; }
    public static long rotateRight(long value, int by) { return value >>> by | value << -by; }

    public static int bitCount(long value) {
        return Integer.bitCount((int) value) + Integer.bitCount((int) (value >>> 32));
    }

    public static int numberOfLeadingZeros(long value) {
        int high = (int) (value >>> 32);
        return high == 0 ? 32 + Integer.numberOfLeadingZeros((int) value) : Integer.numberOfLeadingZeros(high);
    }

    public static int numberOfTrailingZeros(long value) {
        int low = (int) value;
        return low == 0 ? 32 + Integer.numberOfTrailingZeros((int) (value >>> 32)) : Integer.numberOfTrailingZeros(low);
    }

    public static long highestOneBit(long value) {
        return value == 0 ? 0 : MIN_VALUE >>> numberOfLeadingZeros(value);
    }

    public static long lowestOneBit(long value) {
        return value & -value;
    }

    public static long reverseBytes(long value) {
        return (long) Integer.reverseBytes((int) value) << 32 | Integer.reverseBytes((int) (value >>> 32)) & 0xffffffffL;
    }

    public static long reverse(long value) {
        return (long) Integer.reverse((int) value) << 32 | Integer.reverse((int) (value >>> 32)) & 0xffffffffL;
    }

    public static long divideUnsigned(long a, long by) {
        if (by < 0) return compareUnsigned(a, by) < 0 ? 0 : 1;
        if (a >= 0) return a / by;
        long half = (a >>> 1) / by << 1;
        return compareUnsigned(a - half * by, by) >= 0 ? half + 1 : half;
    }

    public static long remainderUnsigned(long a, long by) { return a - divideUnsigned(a, by) * by; }
    public static long parseLong(CharSequence text, int from, int to, int radix) {
        java.util.Objects.checkFromToIndex(from, to, text.length());
        return parseLong(text.subSequence(from, to).toString(), radix);
    }

    public static long parseUnsignedLong(CharSequence text, int from, int to, int radix) {
        java.util.Objects.checkFromToIndex(from, to, text.length());
        return parseUnsignedLong(text.subSequence(from, to).toString(), radix);
    }
}
