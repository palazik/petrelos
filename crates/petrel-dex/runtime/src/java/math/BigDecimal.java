// SPDX-License-Identifier: GPL-3.0-or-later
package java.math;

/** A whole number and how many of its digits are behind the point. */
public class BigDecimal extends Number implements Comparable<BigDecimal> {
    public static final BigDecimal ZERO = valueOf(0);
    public static final BigDecimal ONE = valueOf(1);
    public static final BigDecimal TWO = valueOf(2);
    public static final BigDecimal TEN = valueOf(10);
    public static final int ROUND_UP = 0, ROUND_DOWN = 1, ROUND_CEILING = 2, ROUND_FLOOR = 3, ROUND_HALF_UP = 4,
        ROUND_HALF_DOWN = 5, ROUND_HALF_EVEN = 6, ROUND_UNNECESSARY = 7;

    private final BigInteger value;
    private final int scale;

    public BigDecimal(BigInteger value, int scale) {
        if (Math.abs((long) scale) > 1 << 20) throw new ArithmeticException("the scale is too large");
        this.value = value;
        this.scale = scale;
    }

    private BigDecimal(BigDecimal other) {
        this(other.value, other.scale);
    }

    public BigDecimal(BigInteger value) { this(value, 0); }
    public BigDecimal(BigInteger value, MathContext context) { this(new BigDecimal(value).round(context)); }
    public BigDecimal(BigInteger value, int scale, MathContext context) { this(new BigDecimal(value, scale).round(context)); }
    public BigDecimal(int value) { this(BigInteger.valueOf(value), 0); }
    public BigDecimal(int value, MathContext context) { this(new BigDecimal(value).round(context)); }
    public BigDecimal(long value) { this(BigInteger.valueOf(value), 0); }
    public BigDecimal(long value, MathContext context) { this(new BigDecimal(value).round(context)); }
    public BigDecimal(String text) { this(parse(text)); }
    public BigDecimal(String text, MathContext context) { this(parse(text).round(context)); }
    public BigDecimal(char[] text) { this(new String(text)); }
    public BigDecimal(double value) { this(exact(value)); }
    public BigDecimal(double value, MathContext context) { this(exact(value).round(context)); }

    private static BigDecimal parse(String text) {
        int power = 0, end = text.length();
        int e = Math.max(text.indexOf('e'), text.indexOf('E'));
        try {
            if (e >= 0) {
                power = Integer.parseInt(text.substring(e + 1));
                end = e;
            }
            int point = text.indexOf('.');
            if (point < 0 || point > end) return new BigDecimal(new BigInteger(text.substring(0, end)), -power);
            String digits = text.substring(0, point) + text.substring(point + 1, end);
            return new BigDecimal(new BigInteger(digits), end - point - 1 - power);
        } catch (NumberFormatException error) {
            throw new NumberFormatException("Not a number: " + text);
        }
    }

    /** What a double really is: a whole number times a power of two. */
    private static BigDecimal exact(double number) {
        if (Double.isNaN(number) || Double.isInfinite(number)) throw new NumberFormatException("Infinite or NaN");
        long bits = Double.doubleToLongBits(number);
        int power = (int) (bits >> 52 & 2047);
        long digits = bits & (1L << 52) - 1;
        if (power == 0) power = 1;
        else digits |= 1L << 52;
        if (digits == 0) return new BigDecimal(0);
        power -= 1075;
        int zeros = Long.numberOfTrailingZeros(digits);
        BigInteger value = BigInteger.valueOf((bits < 0 ? -1 : 1) * (digits >> zeros));
        power += zeros;
        if (power >= 0) return new BigDecimal(value.shiftLeft(power), 0);
        return new BigDecimal(value.multiply(BigInteger.valueOf(5).pow(-power)), -power);
    }

    public static BigDecimal valueOf(long value) { return new BigDecimal(BigInteger.valueOf(value), 0); }
    public static BigDecimal valueOf(long value, int scale) { return new BigDecimal(BigInteger.valueOf(value), scale); }
    public static BigDecimal valueOf(double value) { return new BigDecimal(Double.toString(value)); }

    private static BigInteger ten(int power) { return BigInteger.TEN.pow(power); }
    private BigInteger at(int larger) { return larger == scale ? value : value.multiply(ten(larger - scale)); }

    public int scale() { return scale; }
    public int signum() { return value.signum(); }
    public int precision() { return value.signum() == 0 ? 1 : value.abs().toString().length(); }
    public BigInteger unscaledValue() { return value; }

    public BigDecimal add(BigDecimal other) {
        int most = Math.max(scale, other.scale);
        return new BigDecimal(at(most).add(other.at(most)), most);
    }

