// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Formatter;
import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Pattern;

/** Text. Its letters are kept by the machine. */
public final class String implements java.io.Serializable, Comparable<String>, CharSequence {
    public static final Comparator<String> CASE_INSENSITIVE_ORDER = new Comparator<String>() {
        public int compare(String a, String b) {
            return a.compareToIgnoreCase(b);
        }
    };

    public String() {}

    public String(String other) {
        take(other);
    }

    public String(StringBuilder other) {
        take(other);
    }

    public String(StringBuffer other) {
        take(other);
    }

    public String(char[] units) {
        put(units, 0, units.length);
    }

    public String(char[] units, int start, int count) {
        put(units, start, count);
    }

    public String(int[] points, int start, int count) {
        StringBuilder text = new StringBuilder();
        for (int i = start; i < start + count; i++) text.appendCodePoint(points[i]);
        take(text);
    }

    public String(byte[] bytes) {
        decode(bytes, 0, bytes.length, 0);
    }

    public String(byte[] bytes, int start, int count) {
        decode(bytes, start, count, 0);
    }

    public String(byte[] bytes, String charset) throws UnsupportedEncodingException {
        decode(bytes, 0, bytes.length, Charset.named(charset).kind);
    }

    public String(byte[] bytes, int start, int count, String charset) throws UnsupportedEncodingException {
        decode(bytes, start, count, Charset.named(charset).kind);
    }

    public String(byte[] bytes, Charset charset) {
        decode(bytes, 0, bytes.length, charset.kind);
    }

    public String(byte[] bytes, int start, int count, Charset charset) {
        decode(bytes, start, count, charset.kind);
    }

    private native void take(Object text);
    private native void put(char[] units, int start, int count);
    private native void decode(byte[] bytes, int start, int count, int charset);
    private native byte[] encode(int charset);
    private native String swap(String old, String with);

    public native int length();
    public native char charAt(int index);
    public native boolean equals(Object other);
    public native int hashCode();
    public native int compareTo(String other);
    public native String substring(int start, int end);
    public native int indexOf(int letter, int from);
    public native int indexOf(String text, int from);
    public native int lastIndexOf(int letter, int from);
    public native int lastIndexOf(String text, int from);
    public native boolean startsWith(String text, int from);
    public native String toLowerCase();
    public native String toUpperCase();
    public native String trim();
    public native String replace(char old, char with);
    public native char[] toCharArray();
    public native void getChars(int start, int end, char[] out, int at);
    public native String intern();

    public boolean isEmpty() {
        return length() == 0;
    }

    public String toString() {
        return this;
    }

    public CharSequence subSequence(int start, int end) {
        return substring(start, end);
    }

    public String substring(int start) {
        return substring(start, length());
    }

    public int indexOf(int letter) {
        return indexOf(letter, 0);
    }

    public int indexOf(String text) {
        return indexOf(text, 0);
    }

    public int lastIndexOf(int letter) {
        return lastIndexOf(letter, length());
    }

    public int lastIndexOf(String text) {
        return lastIndexOf(text, length());
    }

    public boolean startsWith(String text) {
        return startsWith(text, 0);
    }

    public boolean endsWith(String text) {
        return startsWith(text, length() - text.length());
    }

    public boolean contains(CharSequence text) {
        return indexOf(text.toString(), 0) >= 0;
    }

    public boolean contentEquals(CharSequence text) {
        return equals(text.toString());
    }

    public boolean contentEquals(StringBuffer text) {
        return equals(text.toString());
    }

    public String concat(String other) {
        return new StringBuilder(this).append(other).toString();
    }

    public String toLowerCase(Locale locale) {
        return toLowerCase();
    }

    public String toUpperCase(Locale locale) {
        return toUpperCase();
    }

    public boolean equalsIgnoreCase(String other) {
        return other != null && other.length() == length() && compareToIgnoreCase(other) == 0;
    }

    public int compareToIgnoreCase(String other) {
        int count = Math.min(length(), other.length());
        for (int i = 0; i < count; i++) {
            char a = charAt(i), b = other.charAt(i);
            if (a == b) continue;
            a = Character.toLowerCase(Character.toUpperCase(a));
            b = Character.toLowerCase(Character.toUpperCase(b));
            if (a != b) return a - b;
        }
        return length() - other.length();
    }

