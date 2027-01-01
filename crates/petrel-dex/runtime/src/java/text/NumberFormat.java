// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.math.RoundingMode;
import java.util.Currency;
import java.util.Locale;

public abstract class NumberFormat extends Format {
    public static final int INTEGER_FIELD = 0;
    public static final int FRACTION_FIELD = 1;

    boolean grouped, whole;
    int mostWhole = Integer.MAX_VALUE, leastWhole = 1, mostPlaces = 3, leastPlaces;
    RoundingMode mode = RoundingMode.HALF_EVEN;

    protected NumberFormat() {}

    public static NumberFormat getInstance() { return getInstance(Locale.getDefault()); }
    public static NumberFormat getInstance(Locale locale) { return new DecimalFormat("#,##0.###", new DecimalFormatSymbols(locale)); }
    public static NumberFormat getNumberInstance() { return getInstance(); }
    public static NumberFormat getNumberInstance(Locale locale) { return getInstance(locale); }
    public static NumberFormat getIntegerInstance() { return getIntegerInstance(Locale.getDefault()); }
    public static NumberFormat getPercentInstance() { return getPercentInstance(Locale.getDefault()); }
    public static NumberFormat getPercentInstance(Locale locale) { return new DecimalFormat("#,##0%", new DecimalFormatSymbols(locale)); }
    public static NumberFormat getCurrencyInstance() { return getCurrencyInstance(Locale.getDefault()); }

    public static NumberFormat getIntegerInstance(Locale locale) {
        NumberFormat out = getInstance(locale);
        out.setMaximumFractionDigits(0);
        out.setParseIntegerOnly(true);
        return out;
    }

    public static NumberFormat getCurrencyInstance(Locale locale) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(locale);
        return new DecimalFormat(symbols.getDecimalSeparator() == ',' ? "#,##0.00\u00a0¤" : "¤#,##0.00", symbols);
    }

    public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
    public abstract StringBuffer format(double value, StringBuffer out, FieldPosition place);
    public abstract StringBuffer format(long value, StringBuffer out, FieldPosition place);
    public abstract Number parse(String text, ParsePosition place);
    public final String format(double value) { return format(value, new StringBuffer(), new FieldPosition(0)).toString(); }
    public final String format(long value) { return format(value, new StringBuffer(), new FieldPosition(0)).toString(); }
    public final Object parseObject(String text, ParsePosition place) { return parse(text, place); }

    public StringBuffer format(Object value, StringBuffer out, FieldPosition place) {
        if (!(value instanceof Number)) throw new IllegalArgumentException("Cannot format given Object as a Number");
        boolean small = value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte;
        if (small) return format(((Number) value).longValue(), out, place);
        return format(((Number) value).doubleValue(), out, place);
    }

    public Number parse(String text) throws ParseException {
        ParsePosition place = new ParsePosition(0);
        Number value = parse(text, place);
        if (place.index == 0) throw new ParseException("Unparseable number: \"" + text + "\"", Math.max(0, place.error));
        return value;
    }

    public boolean isGroupingUsed() { return grouped; }
    public void setGroupingUsed(boolean on) { grouped = on; }
    public boolean isParseIntegerOnly() { return whole; }
    public void setParseIntegerOnly(boolean on) { whole = on; }
    public int getMaximumFractionDigits() { return mostPlaces; }
    public int getMinimumFractionDigits() { return leastPlaces; }
    public int getMaximumIntegerDigits() { return mostWhole; }
    public int getMinimumIntegerDigits() { return leastWhole; }
    public RoundingMode getRoundingMode() { return mode; }
    public void setRoundingMode(RoundingMode mode) { this.mode = mode; }
    public void setCurrency(Currency currency) {}
    public Currency getCurrency() { return Currency.getInstance(Locale.getDefault()); }

    public void setMaximumFractionDigits(int count) {
        mostPlaces = Math.max(0, Math.min(count, 340));
        leastPlaces = Math.min(leastPlaces, mostPlaces);
    }

    public void setMinimumFractionDigits(int count) {
        leastPlaces = Math.max(0, Math.min(count, 340));
        mostPlaces = Math.max(mostPlaces, leastPlaces);
    }

    public void setMaximumIntegerDigits(int count) {
        mostWhole = Math.max(0, count);
        leastWhole = Math.min(leastWhole, mostWhole);
    }

    public void setMinimumIntegerDigits(int count) {
        leastWhole = Math.max(0, Math.min(count, 340));
        mostWhole = Math.max(mostWhole, leastWhole);
    }
}