    public BigDecimal add(BigDecimal other, MathContext context) { return add(other).round(context); }
    public BigDecimal subtract(BigDecimal other) { return add(other.negate()); }
    public BigDecimal subtract(BigDecimal other, MathContext context) { return subtract(other).round(context); }
    public BigDecimal multiply(BigDecimal other) { return new BigDecimal(value.multiply(other.value), scale + other.scale); }
    public BigDecimal multiply(BigDecimal other, MathContext context) { return multiply(other).round(context); }
    public BigDecimal negate() { return new BigDecimal(value.negate(), scale); }
    public BigDecimal negate(MathContext context) { return negate().round(context); }
    public BigDecimal plus() { return this; }
    public BigDecimal abs() { return signum() < 0 ? negate() : this; }

    /** Divides whole numbers and rounds the result. */
    private static BigInteger divide(BigInteger a, BigInteger b, RoundingMode mode) {
        if (b.signum() == 0) throw new ArithmeticException("Division by zero");
        BigInteger[] parts = a.divideAndRemainder(b);
        if (parts[1].signum() == 0) return parts[0];
        int sign = a.signum() * b.signum();
        int half = parts[1].abs().shiftLeft(1).compareTo(b.abs());
        boolean away;
        switch (mode) {
            case UP: away = true; break;
            case DOWN: away = false; break;
            case CEILING: away = sign > 0; break;
            case FLOOR: away = sign < 0; break;
            case HALF_UP: away = half >= 0; break;
            case HALF_DOWN: away = half > 0; break;
            case HALF_EVEN: away = half > 0 || half == 0 && parts[0].testBit(0); break;
            default: throw new ArithmeticException("Rounding necessary");
        }
        return away ? parts[0].add(BigInteger.valueOf(sign)) : parts[0];
    }

    public BigDecimal divide(BigDecimal other, int scale, RoundingMode mode) {
        int up = scale - this.scale + other.scale;
        BigInteger a = up > 0 ? value.multiply(ten(up)) : value;
        BigInteger b = up < 0 ? other.value.multiply(ten(-up)) : other.value;
        return new BigDecimal(divide(a, b, mode), scale);
    }

    public BigDecimal divide(BigDecimal other, int scale, int mode) { return divide(other, scale, RoundingMode.values()[mode]); }
    public BigDecimal divide(BigDecimal other, RoundingMode mode) { return divide(other, scale, mode); }
    public BigDecimal divide(BigDecimal other, int mode) { return divide(other, scale, mode); }

    public BigDecimal divide(BigDecimal other, MathContext context) {
        if (context.getPrecision() == 0) return divide(other);
        // Enough digits that rounding again changes nothing but the last one.
        int digits = context.getPrecision() + 3 + other.precision() - precision();
        int wanted = Math.max(digits + scale - other.scale, scale - other.scale);
        BigDecimal rough = divide(other, wanted, RoundingMode.DOWN);
        boolean exact = rough.multiply(other).compareTo(this) == 0;
        // A last digit that is not zero says that there was more.
        if (!exact) rough = new BigDecimal(rough.value.multiply(BigInteger.TEN).add(BigInteger.valueOf(signum() * other.signum())), rough.scale + 1);
        BigDecimal out = rough.round(context);
        return exact ? out.strip(scale - other.scale) : out;
    }

    public BigDecimal divide(BigDecimal other) {
        if (other.signum() == 0) throw new ArithmeticException("Division by zero");
        int wanted = scale - other.scale;
        if (signum() == 0) return new BigDecimal(BigInteger.ZERO, Math.max(wanted, 0));
        // It ends if nothing but twos and fives is left below.
        BigInteger below = other.value.abs().divide(other.value.gcd(value));
        int twos = below.getLowestSetBit(), fives = 0;
        below = below.shiftRight(twos);
        BigInteger five = BigInteger.valueOf(5);
        while (below.mod(five).signum() == 0) {
            below = below.divide(five);
            fives++;
        }
        if (!below.equals(BigInteger.ONE)) {
            throw new ArithmeticException("Non-terminating decimal expansion; no exact representable decimal result.");
        }
        return divide(other, wanted + Math.max(twos, fives), RoundingMode.UNNECESSARY).strip(wanted);
    }

    public BigDecimal divideToIntegralValue(BigDecimal other) {
        return divide(other, 0, RoundingMode.DOWN).strip(scale - other.scale);
    }

    public BigDecimal remainder(BigDecimal other) { return subtract(divide(other, 0, RoundingMode.DOWN).multiply(other)); }

    public BigDecimal[] divideAndRemainder(BigDecimal other) {
        return new BigDecimal[] {divideToIntegralValue(other), remainder(other)};
    }

    public BigDecimal pow(int power) { return new BigDecimal(value.pow(power), scale * power); }
    public BigDecimal pow(int power, MathContext context) { return pow(power).round(context); }

    public BigDecimal sqrt(MathContext context) {
        if (signum() < 0) throw new ArithmeticException("Attempted square root of negative BigDecimal");
        int digits = Math.max(scale, 0) + (context.getPrecision() == 0 ? 20 : context.getPrecision()) + 2;
        return new BigDecimal(at(digits * 2).sqrt(), digits).round(context).strip(scale / 2);
    }

