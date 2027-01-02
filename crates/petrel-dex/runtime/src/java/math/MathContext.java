// SPDX-License-Identifier: GPL-3.0-or-later
package java.math;

public final class MathContext {
    public static final MathContext UNLIMITED = new MathContext(0, RoundingMode.HALF_UP);
    public static final MathContext DECIMAL32 = new MathContext(7, RoundingMode.HALF_EVEN);
    public static final MathContext DECIMAL64 = new MathContext(16, RoundingMode.HALF_EVEN);
    public static final MathContext DECIMAL128 = new MathContext(34, RoundingMode.HALF_EVEN);

    private final int precision;
    private final RoundingMode mode;

    public MathContext(int precision) {
        this(precision, RoundingMode.HALF_UP);
    }

    public MathContext(int precision, RoundingMode mode) {
        if (precision < 0) throw new IllegalArgumentException("Digits < 0");
        this.precision = precision;
        this.mode = mode;
    }

    public int getPrecision() { return precision; }
    public RoundingMode getRoundingMode() { return mode; }
    public String toString() { return "precision=" + precision + " roundingMode=" + mode; }
    public MathContext(String text) {
        this(Integer.parseInt(text.substring(text.indexOf('=') + 1, text.indexOf(' '))), RoundingMode.valueOf(text.substring(text.lastIndexOf('=') + 1)));
    }
}
