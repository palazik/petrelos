// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

/** What a cell holds: null, Long, Double, String or byte[], and how SQLite compares and turns them. */
public final class Values {
    private Values() {}

    /** A column without a type is a BLOB, a sum or a text is NONE. That makes a difference when they are compared. */
    static final int BLOB = -1, NONE = 0, TEXT = 1, NUMERIC = 2, INTEGER = 3, REAL = 4;

    /** What a column of this declared type wants its values to be. */
    static int affinity(String type) {
        if (type == null || type.isEmpty()) return BLOB;
        String up = type.toUpperCase(java.util.Locale.ROOT);
        if (up.contains("INT")) return INTEGER;
        if (up.contains("CHAR") || up.contains("CLOB") || up.contains("TEXT")) return TEXT;
        if (up.contains("BLOB")) return BLOB;
        return up.contains("REAL") || up.contains("FLOA") || up.contains("DOUB") ? REAL : NUMERIC;
    }

    /** How long the number at the start of a text is, 0 if there is none. */
    private static int numberEnd(String text, int from) {
        int at = from, n = text.length();
        if (at < n && (text.charAt(at) == '-' || text.charAt(at) == '+')) at++;
        int digits = at;
        while (at < n && digit(text, at)) at++;
        int count = at - digits;
        if (at < n && text.charAt(at) == '.') {
            int dot = at++;
            while (at < n && digit(text, at)) at++;
            count += at - dot - 1;
        }
        if (count == 0) return from;
        if (at < n && (text.charAt(at) | 32) == 'e') {
            int more = at + 1;
            if (more < n && (text.charAt(more) == '-' || text.charAt(more) == '+')) more++;
            if (more < n && digit(text, more)) {
                while (more < n && digit(text, more)) more++;
                at = more;
            }
        }
        return at;
    }

    private static boolean digit(String text, int at) { return text.charAt(at) >= '0' && text.charAt(at) <= '9'; }

    private static Number parse(String part) {
        boolean whole = part.indexOf('.') < 0 && part.indexOf('e') < 0 && part.indexOf('E') < 0;
        if (whole) {
            try {
                return Long.parseLong(part);
            } catch (NumberFormatException e) {
                // Too large for that.
            }
        }
        return Double.parseDouble(part);
    }

    /** The number that a text starts with, or 0. */
    public static Number number(String text) {
        int start = 0;
        while (start < text.length() && text.charAt(start) <= ' ') start++;
        int end = numberEnd(text, start);
        return end == start ? (Number) 0L : parse(text.substring(start, end));
    }

    static Number number(Object value) {
        if (value instanceof Number) return (Number) value;
        return value == null ? null : number(text(value));
    }

    private static Object whole(double value) { return value == Math.rint(value) && Math.abs(value) < 9e15 ? (Object) (long) value : (Object) value; }

    static Object apply(int affinity, Object value) {
        if (value == null || value instanceof byte[] || affinity <= NONE) return value;
        if (affinity == TEXT) return value instanceof Number ? text(value) : value;
        if (value instanceof String) {
            String text = ((String) value).trim();
            if (text.isEmpty() || numberEnd(text, 0) != text.length()) return value;
            value = parse(text);
            if (value instanceof Double && affinity != REAL) value = whole((Double) value);
        } else if (value instanceof Double && affinity == INTEGER) {
            value = whole((Double) value);
        }
        return affinity == REAL && value instanceof Long ? (Object) ((Long) value).doubleValue() : value;
    }

    static String text(Object value) {
        if (value == null) return null;
        if (value instanceof byte[]) return new String((byte[]) value, StandardCharsets.UTF_8);
        return value instanceof Double ? real((Double) value) : value.toString();
    }

    /** A number with at most 15 digits, as SQLite writes it. */
    static String real(double value) {
        if (Double.isNaN(value)) return null;
        if (Double.isInfinite(value)) return value > 0 ? "Inf" : "-Inf";
        if (value == 0) return "0.0";
        BigDecimal exact = new BigDecimal(value).round(new java.math.MathContext(15)).stripTrailingZeros();
        int power = exact.precision() - exact.scale() - 1;
        if (power >= -5 && power < 15) {
            String out = exact.toPlainString();
            return out.indexOf('.') < 0 ? out + ".0" : out;
        }
        String digits = exact.unscaledValue().abs().toString();
        return (value < 0 ? "-" : "") + digits.charAt(0) + "." + (digits.length() > 1 ? digits.substring(1) : "0") + "e" + (power < 0 ? "-" : "+") + (Math.abs(power) < 10 ? "0" : "") + Math.abs(power);
    }

