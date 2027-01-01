// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Locale;

public class DecimalFormatSymbols implements Cloneable, java.io.Serializable {
    private char point = '.', group = ',', minus = '-';
    private String infinity = "∞", nan = "NaN", currency = "$";

    public DecimalFormatSymbols() {
        this(Locale.getDefault());
    }

    public DecimalFormatSymbols(Locale locale) {
        String language = " " + locale.getLanguage() + " ";
        if (" de es it nl pt tr id da el ro hr sl ".contains(language) && language.length() > 2) {
            point = ',';
            group = '.';
        } else if (" fr ru pl cs sk uk bg nb no sv fi hu lt lv et ".contains(language) && language.length() > 2) {
            point = ',';
            group = '\u00a0';
        }
        currency = java.util.Currency.getInstance(locale).getSymbol();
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
    public char getPercent() { return '%'; }
    public char getZeroDigit() { return '0'; }
    public String getInfinity() { return infinity; }
    public void setInfinity(String text) { infinity = text; }
    public String getNaN() { return nan; }
    public void setNaN(String text) { nan = text; }
    public String getExponentSeparator() { return "E"; }
    public String getCurrencySymbol() { return currency; }
    public void setCurrencySymbol(String text) { currency = text; }
}
