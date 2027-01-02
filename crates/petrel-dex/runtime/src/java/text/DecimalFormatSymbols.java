// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Locale;

public class DecimalFormatSymbols implements Cloneable, java.io.Serializable {
    private char point = '.', group = ',', minus = '-';
    private String infinity = "∞", nan = "NaN", currency = "$", exponent = "E", code;
    private char percent = '%', thousandth = '‰', zero = '0', digit = '#', split = ';';
    private final Locale locale;

    public DecimalFormatSymbols() {
        this(Locale.getDefault());
    }

    public DecimalFormatSymbols(Locale locale) {
        this.locale = locale;
        String language = " " + locale.getLanguage() + " ";
        if (" de es it nl pt tr id da el ro hr sl ".contains(language) && language.length() > 2) {
            point = ',';
            group = '.';
        } else if (" fr ru pl cs sk uk bg nb no sv fi hu lt lv et ".contains(language) && language.length() > 2) {
            point = ',';
            group = '\u00a0';
        }
        String money = petrel.World.part(petrel.World.lands, locale.getCountry(), 1);
        code = money == null || money.equals("---") ? "XXX" : money;
        currency = petrel.World.sign(code, locale);
    }

    public static DecimalFormatSymbols getInstance() { return new DecimalFormatSymbols(); }
    public static DecimalFormatSymbols getInstance(Locale locale) { return new DecimalFormatSymbols(locale); }

    public String petrelGroup() { return String.valueOf(group); }
    public char getDecimalSeparator() { return point; }
    public void setDecimalSeparator(char c) { point = c; }
    public char getGroupingSeparator() { return group; }
    public void setGroupingSeparator(char c) { group = c; }
    public char getMonetaryDecimalSeparator() { return point; }
    public void setMonetaryDecimalSeparator(char c) { point = c; }
    public char getMinusSign() { return minus; }
    public void setMinusSign(char c) { minus = c; }
    public char getPercent() { return percent; }
    public void setPercent(char c) { percent = c; }
    public char getPerMill() { return thousandth; }
    public void setPerMill(char c) { thousandth = c; }
    public char getZeroDigit() { return zero; }
    public void setZeroDigit(char c) { zero = c; }
    public char getDigit() { return digit; }
    public void setDigit(char c) { digit = c; }
    public char getPatternSeparator() { return split; }
    public void setPatternSeparator(char c) { split = c; }
    public char getMonetaryGroupingSeparator() { return group; }
    public void setMonetaryGroupingSeparator(char c) { group = c; }
    public Locale getLocale() { return locale; }
    public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
    public String getInternationalCurrencySymbol() { return code; }
    public java.util.Currency getCurrency() { return java.util.Currency.getInstance(code); }
    public void setInternationalCurrencySymbol(String code) {
        this.code = code;
        if (petrel.World.money.containsKey(code)) currency = petrel.World.sign(code, locale);
    }

    public void setCurrency(java.util.Currency one) {
        code = one.getCurrencyCode();
        currency = one.getSymbol(locale);
    }
    public String getInfinity() { return infinity; }
    public void setInfinity(String text) { infinity = text; }
    public String getNaN() { return nan; }
    public void setNaN(String text) { nan = text; }
    public String getExponentSeparator() { return exponent; }
    public void setExponentSeparator(String text) { exponent = java.util.Objects.requireNonNull(text); }
    public String getCurrencySymbol() { return currency; }
    public void setCurrencySymbol(String text) { currency = text; }
}