    static byte[] blob(Object value) { return value instanceof byte[] ? (byte[]) value : text(value).getBytes(StandardCharsets.UTF_8); }

    /** True, false or, for null, neither. */
    static Boolean truth(Object value) {
        if (value == null) return null;
        Number number = number(value);
        return number instanceof Long ? number.longValue() != 0 : number.doubleValue() != 0;
    }

    static Object truth(boolean value) { return value ? ONE : ZERO; }
    static final Long ONE = 1L, ZERO = 0L;

    private static int rank(Object value) { return value == null ? 0 : value instanceof Number ? 1 : value instanceof String ? 2 : 3; }

    static int compare(Object a, Object b, String collation) {
        int ranks = rank(a) - rank(b);
        if (ranks != 0 || a == null) return ranks;
        if (a instanceof Long && b instanceof Long) return Long.compare((Long) a, (Long) b);
        if (a instanceof Number) return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        if (a instanceof String) return texts((String) a, (String) b, collation);
        byte[] x = (byte[]) a, y = (byte[]) b;
        for (int i = 0; i < x.length && i < y.length; i++) if (x[i] != y[i]) return (x[i] & 255) - (y[i] & 255);
        return x.length - y.length;
    }

    private static int texts(String a, String b, String collation) {
        if (collation == null || collation.equals("BINARY")) return a.compareTo(b);
        switch (collation) {
            case "NOCASE": return lower(a).compareTo(lower(b));
            case "RTRIM": return right(a).compareTo(right(b));
            case "LOCALIZED": case "UNICODE":
                int out = a.compareToIgnoreCase(b);
                return out != 0 ? out : a.compareTo(b);
        }
        throw new SQLiteException("no such collation sequence: " + collation + " (code 1 SQLITE_ERROR)");
    }

    /** Only the letters of ASCII change. */
    static String lower(String text) {
        for (int i = 0; i < text.length(); i++) {
            char sign = text.charAt(i);
            if (sign < 'A' || sign > 'Z') continue;
            char[] out = text.toCharArray();
            for (; i < out.length; i++) if (out[i] >= 'A' && out[i] <= 'Z') out[i] += 32;
            return new String(out);
        }
        return text;
    }

    private static String right(String text) {
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == ' ') end--;
        return text.substring(0, end);
    }

    /** Equal values have equal keys, and others do not. */
    static Object key(Object value, String collation) {
        if (value instanceof Double) return whole((Double) value);
        if (value instanceof byte[]) return "\0" + new String((byte[]) value, StandardCharsets.ISO_8859_1);
        if (!(value instanceof String) || collation == null || collation.equals("BINARY")) return value;
        return collation.equals("RTRIM") ? right((String) value) : ((String) value).toLowerCase(java.util.Locale.ROOT);
    }

    static boolean like(String pattern, String text, int escape) { return like(lower(pattern), 0, lower(text), 0, escape); }

    private static boolean like(String pattern, int p, String text, int t, int escape) {
        for (; p < pattern.length(); p++) {
            char sign = pattern.charAt(p);
            if (sign == escape && p + 1 < pattern.length()) {
                sign = pattern.charAt(++p);
            } else if (sign == '%') {
                while (p < pattern.length() && pattern.charAt(p) == '%') p++;
                if (p == pattern.length()) return true;
                for (; t <= text.length(); t++) if (like(pattern, p, text, t, escape)) return true;
                return false;
            } else if (sign == '_') {
                if (t++ >= text.length()) return false;
                continue;
            }
            if (t >= text.length() || text.charAt(t++) != sign) return false;
        }
        return t == text.length();
    }

    static boolean glob(String pattern, int p, String text, int t) {
        for (; p < pattern.length(); p++) {
            char sign = pattern.charAt(p);
            if (sign == '*') {
                for (; t <= text.length(); t++) if (glob(pattern, p + 1, text, t)) return true;
                return false;
            }
            if (t >= text.length()) return false;
            char own = text.charAt(t++);
            if (sign == '?') continue;
            if (sign != '[') {
                if (sign != own) return false;
                continue;
            }
            boolean not = ++p < pattern.length() && pattern.charAt(p) == '^', in = false;
            if (not) p++;
            for (int first = p; p < pattern.length() && (pattern.charAt(p) != ']' || p == first); p++) {
                char low = pattern.charAt(p), high = low;
                if (p + 2 < pattern.length() && pattern.charAt(p + 1) == '-' && pattern.charAt(p + 2) != ']') high = pattern.charAt(p += 2);
                in |= own >= low && own <= high;
            }
            if (in == not) return false;
        }
        return t == text.length();
    }
}