    public BigDecimal round(MathContext context) {
        int precision = context.getPrecision(), extra = precision() - precision;
        if (precision == 0 || extra <= 0) return this;
        return setScale(scale - extra, context.getRoundingMode()).round(context);
    }

    public BigDecimal setScale(int scale) { return setScale(scale, RoundingMode.UNNECESSARY); }
    public BigDecimal setScale(int scale, int mode) { return setScale(scale, RoundingMode.values()[mode]); }

    public BigDecimal setScale(int scale, RoundingMode mode) {
        if (scale >= this.scale) return new BigDecimal(at(scale), scale);
        return new BigDecimal(divide(value, ten(this.scale - scale), mode), scale);
    }

    private BigDecimal strip(int least) {
        BigInteger digits = value;
        int scale = this.scale;
        while (scale > least) {
            BigInteger[] parts = digits.divideAndRemainder(BigInteger.TEN);
            if (parts[1].signum() != 0) break;
            digits = parts[0];
            scale--;
        }
        return new BigDecimal(digits, scale);
    }

    public BigDecimal stripTrailingZeros() { return signum() == 0 ? ZERO : strip(-(1 << 20)); }
    public BigDecimal movePointLeft(int by) { return new BigDecimal(value, scale + by).setScale(Math.max(scale + by, 0)); }
    public BigDecimal movePointRight(int by) { return movePointLeft(-by); }
    public BigDecimal scaleByPowerOfTen(int by) { return new BigDecimal(value, scale - by); }
    public BigInteger toBigInteger() { return setScale(0, RoundingMode.DOWN).value; }
    public BigInteger toBigIntegerExact() { return setScale(0).value; }
    public int intValue() { return toBigInteger().intValue(); }
    public long longValue() { return toBigInteger().longValue(); }
    public int intValueExact() { return toBigIntegerExact().intValueExact(); }
    public long longValueExact() { return toBigIntegerExact().longValueExact(); }
    public double doubleValue() { return Double.parseDouble(toString()); }
    public float floatValue() { return Float.parseFloat(toString()); }
    public BigDecimal max(BigDecimal other) { return compareTo(other) >= 0 ? this : other; }
    public BigDecimal min(BigDecimal other) { return compareTo(other) <= 0 ? this : other; }

    public int compareTo(BigDecimal other) {
        int most = Math.max(scale, other.scale);
        return at(most).compareTo(other.at(most));
    }

    public boolean equals(Object other) {
        return other instanceof BigDecimal && ((BigDecimal) other).scale == scale && ((BigDecimal) other).value.equals(value);
    }

    public int hashCode() { return 31 * value.hashCode() + scale; }

    public String toPlainString() {
        if (scale <= 0) return at(0).toString();
        StringBuilder out = new StringBuilder(value.abs().toString());
        while (out.length() <= scale) out.insert(0, '0');
        out.insert(out.length() - scale, '.');
        return (signum() < 0 ? "-" : "") + out;
    }

    public String toEngineeringString() { return toString(); }

    public String toString() {
        String digits = value.abs().toString();
        long power = -(long) scale + digits.length() - 1;
        if (scale >= 0 && power >= -6) return toPlainString();
        String rest = digits.length() > 1 ? "." + digits.substring(1) : "";
        return (signum() < 0 ? "-" : "") + digits.charAt(0) + rest + "E" + (power >= 0 ? "+" : "") + power;
    }
    public BigDecimal(char[] text, int start, int count) { this(new String(text, start, count)); }
    public BigDecimal(char[] text, int start, int count, MathContext how) { this(new String(text, start, count), how); }
    public BigDecimal(char[] text, MathContext how) { this(new String(text), how); }
    public BigDecimal abs(MathContext how) { return abs().round(how); }
    public BigDecimal plus(MathContext how) { return round(how); }
    public BigDecimal remainder(BigDecimal by, MathContext how) { return divideAndRemainder(by, how)[1]; }

    public BigDecimal divideToIntegralValue(BigDecimal by, MathContext how) {
        BigDecimal out = divideToIntegralValue(by);
        if (how.getPrecision() == 0 || out.precision() <= how.getPrecision()) return out;
        BigDecimal less = out.stripTrailingZeros();
        if (less.precision() > how.getPrecision()) throw new ArithmeticException("Division impossible");
        return less;
    }

    public BigDecimal[] divideAndRemainder(BigDecimal by, MathContext how) {
        BigDecimal whole = divideToIntegralValue(by, how);
        return new BigDecimal[] {whole, subtract(whole.multiply(by))};
    }

    private long small(int bits) {
        long value = longValueExact();
        if (value >> bits - 1 != value >> 63) throw new ArithmeticException("Overflow");
        return value;
    }

    public short shortValueExact() { return (short) small(16); }
    public byte byteValueExact() { return (byte) small(8); }
    public BigDecimal ulp() { return valueOf(1, scale()); }
}
