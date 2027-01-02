// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.format;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class DecimalStyle {
    public static final DecimalStyle STANDARD = new DecimalStyle('0', '+', '-', '.');

    private final char zero, plus, minus, point;

    private DecimalStyle(char zero, char plus, char minus, char point) {
        this.zero = zero;
        this.plus = plus;
        this.minus = minus;
        this.point = point;
    }

    public static Set<Locale> getAvailableLocales() { return new HashSet<>(Collections.singleton(Locale.US)); }
    public static DecimalStyle ofDefaultLocale() { return of(Locale.getDefault()); }

    public static DecimalStyle of(Locale locale) {
        java.text.DecimalFormatSymbols signs = java.text.DecimalFormatSymbols.getInstance(locale);
        return new DecimalStyle(signs.getZeroDigit(), '+', signs.getMinusSign(), signs.getDecimalSeparator());
    }

    public char getZeroDigit() { return zero; }
    public char getPositiveSign() { return plus; }
    public char getNegativeSign() { return minus; }
    public char getDecimalSeparator() { return point; }
    public DecimalStyle withZeroDigit(char zero) { return new DecimalStyle(zero, plus, minus, point); }
    public DecimalStyle withPositiveSign(char plus) { return new DecimalStyle(zero, plus, minus, point); }
    public DecimalStyle withNegativeSign(char minus) { return new DecimalStyle(zero, plus, minus, point); }
    public DecimalStyle withDecimalSeparator(char point) { return new DecimalStyle(zero, plus, minus, point); }
    int digit(char c) { return c >= zero && c <= zero + 9 ? c - zero : -1; }

    void digits(StringBuilder out, String text) {
        for (int i = 0; i < text.length(); i++) out.append((char) (text.charAt(i) + zero - '0'));
    }

    public boolean equals(Object other) {
        if (!(other instanceof DecimalStyle)) return false;
        DecimalStyle o = (DecimalStyle) other;
        return zero == o.zero && plus == o.plus && minus == o.minus && point == o.point;
    }

    public int hashCode() { return zero + plus + minus + point; }
    public String toString() { return "DecimalStyle[" + zero + plus + minus + point + "]"; }
}
