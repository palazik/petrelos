// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** A text with places for values: `{0} has {1,number} birds`. */
public class MessageFormat extends Format {
    public static class Field extends Format.Field {
        public static final Field ARGUMENT = new Field("message argument field");
        protected Field(String name) { super(name); }
    }

    private String pattern;
    private Locale locale;
    /** What stands before each place, and after the last one. */
    private String[] texts;
    private int[] numbers;
    private Format[] formats;

    public MessageFormat(String pattern) { this(pattern, Locale.getDefault(Locale.Category.FORMAT)); }

    public MessageFormat(String pattern, Locale locale) {
        this.locale = locale;
        applyPattern(pattern);
    }

    public static String format(String pattern, Object... values) { return new MessageFormat(pattern).format(values); }
    public String toPattern() { return pattern; }
    public Locale getLocale() { return locale; }
    public void setLocale(Locale locale) { this.locale = locale; }

    public void applyPattern(String pattern) {
        ArrayList<String> texts = new ArrayList<>();
        ArrayList<Integer> numbers = new ArrayList<>();
        ArrayList<Format> formats = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') {
                if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '\'') text.append(pattern.charAt(i++));
                else quoted = !quoted;
            } else if (c != '{' || quoted) {
                text.append(c);
            } else {
                int end = end(pattern, i + 1);
                String[] parts = pattern.substring(i + 1, end).split(",", 3);
                numbers.add(number(parts[0]));
                formats.add(parts.length == 1 ? null : make(parts[1].trim().toLowerCase(Locale.ROOT), parts.length > 2 ? parts[2] : ""));
                texts.add(text.toString());
                text.setLength(0);
                i = end;
            }
        }
        texts.add(text.toString());
        this.pattern = pattern;
        this.texts = texts.toArray(new String[0]);
        this.formats = formats.toArray(new Format[0]);
        this.numbers = new int[numbers.size()];
        for (int i = 0; i < this.numbers.length; i++) this.numbers[i] = numbers.get(i);
    }

    private static int end(String pattern, int at) {
        boolean quoted = false;
        for (int depth = 1; at < pattern.length(); at++) {
            char c = pattern.charAt(at);
            if (c == '\'') quoted = !quoted;
            else if (!quoted && c == '{') depth++;
            else if (!quoted && c == '}' && --depth == 0) return at;
        }
        throw new IllegalArgumentException("Unmatched braces in the pattern.");
    }

    private static int number(String text) {
        int out;
        try {
            out = Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("can't parse argument number: " + text, e);
        }
        if (out < 0) throw new IllegalArgumentException("negative argument number: " + text);
        return out;
    }

    private Format make(String kind, String how) {
        String style = how.trim().toLowerCase(Locale.ROOT);
        switch (kind) {
            case "": return null;
            case "number":
                switch (style) {
                    case "": return NumberFormat.getInstance(locale);
                    case "integer": return NumberFormat.getIntegerInstance(locale);
                    case "currency": return NumberFormat.getCurrencyInstance(locale);
                    case "percent": return NumberFormat.getPercentInstance(locale);
                    default: return new DecimalFormat(how, DecimalFormatSymbols.getInstance(locale));
                }
            case "date":
            case "time":
                int size = Arrays.asList("full", "long", "medium", "short").indexOf(style.isEmpty() ? "medium" : style);
                if (size < 0) return new SimpleDateFormat(how, locale);
                return kind.equals("date") ? DateFormat.getDateInstance(size, locale) : DateFormat.getTimeInstance(size, locale);
            case "choice": return new ChoiceFormat(how);
            default: throw new IllegalArgumentException("unknown format type: " + kind);
        }
    }

    public Format[] getFormats() { return formats.clone(); }
    public void setFormat(int place, Format format) { formats[place] = format; }
    public void setFormats(Format[] some) { System.arraycopy(some, 0, formats, 0, Math.min(some.length, formats.length)); }

    public Format[] getFormatsByArgumentIndex() {
        Format[] out = new Format[most() + 1];
        for (int i = 0; i < numbers.length; i++) out[numbers[i]] = formats[i];
        return out;
    }

    public void setFormatByArgumentIndex(int number, Format format) { for (int i = 0; i < numbers.length; i++) if (numbers[i] == number) formats[i] = format; }
    public void setFormatsByArgumentIndex(Format[] some) { for (int i = 0; i < numbers.length; i++) if (numbers[i] < some.length) formats[i] = some[numbers[i]]; }

    private int most() {
        int most = -1;
        for (int number : numbers) most = Math.max(most, number);
        return most;
    }

    public final StringBuffer format(Object[] values, StringBuffer out, FieldPosition place) {
        for (int i = 0; i < numbers.length; i++) {
            out.append(texts[i]);
            if (values == null || numbers[i] >= values.length) out.append('{').append(numbers[i]).append('}');
            else out.append(say(values[numbers[i]], formats[i], values));
        }
        return out.append(texts[numbers.length]);
    }

    public final StringBuffer format(Object values, StringBuffer out, FieldPosition place) { return format((Object[]) values, out, place); }

    private String say(Object value, Format format, Object[] all) {
        if (value == null) return "null";
        if (format == null) {
            if (value instanceof Number) return NumberFormat.getInstance(locale).format(value);
            if (value instanceof Date) return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(value);
            return value.toString();
        }
        String out = format.format(value);
        return format instanceof ChoiceFormat && out.indexOf('{') >= 0 ? new MessageFormat(out, locale).format(all) : out;
    }

    public Object[] parse(String text, ParsePosition place) {
        if (text == null) return new Object[0];
        Object[] out = new Object[most() + 1];
        ParsePosition inside = new ParsePosition(0);
        int at = place.getIndex();
        for (int i = 0; i <= numbers.length; i++) {
            if (!text.startsWith(texts[i], at)) {
                place.setErrorIndex(at);
                return null;
            }
            at += texts[i].length();
            if (i == numbers.length) break;
            if (formats[i] != null) {
                inside.setIndex(at);
                out[numbers[i]] = formats[i].parseObject(text, inside);
                if (inside.getIndex() == at) {
                    place.setErrorIndex(at);
                    return null;
                }
                at = inside.getIndex();
            } else {
                int end = texts[i + 1].isEmpty() ? text.length() : text.indexOf(texts[i + 1], at);
                if (end < 0) {
                    place.setErrorIndex(at);
                    return null;
                }
                String value = text.substring(at, end);
                if (!value.equals("{" + numbers[i] + "}")) out[numbers[i]] = value;
                at = end;
            }
        }
        place.setIndex(at);
        return out;
    }

    public Object[] parse(String text) throws ParseException {
        ParsePosition place = new ParsePosition(0);
        Object[] out = parse(text, place);
        if (place.getIndex() == 0) throw new ParseException("MessageFormat parse error!", place.getErrorIndex());
        return out;
    }

    public Object parseObject(String text, ParsePosition place) { return parse(text, place); }
    public boolean equals(Object other) { return other instanceof MessageFormat && ((MessageFormat) other).pattern.equals(pattern) && ((MessageFormat) other).locale.equals(locale); }
    public int hashCode() { return pattern.hashCode(); }
}
