// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.text;

import java.util.Locale;

/** As in `java.text`, and the ten digits. */
public class DecimalFormatSymbols implements Cloneable, java.io.Serializable {
    private final java.text.DecimalFormatSymbols own;

    public DecimalFormatSymbols() { this(Locale.getDefault()); }
    public DecimalFormatSymbols(Locale locale) { own = new java.text.DecimalFormatSymbols(locale); }
    public static DecimalFormatSymbols getInstance() { return new DecimalFormatSymbols(); }
    public static DecimalFormatSymbols getInstance(Locale locale) { return new DecimalFormatSymbols(locale); }

    public String[] getDigitStrings() {
        String[] out = new String[10];
        for (int i = 0; i < 10; i++) out[i] = String.valueOf((char) ('0' + i));
        return out;
    }

    public char getZeroDigit() { return '0'; }
    public char getDecimalSeparator() { return own.getDecimalSeparator(); }
    public String getDecimalSeparatorString() { return String.valueOf(own.getDecimalSeparator()); }
    public char getGroupingSeparator() { return own.getGroupingSeparator(); }
    public String getGroupingSeparatorString() { return String.valueOf(own.getGroupingSeparator()); }
    public char getMinusSign() { return '-'; }
    public String getMinusSignString() { return "-"; }
    public char getPercent() { return '%'; }
}
