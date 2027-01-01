// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Date;
import java.util.Locale;

public class MessageFormat extends Format {
    private final String pattern;
    private final Locale locale;

    public MessageFormat(String pattern) {
        this(pattern, Locale.getDefault());
    }

    public MessageFormat(String pattern, Locale locale) {
        this.pattern = pattern;
        this.locale = locale;
    }

    public static String format(String pattern, Object... values) {
        return new MessageFormat(pattern).format(values);
    }

    public String toPattern() { return pattern; }
    public Object parseObject(String text, ParsePosition place) { throw new UnsupportedOperationException(); }

    public StringBuffer format(Object value, StringBuffer out, FieldPosition place) {
        Object[] values = (Object[]) value;
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') {
                if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '\'') out.append(pattern.charAt(i++));
                else quoted = !quoted;
            } else if (c != '{' || quoted) {
                out.append(c);
            } else {
                int depth = 1, end = i + 1;
                for (; end < pattern.length() && depth > 0; end++) {
                    if (pattern.charAt(end) == '{') depth++;
                    if (pattern.charAt(end) == '}') depth--;
                }
                if (depth > 0) throw new IllegalArgumentException("Unmatched braces in the pattern.");
                out.append(piece(pattern.substring(i + 1, end - 1), values));
                i = end - 1;
            }
        }
        return out;
    }

    private String piece(String text, Object[] values) {
        String[] parts = text.split(",", 3);
        int index = Integer.parseInt(parts[0].trim());
        if (values == null || index >= values.length) return "{" + index + "}";
        Object value = values[index];
        if (value == null) return "null";
        String kind = parts.length > 1 ? parts[1].trim() : "", style = parts.length > 2 ? parts[2].trim() : "";
        if (kind.equals("number") || kind.isEmpty() && value instanceof Number) {
            if (style.equals("integer")) return NumberFormat.getIntegerInstance(locale).format(value);
            if (style.equals("percent")) return NumberFormat.getPercentInstance(locale).format(value);
            if (!style.isEmpty()) return new DecimalFormat(style, new DecimalFormatSymbols(locale)).format(value);
            return NumberFormat.getInstance(locale).format(value);
        }
        if (kind.equals("date") || kind.equals("time") || value instanceof Date) {
            if (!style.isEmpty()) return new SimpleDateFormat(style, locale).format(value);
            return (kind.equals("time") ? DateFormat.getTimeInstance() : DateFormat.getDateInstance()).format(value);
        }
        return value.toString();
    }
}