    public boolean regionMatches(int at, String other, int from, int count) {
        return regionMatches(false, at, other, from, count);
    }

    public boolean regionMatches(boolean anyCase, int at, String other, int from, int count) {
        if (at < 0 || from < 0 || at + count > length() || from + count > other.length()) return false;
        String a = substring(at, at + count), b = other.substring(from, from + count);
        return anyCase ? a.equalsIgnoreCase(b) : a.equals(b);
    }

    public int codePointAt(int index) {
        char high = charAt(index);
        if (Character.isHighSurrogate(high) && index + 1 < length()) {
            char low = charAt(index + 1);
            if (Character.isLowSurrogate(low)) return Character.toCodePoint(high, low);
        }
        return high;
    }

    public int codePointBefore(int index) {
        char low = charAt(index - 1);
        if (Character.isLowSurrogate(low) && index > 1) {
            char high = charAt(index - 2);
            if (Character.isHighSurrogate(high)) return Character.toCodePoint(high, low);
        }
        return low;
    }

    public int codePointCount(int start, int end) {
        return Character.codePointCount(this, start, end);
    }

    public int offsetByCodePoints(int index, int count) {
        return Character.offsetByCodePoints(this, index, count);
    }

    public String replace(CharSequence old, CharSequence with) {
        return swap(old.toString(), with.toString());
    }

    public String replaceAll(String pattern, String with) {
        return Pattern.compile(pattern).matcher(this).replaceAll(with);
    }

    public String replaceFirst(String pattern, String with) {
        return Pattern.compile(pattern).matcher(this).replaceFirst(with);
    }

    public boolean matches(String pattern) {
        return Pattern.matches(pattern, this);
    }

    public String[] split(String pattern) {
        return split(pattern, 0);
    }

    public String[] split(String pattern, int limit) {
        boolean plain = pattern.length() == 1 && ".$|()[{^?*+\\".indexOf(pattern) < 0;
        if (!plain) return Pattern.compile(pattern).split(this, limit);
        ArrayList<String> parts = new ArrayList<>();
        char mark = pattern.charAt(0);
        int start = 0;
        while (limit <= 0 || parts.size() < limit - 1) {
            int end = indexOf(mark, start);
            if (end < 0) break;
            parts.add(substring(start, end));
            start = end + 1;
        }
        if (start == 0) return new String[] {this};
        parts.add(substring(start));
        int count = parts.size();
        while (limit == 0 && count > 0 && parts.get(count - 1).isEmpty()) count--;
        return parts.subList(0, count).toArray(new String[count]);
    }

    public byte[] getBytes() {
        return encode(0);
    }

    public byte[] getBytes(String charset) throws UnsupportedEncodingException {
        return encode(Charset.named(charset).kind);
    }

    public byte[] getBytes(Charset charset) {
        return encode(charset.kind);
    }

    public boolean isBlank() {
        return strip().isEmpty();
    }

    public String strip() {
        int start = 0, end = length();
        while (start < end && Character.isWhitespace(charAt(start))) start++;
        while (end > start && Character.isWhitespace(charAt(end - 1))) end--;
        return substring(start, end);
    }

