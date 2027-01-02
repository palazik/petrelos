// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** A fraction, always in its simplest form. Zero below the line stands for what no number is. */
public final class Rational extends Number implements Comparable<Rational> {
    public static final Rational NaN = new Rational(0, 0), POSITIVE_INFINITY = new Rational(1, 0), NEGATIVE_INFINITY = new Rational(-1, 0), ZERO = new Rational(0, 1);
    private final int top, bottom;

    public Rational(int numerator, int denominator) {
        if (denominator < 0) {
            numerator = -numerator;
            denominator = -denominator;
        }
        int part = denominator == 0 ? Math.abs(Integer.signum(numerator)) * Math.abs(numerator) : numerator == 0 ? denominator : gcd(numerator, denominator);
        top = part == 0 ? 0 : numerator / part;
        bottom = part == 0 ? 0 : denominator / part;
    }

    public int getNumerator() { return top; }
    public int getDenominator() { return bottom; }
    public boolean isNaN() { return bottom == 0 && top == 0; }
    public boolean isInfinite() { return bottom == 0 && top != 0; }
    public boolean isFinite() { return bottom != 0; }
    public boolean isZero() { return bottom != 0 && top == 0; }
    public boolean equals(Object other) { return other instanceof Rational && ((Rational) other).top == top && ((Rational) other).bottom == bottom; }
    public int hashCode() { return bottom ^ (top << 16 | top >>> 16); }
    public float toFloat() { return floatValue(); }
    public double doubleValue() { return (double) top / bottom; }
    public float floatValue() { return (float) top / bottom; }
    public int intValue() { return bottom != 0 ? top / bottom : Integer.compare(top, 0) * Integer.MAX_VALUE - (top < 0 ? 1 : 0); }
    public long longValue() { return bottom != 0 ? top / bottom : top > 0 ? Long.MAX_VALUE : top < 0 ? Long.MIN_VALUE : 0; }
    public short shortValue() { return (short) intValue(); }

    public String toString() { return isNaN() ? "NaN" : isInfinite() ? top > 0 ? "Infinity" : "-Infinity" : top + "/" + bottom; }

    public static int gcd(int a, int b) {
        while (b != 0) {
            int rest = a % b;
            a = b;
            b = rest;
        }
        return Math.abs(a);
    }

    /** What no number is comes last, as with floats. */
    public int compareTo(Rational other) {
        if (equals(other)) return 0;
        if (isNaN()) return 1;
        if (other.isNaN()) return -1;
        if (isInfinite() || other.isInfinite()) return Integer.compare(bottom == 0 ? top : 0, other.bottom == 0 ? other.top : 0);
        return Long.compare((long) top * other.bottom, (long) other.top * bottom);
    }

    public static Rational parseRational(String text) {
        java.util.Objects.requireNonNull(text, "string must not be null");
        if (text.equals("NaN")) return NaN;
        if (text.equals("Infinity")) return POSITIVE_INFINITY;
        if (text.equals("-Infinity")) return NEGATIVE_INFINITY;
        int at = text.indexOf(':') < 0 ? text.indexOf('/') : text.indexOf(':');
        try {
            if (at >= 0) return new Rational(Integer.parseInt(text.substring(0, at)), Integer.parseInt(text.substring(at + 1)));
        } catch (NumberFormatException e) {
            // Said below.
        }
        throw new NumberFormatException("Invalid Rational: \"" + text + "\"");
    }
}
