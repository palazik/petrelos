// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class StrictMath {
    public static final double E = 2.718281828459045;
    public static final double PI = 3.141592653589793;

    private static java.util.Random random;

    private StrictMath() {}

    public static double sin(double v) { return Math.sin(v); }
    public static double cos(double v) { return Math.cos(v); }
    public static double tan(double v) { return Math.tan(v); }
    public static double asin(double v) { return Math.asin(v); }
    public static double acos(double v) { return Math.acos(v); }
    public static double atan(double v) { return Math.atan(v); }
    public static double sinh(double v) { return Math.sinh(v); }
    public static double cosh(double v) { return Math.cosh(v); }
    public static double tanh(double v) { return Math.tanh(v); }
    public static double exp(double v) { return Math.exp(v); }
    public static double expm1(double v) { return Math.expm1(v); }
    public static double log(double v) { return Math.log(v); }
    public static double log10(double v) { return Math.log10(v); }
    public static double log1p(double v) { return Math.log1p(v); }
    public static double sqrt(double v) { return Math.sqrt(v); }
    public static double cbrt(double v) { return Math.cbrt(v); }
    public static double floor(double v) { return Math.floor(v); }
    public static double ceil(double v) { return Math.ceil(v); }
    public static double rint(double v) { return Math.rint(v); }
    public static double atan2(double y, double x) { return Math.atan2(y, x); }
    public static double pow(double x, double y) { return Math.pow(x, y); }
    public static double hypot(double x, double y) { return Math.hypot(x, y); }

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

    private static ArithmeticException tooLarge() {
        return new ArithmeticException("overflow");
    }

    public static int toIntExact(long v) {
        if (v != (int) v) throw tooLarge();
        return (int) v;
    }

    public static int addExact(int a, int b) { return toIntExact((long) a + b); }
    public static int subtractExact(int a, int b) { return toIntExact((long) a - b); }
    public static int multiplyExact(int a, int b) { return toIntExact((long) a * b); }
    public static int negateExact(int a) { return toIntExact(-(long) a); }
    public static int incrementExact(int a) { return addExact(a, 1); }

    public static long addExact(long a, long b) {
        long sum = a + b;
        if (((a ^ sum) & (b ^ sum)) < 0) throw tooLarge();
        return sum;
    }

    public static long subtractExact(long a, long b) {
        long rest = a - b;
        if (((a ^ b) & (a ^ rest)) < 0) throw tooLarge();
        return rest;
    }

    public static long multiplyExact(long a, long b) {
        long all = a * b;
        if (a != 0 && (all / a != b || a == -1 && b == Long.MIN_VALUE)) throw tooLarge();
        return all;
    }

    public static int clamp(long v, int least, int most) { return (int) min(most, max(v, least)); }
    public static double fma(double a, double b, double c) { return a * b + c; }
    public static float fma(float a, float b, float c) { return (float) ((double) a * b + c); }
}