    public String repeat(int count) {
        if (count < 0) throw new IllegalArgumentException("count is negative: " + count);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < count; i++) out.append(this);
        return out.toString();
    }

    public static String format(String format, Object... args) {
        return new Formatter().format(format, args).toString();
    }

    public static String format(Locale locale, String format, Object... args) {
        return new Formatter(locale).format(format, args).toString();
    }

    public static String join(CharSequence mark, CharSequence... parts) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) out.append(mark);
            out.append(parts[i]);
        }
        return out.toString();
    }

    public static String join(CharSequence mark, Iterable<? extends CharSequence> parts) {
        StringBuilder out = new StringBuilder();
        Iterator<? extends CharSequence> all = parts.iterator();
        while (all.hasNext()) {
            out.append(all.next());
            if (all.hasNext()) out.append(mark);
        }
        return out.toString();
    }

    public static String valueOf(Object value) {
        return value == null ? "null" : value.toString();
    }

    public static String valueOf(char[] units) {
        return new String(units);
    }

    public static String valueOf(char[] units, int start, int count) {
        return new String(units, start, count);
    }

    public static String copyValueOf(char[] units) {
        return new String(units);
    }

    public static String copyValueOf(char[] units, int start, int count) {
        return new String(units, start, count);
    }

    public static String valueOf(boolean value) {
        return value ? "true" : "false";
    }

    public static String valueOf(char value) {
        return new StringBuilder().append(value).toString();
    }

    public static String valueOf(int value) {
        return Integer.toString(value);
    }

    public static String valueOf(long value) {
        return Long.toString(value);
    }

    public static String valueOf(float value) {
        return Float.toString(value);
    }

    public static String valueOf(double value) {
        return Double.toString(value);
    }
    public String stripLeading() { int i = 0; while (i < length() && Character.isWhitespace(codePointAt(i))) i += Character.charCount(codePointAt(i)); return substring(i); }
    public String stripTrailing() { int i = length(); while (i > 0 && Character.isWhitespace(codePointBefore(i))) i -= Character.charCount(codePointBefore(i)); return substring(0, i); }

    private java.util.List<String> petrelLines() {
        java.util.List<String> out = new java.util.ArrayList<>();
        int start = 0;
        for (int i = 0; i < length(); i++) {
            char c = charAt(i);
            if (c != '\n' && c != '\r') continue;
            out.add(substring(start, i));
            if (c == '\r' && i + 1 < length() && charAt(i + 1) == '\n') i++;
            start = i + 1;
        }
        if (start < length()) out.add(substring(start));
        return out;
    }

    public java.util.stream.Stream<String> lines() { return petrelLines().stream(); }

    public String indent(int count) {
        if (isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (String line : petrelLines()) {
            if (count > 0) {
                out.append(" ".repeat(count)).append(line);
            } else {
                int i = 0;
                while (i < -(long) count && i < line.length() && Character.isWhitespace(line.charAt(i))) i++;
                out.append(line.substring(i));
            }
            out.append('\n');
        }
        return out.toString();
    }

    public String stripIndent() {
        if (isEmpty()) return "";
        char end = charAt(length() - 1);
        boolean open = end == '\n' || end == '\r';
        java.util.List<String> all = petrelLines();
        int least = open ? 0 : Integer.MAX_VALUE;
        for (int i = 0; i < all.size(); i++) {
            String line = all.get(i);
            if (!line.isBlank() || i + 1 == all.size()) least = Math.min(least, line.length() - line.stripLeading().length());
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            String line = all.get(i);
            if (i > 0) out.append('\n');
            if (!line.isBlank()) out.append(line.substring(least).stripTrailing());
        }
        return open ? out.append('\n').toString() : out.toString();
    }

    public String translateEscapes() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length(); i++) {
            char c = charAt(i);
            if (c != '\\') {
                out.append(c);
                continue;
            }
            c = ++i < length() ? charAt(i) : 0;
            int known = "bfnrst'\"\\".indexOf(c);
            if (c >= '0' && c <= '7') {
                int value = c - '0', most = c <= '3' ? 2 : 1;
                for (; most > 0 && i + 1 < length() && charAt(i + 1) >= '0' && charAt(i + 1) <= '7'; most--) value = value * 8 + charAt(++i) - '0';
                out.append((char) value);
            } else if (known >= 0 && c != 0) {
                out.append("\b\f\n\r \t'\"\\".charAt(known));
            } else if (c == '\r') {
                if (i + 1 < length() && charAt(i + 1) == '\n') i++;
            } else if (c != '\n') {
                throw new IllegalArgumentException(format("Invalid escape sequence: \\%c \\\\u%04X", c, (int) c));
            }
        }
        return out.toString();
    }

    public <R> R transform(java.util.function.Function<? super String, ? extends R> f) { return f.apply(this); }
    public String formatted(Object... parts) { return format(this, parts); }
    public String[] splitWithDelimiters(String regex, int limit) { return java.util.regex.Pattern.compile(regex).splitWithDelimiters(this, limit); }
}
