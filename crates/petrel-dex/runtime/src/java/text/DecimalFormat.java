// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class DecimalFormat extends NumberFormat {
    private DecimalFormatSymbols symbols;
    private String pattern = "";
    private String before = "", after = "", beforeMinus, afterMinus;
    private int group = 3, factor = 1, exponent;
    private boolean exact, always;

    public DecimalFormat() {
        this("#,##0.###");
    }

    public DecimalFormat(String pattern) {
        this(pattern, new DecimalFormatSymbols());
    }

    public DecimalFormat(String pattern, DecimalFormatSymbols symbols) {
        this.symbols = symbols;
        applyPattern(pattern);
    }

    public void applyPattern(String pattern) {
        this.pattern = pattern;
        int split = split(pattern);
        String first = split < 0 ? pattern : pattern.substring(0, split);
        int start = digits(first, 0);
        int end = start;
        while (end < first.length() && "#0,.@".indexOf(first.charAt(end)) >= 0) end++;
        int places = end;
        exponent = 0;
        if (end < first.length() && first.charAt(end) == 'E') {
            for (end++; end < first.length() && first.charAt(end) == '0'; end++) exponent++;
        }
        factor = 1;
        before = fixed(first.substring(0, start));
        after = fixed(first.substring(end));
        beforeMinus = afterMinus = null;
        if (split >= 0) {
            String second = pattern.substring(split + 1);
            int from = digits(second, 0), to = from;
            while (to < second.length() && "#0,.@E".indexOf(second.charAt(to)) >= 0) to++;
            int keep = factor;
            beforeMinus = fixed(second.substring(0, from));
            afterMinus = fixed(second.substring(to));
            factor = keep;
        }
        number(first.substring(start, places));
    }

    public void applyLocalizedPattern(String pattern) { applyPattern(pattern); }

    private void number(String part) {
        int point = part.indexOf('.');
        String whole = point < 0 ? part : part.substring(0, point);
        String places = point < 0 ? "" : part.substring(point + 1);
        int comma = whole.lastIndexOf(',');
        group = comma < 0 ? 0 : whole.length() - comma - 1;
        grouped = group > 0;
        leastWhole = count(whole, '0');
        mostWhole = exponent > 0 ? whole.length() : Integer.MAX_VALUE;
        leastPlaces = count(places, '0');
        mostPlaces = places.length();
        if (leastWhole == 0 && mostPlaces == 0) leastWhole = 1;
    }

    private static int count(String text, char c) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == c) count++;
        return count;
    }

    private static int split(String text) {
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\'') quoted = !quoted;
            else if (text.charAt(i) == ';' && !quoted) return i;
        }
        return -1;
    }

    private static int digits(String text, int i) {
        boolean quoted = false;
        for (; i < text.length(); i++) {
            if (text.charAt(i) == '\'') quoted = !quoted;
            else if (!quoted && "#0,.@".indexOf(text.charAt(i)) >= 0) break;
        }
        return i;
    }

    /** Text around the number, without its quotes, and with what stands for something. */
    private String fixed(String text) {
        StringBuilder out = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\'') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\'') out.append(text.charAt(i++));
                else quoted = !quoted;
            } else if (quoted) {
                out.append(c);
            } else if (c == '¤') {
                out.append(symbols.getCurrencySymbol());
            } else {
                if (c == '%') factor = 100;
                if (c == '‰') factor = 1000;
                out.append(c == '-' ? symbols.getMinusSign() : c);
            }
        }
        return out.toString();
    }

    public StringBuffer format(double value, StringBuffer out, FieldPosition place) {
        if (Double.isNaN(value)) return out.append(symbols.getNaN());
        boolean below = value < 0 || value == 0 && 1 / value < 0;
        if (Double.isInfinite(value)) return around(below, symbols.getInfinity(), out);
        return around(below, text(new BigDecimal(Double.toString(Math.abs(value)))), out);
    }

    public StringBuffer format(long value, StringBuffer out, FieldPosition place) {
        return around(value < 0, text(new BigDecimal(value).abs()), out);
    }

    public StringBuffer format(Object value, StringBuffer out, FieldPosition place) {
        if (value instanceof BigDecimal || value instanceof java.math.BigInteger) {
            BigDecimal number = value instanceof BigDecimal ? (BigDecimal) value : new BigDecimal((java.math.BigInteger) value);
            return around(number.signum() < 0, text(number.abs()), out);
        }
        return super.format(value, out, place);
    }

    private StringBuffer around(boolean below, String digits, StringBuffer out) {
        if (!below) return out.append(before).append(digits).append(after);
        if (beforeMinus != null) return out.append(beforeMinus).append(digits).append(afterMinus);
        return out.append(symbols.getMinusSign()).append(before).append(digits).append(after);
    }

    /** The digits of a number that is not below zero. */
    private String text(BigDecimal value) {
        if (factor != 1) value = value.multiply(BigDecimal.valueOf(factor));
        int power = 0;
        if (exponent > 0 && value.signum() != 0) {
            power = value.precision() - value.scale() - Math.max(1, leastWhole);
            if (mostWhole > leastWhole && mostWhole > 1) power = Math.floorDiv(value.precision() - value.scale() - 1, mostWhole) * mostWhole;
            value = value.scaleByPowerOfTen(-power);
        }
        String text = value.setScale(mostPlaces, mode).toPlainString();
        int point = text.indexOf('.');
        String whole = point < 0 ? text : text.substring(0, point);
        StringBuilder places = new StringBuilder(point < 0 ? "" : text.substring(point + 1));
        while (places.length() > leastPlaces && places.charAt(places.length() - 1) == '0') places.setLength(places.length() - 1);
        if (whole.equals("0")) whole = "";
        StringBuilder out = new StringBuilder(whole);
        if (leastWhole == 0 && whole.isEmpty() && places.length() == 0) out.append('0');
        while (out.length() < leastWhole) out.insert(0, '0');
        if (exponent == 0 && out.length() > mostWhole) out.delete(0, out.length() - mostWhole);
        if (grouped && group > 0) {
            for (int i = out.length() - group; i > 0; i -= group) out.insert(i, symbols.getGroupingSeparator());
        }
        if (places.length() > 0 || always) out.append(symbols.getDecimalSeparator()).append(places);
        if (exponent > 0) {
            String digits = String.valueOf(Math.abs(power));
            out.append(symbols.getExponentSeparator()).append(power < 0 ? "-" : "");
            for (int i = digits.length(); i < exponent; i++) out.append('0');
            out.append(digits);
        }
        return out.toString();
    }

    public Number parse(String text, ParsePosition place) {
        int start = place.index;
        boolean below = false;
        if (beforeMinus != null && !beforeMinus.isEmpty() && text.startsWith(beforeMinus, start) && !(text.startsWith(before, start) && before.length() > beforeMinus.length())) {
            below = true;
            start += beforeMinus.length();
        } else if (text.startsWith(symbols.getMinusSign() + before, start)) {
            below = beforeMinus == null;
            start += 1 + before.length();
        } else if (text.startsWith(before, start)) {
            start += before.length();
        } else {
            place.error = start;
            return null;
        }
        StringBuilder digits = new StringBuilder();
        int at = start, end = start;
        boolean point = false, any = false;
        for (; at < text.length(); at++) {
            char c = text.charAt(at);
            int digit = Character.digit(c, 10);
            if (digit >= 0) {
                digits.append(digit);
                any = true;
                end = at + 1;
            } else if (c == symbols.getDecimalSeparator() && !point && !whole) {
                digits.append('.');
                point = true;
                end = at + 1;
            } else if (c != symbols.getGroupingSeparator() || point || !grouped || !any) {
                break;
            }
        }
        if (!any) {
            place.error = start;
            return null;
        }
        if (text.startsWith("E", end)) {
            int from = end + 1, to = text.startsWith("-", from) ? from + 1 : from;
            int first = to;
            while (to < text.length() && Character.isDigit(text.charAt(to))) to++;
            if (to > first) {
                digits.append('E').append(text, from, to);
                end = to;
            }
        }
        String last = below && afterMinus != null ? afterMinus : after;
        if (!last.isEmpty()) {
            if (!text.startsWith(last, end)) {
                place.error = end;
                return null;
            }
            end += last.length();
        }
        place.index = end;
        BigDecimal value = new BigDecimal(digits.toString());
        if (below) value = value.negate();
        if (factor != 1) value = value.divide(BigDecimal.valueOf(factor));
        if (exact) return value;
        if (value.signum() == 0 && below) return -0.0;
        boolean round = value.stripTrailingZeros().scale() <= 0 && value.abs().compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) <= 0;
        if (round) return Long.valueOf(value.longValue());
        return Double.valueOf(value.doubleValue());
    }

    public DecimalFormatSymbols getDecimalFormatSymbols() { return symbols; }

    public void setDecimalFormatSymbols(DecimalFormatSymbols symbols) {
        this.symbols = symbols;
    }

    public String getPositivePrefix() { return before; }
    public void setPositivePrefix(String text) { before = text; }
    public String getPositiveSuffix() { return after; }
    public void setPositiveSuffix(String text) { after = text; }
    public String getNegativePrefix() { return beforeMinus == null ? "-" + before : beforeMinus; }
    public String getNegativeSuffix() { return afterMinus == null ? after : afterMinus; }

    public void setNegativePrefix(String text) {
        beforeMinus = text;
        if (afterMinus == null) afterMinus = after;
    }

    public void setNegativeSuffix(String text) {
        if (beforeMinus == null) beforeMinus = "-" + before;
        afterMinus = text;
    }

    public int getMultiplier() { return factor; }
    public void setMultiplier(int factor) { this.factor = factor; }
    public int getGroupingSize() { return group; }
    public void setGroupingSize(int size) { group = size; }
    public boolean isDecimalSeparatorAlwaysShown() { return always; }
    public void setDecimalSeparatorAlwaysShown(boolean on) { always = on; }
    public boolean isParseBigDecimal() { return exact; }
    public void setParseBigDecimal(boolean on) { exact = on; }
    public String toPattern() { return pattern; }
    public String toLocalizedPattern() { return pattern; }
}
