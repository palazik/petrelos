// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Math {
    public static final double E = 2.718281828459045;
    public static final double PI = 3.141592653589793;

    private static java.util.Random random;

    private Math() {}

    public static native double sin(double v);
    public static native double cos(double v);
    public static native double tan(double v);
    public static native double asin(double v);
    public static native double acos(double v);
    public static native double atan(double v);
    public static native double sinh(double v);
    public static native double cosh(double v);
    public static native double tanh(double v);
    public static native double exp(double v);
    public static native double expm1(double v);
    public static native double log(double v);
    public static native double log10(double v);
    public static native double log1p(double v);
    public static native double sqrt(double v);
    public static native double cbrt(double v);
    public static native double floor(double v);
    public static native double ceil(double v);
    public static native double rint(double v);
    public static native double atan2(double y, double x);
    public static native double pow(double x, double y);
    public static native double hypot(double x, double y);

    public static int abs(int v) { return v < 0 ? -v : v; }
    public static long abs(long v) { return v < 0 ? -v : v; }
    public static float abs(float v) { return v <= 0 ? 0 - v : v; }
    public static double abs(double v) { return v <= 0 ? 0 - v : v; }
    public static int max(int a, int b) { return a > b ? a : b; }
    public static long max(long a, long b) { return a > b ? a : b; }
    public static int min(int a, int b) { return a < b ? a : b; }
    public static long min(long a, long b) { return a < b ? a : b; }
    public static float max(float a, float b) { return a != a || a > b ? a : a == b && a == 0 ? a + b : b; }
    public static double max(double a, double b) { return a != a || a > b ? a : a == b && a == 0 ? a + b : b; }
    public static float min(float a, float b) { return a != a || a < b ? a : a == b && 1 / a < 0 ? a : b; }
    public static double min(double a, double b) { return a != a || a < b ? a : a == b && 1 / a < 0 ? a : b; }
    public static int round(float v) { return (int) floor(v + 0.5); }
    public static long round(double v) { return (long) floor(v + (v == 0.49999999999999994 ? 0 : 0.5)); }
    public static double toRadians(double v) { return v / 180 * PI; }
    public static double toDegrees(double v) { return v * 180 / PI; }
    public static float signum(float v) { return v > 0 ? 1 : v < 0 ? -1 : v; }
    public static double signum(double v) { return v > 0 ? 1 : v < 0 ? -1 : v; }
    public static int floorDiv(int a, int b) { return (a ^ b) < 0 && a % b != 0 ? a / b - 1 : a / b; }
    public static long floorDiv(long a, long b) { return (a ^ b) < 0 && a % b != 0 ? a / b - 1 : a / b; }
    public static int floorMod(int a, int b) { return a - floorDiv(a, b) * b; }
    public static long floorMod(long a, long b) { return a - floorDiv(a, b) * b; }
    public static int floorMod(long a, int b) { return (int) (a - floorDiv(a, b) * b); }
    public static long floorDiv(long a, int b) { return floorDiv(a, (long) b); }
    public static float scalb(float v, int by) { return (float) (v * pow(2, by)); }
    public static double scalb(double v, int by) { return v * pow(2, by); }

    public static double random() {
        if (random == null) random = new java.util.Random();
        return random.nextDouble();
    }

    public static float copySign(float size, float sign) {
        return Float.intBitsToFloat(Float.floatToRawIntBits(size) & 0x7fffffff | Float.floatToRawIntBits(sign) & 0x80000000);
    }

    public static double copySign(double size, double sign) {
        long bits = Double.doubleToRawLongBits(sign) & Long.MIN_VALUE;
        return Double.longBitsToDouble(Double.doubleToRawLongBits(size) & Long.MAX_VALUE | bits);
    }

    public static int getExponent(double v) {
        return (int) (Double.doubleToRawLongBits(v) >> 52 & 0x7ff) - 1023;
    }

    public static int getExponent(float v) {
        return (Float.floatToRawIntBits(v) >> 23 & 0xff) - 127;
    }

    public static double nextAfter(double from, double to) { return to > from ? nextUp(from) : to < from ? -nextUp(-from) : from == to ? to : Double.NaN; }
    public static float nextAfter(float from, double to) { return to > from ? nextUp(from) : to < from ? -nextUp(-from) : from == to ? (float) to : Float.NaN; }

    /** What is left after dividing by the nearest whole number of times; of two as near, the even one. */
    public static double IEEEremainder(double a, double b) {
        if (a != a || b != b || Double.isInfinite(a) || b == 0) return Double.NaN;
        if (Double.isInfinite(b)) return a;
        double by = abs(b), rest = abs(a) % (by + by);
        if (Double.isInfinite(by + by)) rest = abs(a);
        if (rest > by / 2) {
            rest -= by;
            if (rest >= by / 2) rest -= by;
        }
        return a < 0 || 1 / a < 0 ? -rest : rest;
    }

    public static double nextUp(double v) {
        if (v != v || v == Double.POSITIVE_INFINITY) return v;
        long bits = Double.doubleToRawLongBits(v + 0.0);
        return Double.longBitsToDouble(bits + (v >= 0 ? 1 : -1));
    }

    public static float nextUp(float v) {
        if (v != v || v == Float.POSITIVE_INFINITY) return v;
        int bits = Float.floatToRawIntBits(v + 0.0f);
        return Float.intBitsToFloat(bits + (v >= 0 ? 1 : -1));
    }

    public static double ulp(double v) {
        v = abs(v);
        return nextUp(v) - v;
    }

    public static float ulp(float v) {
        v = abs(v);
        return nextUp(v) - v;
    }

    private static ArithmeticException tooLarge(boolean wide) {
        return new ArithmeticException(wide ? "long overflow" : "integer overflow");
    }

    public static int toIntExact(long v) {
        if (v != (int) v) throw tooLarge(false);
        return (int) v;
    }

    public static int addExact(int a, int b) { return toIntExact((long) a + b); }
    public static int subtractExact(int a, int b) { return toIntExact((long) a - b); }
    public static int multiplyExact(int a, int b) { return toIntExact((long) a * b); }
    public static int negateExact(int a) { return toIntExact(-(long) a); }
    public static int incrementExact(int a) { return addExact(a, 1); }

    public static long addExact(long a, long b) {
        long sum = a + b;
        if (((a ^ sum) & (b ^ sum)) < 0) throw tooLarge(true);
        return sum;
    }

    public static long subtractExact(long a, long b) {
        long rest = a - b;
        if (((a ^ b) & (a ^ rest)) < 0) throw tooLarge(true);
        return rest;
    }

    public static long multiplyExact(long a, long b) {
        long all = a * b;
        if (a != 0 && (all / a != b || a == -1 && b == Long.MIN_VALUE)) throw tooLarge(true);
        return all;
    }

    public static double fma(double a, double b, double c) { return a * b + c; }
    public static float fma(float a, float b, float c) { return (float) ((double) a * b + c); }
    public static long multiplyExact(long a, int b) { return multiplyExact(a, (long) b); }
    public static int divideExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return a / b; }
    public static long divideExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return a / b; }
    public static int floorDivExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return floorDiv(a, b); }
    public static long floorDivExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return floorDiv(a, b); }
    public static int ceilDivExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return ceilDiv(a, b); }
    public static long ceilDivExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return ceilDiv(a, b); }
    public static int decrementExact(int a) { if (a == Integer.MIN_VALUE) throw new ArithmeticException("integer overflow"); return a - 1; }
    public static long incrementExact(long a) { if (a == Long.MAX_VALUE) throw new ArithmeticException("long overflow"); return a + 1; }
    public static long decrementExact(long a) { if (a == Long.MIN_VALUE) throw new ArithmeticException("long overflow"); return a - 1; }
    public static long negateExact(long a) { if (a == Long.MIN_VALUE) throw new ArithmeticException("long overflow"); return -a; }
    public static long multiplyFull(int a, int b) { return (long) a * b; }

    public static long multiplyHigh(long a, long b) {
        long a1 = a >> 32, a0 = a & 0xffffffffL, b1 = b >> 32, b0 = b & 0xffffffffL;
        long t = a1 * b0 + (a0 * b0 >>> 32);
        return a1 * b1 + (t >> 32) + ((t & 0xffffffffL) + a0 * b1 >> 32);
    }

    public static long unsignedMultiplyHigh(long a, long b) { return multiplyHigh(a, b) + (a >> 63 & b) + (b >> 63 & a); }
    public static int ceilDiv(int a, int b) { int q = a / b; return (a ^ b) >= 0 && q * b != a ? q + 1 : q; }
    public static long ceilDiv(long a, int b) { return ceilDiv(a, (long) b); }
    public static long ceilDiv(long a, long b) { long q = a / b; return (a ^ b) >= 0 && q * b != a ? q + 1 : q; }
    public static int ceilMod(int a, int b) { int m = a % b; return (m ^ b) >= 0 && m != 0 ? m - b : m; }
    public static int ceilMod(long a, int b) { return (int) ceilMod(a, (long) b); }
    public static long ceilMod(long a, long b) { long m = a % b; return (m ^ b) >= 0 && m != 0 ? m - b : m; }
    public static int absExact(int a) { if (a == Integer.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Integer.MIN_VALUE"); return abs(a); }
    public static long absExact(long a) { if (a == Long.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Long.MIN_VALUE"); return abs(a); }
    public static long clamp(long value, long low, long high) { if (low > high) throw new IllegalArgumentException(low + " > " + high); return min(high, max(value, low)); }
    public static int clamp(long value, int low, int high) { return (int) clamp(value, (long) low, (long) high); }
    public static double clamp(double value, double low, double high) { if (!(low < high) && (low != low || high != high || Double.compare(low, high) > 0)) throw new IllegalArgumentException(low + " > " + high); return min(high, max(value, low)); }
    public static float clamp(float value, float low, float high) { if (!(low < high) && (low != low || high != high || Float.compare(low, high) > 0)) throw new IllegalArgumentException(low + " > " + high); return min(high, max(value, low)); }
    public static double nextDown(double a) { return -nextUp(-a); }
    public static float nextDown(float a) { return -nextUp(-a); }
}
