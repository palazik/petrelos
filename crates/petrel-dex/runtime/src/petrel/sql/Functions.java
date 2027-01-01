// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/** What can be called in an expression. */
final class Functions {
    private Functions() {}

    /** Names with the fewest and the most values that they take. */
    private static final String[] ALL = {"abs 1 1", "changes 0 0", "char 0 99", "coalesce 2 99", "date 0 99", "datetime 0 99", "format 1 99", "glob 2 2", "hex 1 1",
        "ifnull 2 2", "iif 2 3", "instr 2 2", "julianday 0 99", "last_insert_rowid 0 0", "length 1 1", "like 2 3", "likelihood 2 2", "likely 1 1", "lower 1 1",
        "ltrim 1 2", "max 2 99", "min 2 99", "nullif 2 2", "printf 1 99", "quote 1 1", "random 0 0", "randomblob 1 1", "replace 3 3", "round 1 2", "rtrim 1 2",
        "sign 1 1", "sqlite_version 0 0", "strftime 1 99", "substr 2 3", "substring 2 3", "time 0 99", "total_changes 0 0", "trim 1 2", "typeof 1 1",
        "unicode 1 1", "unixepoch 0 99", "unlikely 1 1", "upper 1 1", "zeroblob 1 1"};
    private static final Random RANDOM = new Random();

    static void check(String name, int count) {
        for (String one : ALL) {
            if (!one.startsWith(name + " ")) continue;
            String[] parts = one.split(" ");
            if (count >= Integer.parseInt(parts[1]) && count <= Integer.parseInt(parts[2])) return;
            throw Expr.error("wrong number of arguments to function " + name + "()");
        }
        throw Expr.error("no such function: " + name);
    }

    static Object call(String name, ArrayList<Expr> args, Env env) {
        int count = args.size();
        switch (name) {
            case "coalesce": case "ifnull":
                for (Expr one : args) {
                    Object value = one.get(env);
                    if (value != null) return value;
                }
                return null;
            case "iif":
                if (Boolean.TRUE.equals(Values.truth(args.get(0).get(env)))) return args.get(1).get(env);
                return count > 2 ? args.get(2).get(env) : null;
            case "changes": return env.db.changes;
            case "total_changes": return env.db.allChanges;
            case "last_insert_rowid": return env.db.lastId;
            case "random": return RANDOM.nextLong();
            case "sqlite_version": return "3.22.0";
        }
        Object[] v = new Object[count];
        for (int i = 0; i < count; i++) v[i] = args.get(i).get(env);
        switch (name) {
            case "date": return Times.format("%Y-%m-%d", v, 0);
            case "time": return Times.format("%H:%M:%S", v, 0);
            case "datetime": return Times.format("%Y-%m-%d %H:%M:%S", v, 0);
            case "strftime": return v[0] == null ? null : Times.format(Values.text(v[0]), v, 1);
            case "julianday": return Times.julian(v, 0);
            case "unixepoch": {
                Object days = Times.julian(v, 0);
                return days == null ? null : (Object) Math.round(((Double) days - 2440587.5) * 86400);
            }
            case "char": {
                StringBuilder out = new StringBuilder();
                for (Object one : v) out.appendCodePoint(Values.number(one).intValue());
                return out.toString();
            }
            case "format": case "printf": return v[0] == null ? null : format(Values.text(v[0]), v);
            case "typeof": return v[0] == null ? "null" : v[0] instanceof Long ? "integer" : v[0] instanceof Double ? "real" : v[0] instanceof String ? "text" : "blob";
            case "quote": return v[0] == null ? "NULL" : v[0] instanceof byte[] ? "X'" + hex((byte[]) v[0]) + "'" : v[0] instanceof Number ? Values.text(v[0]) : "'" + ((String) v[0]).replace("'", "''") + "'";
            case "hex": return v[0] == null ? "" : hex(Values.blob(v[0]));
            case "nullif": return v[0] != null && v[1] != null && Values.compare(v[0], v[1], args.get(0).collation()) == 0 ? null : v[0];
            case "likely": case "unlikely": case "likelihood": return v[0];
            case "min": case "max": {
                Object best = null;
                for (Object one : v) {
                    if (one == null) return null;
                    int order = best == null ? 0 : Values.compare(one, best, args.get(0).collation());
                    if (best == null || (name.equals("min") ? order < 0 : order > 0)) best = one;
                }
                return best;
            }
        }
        for (Object one : v) if (one == null) return null;
        switch (name) {
            case "abs": {
                Number number = Values.number(v[0]);
                return number instanceof Long ? (Object) Math.abs(number.longValue()) : (Object) Math.abs(number.doubleValue());
            }
            case "sign": return (long) Math.signum(Values.number(v[0]).doubleValue());
            case "length": return v[0] instanceof byte[] ? ((byte[]) v[0]).length : signs(Values.text(v[0]));
            case "lower": return Values.lower(Values.text(v[0]));
            case "upper": {
                char[] out = Values.text(v[0]).toCharArray();
                for (int i = 0; i < out.length; i++) if (out[i] >= 'a' && out[i] <= 'z') out[i] -= 32;
                return new String(out);
            }
            case "trim": return trim(v, true, true);
            case "ltrim": return trim(v, true, false);
            case "rtrim": return trim(v, false, true);
            case "instr": return v[0] instanceof byte[] && v[1] instanceof byte[] ? Values.key(v[0], null).toString().indexOf(Values.key(v[1], null).toString().substring(1), 1) : Values.text(v[0]).indexOf(Values.text(v[1])) + 1L;
            case "replace": return Values.text(v[1]).isEmpty() ? Values.text(v[0]) : Values.text(v[0]).replace(Values.text(v[1]), Values.text(v[2]));
            case "substr": case "substring": return part(v);
            case "like": return Values.truth(Values.like(Values.text(v[0]), Values.text(v[1]), count > 2 ? Character.toLowerCase(Values.text(v[2]).charAt(0)) : -1));
            case "glob": return Values.truth(Values.glob(Values.text(v[0]), 0, Values.text(v[1]), 0));
            case "unicode": return Values.text(v[0]).isEmpty() ? null : (Object) (long) Values.text(v[0]).codePointAt(0);
            case "zeroblob": return new byte[Math.max(0, Values.number(v[0]).intValue())];
            case "randomblob": {
                byte[] out = new byte[Math.max(1, Values.number(v[0]).intValue())];
                RANDOM.nextBytes(out);
                return out;
            }
            case "round": {
                double value = Values.number(v[0]).doubleValue();
                int digits = count > 1 ? Math.max(0, Math.min(30, Values.number(v[1]).intValue())) : 0;
                if (Double.isInfinite(value) || Math.abs(value) > 4.5e15) return value;
                return new java.math.BigDecimal(Double.toString(value)).setScale(digits, java.math.RoundingMode.HALF_UP).doubleValue();
            }
        }
        throw Expr.error("no such function: " + name);
    }

    private static long signs(String text) { return text.codePointCount(0, text.length()); }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte one : bytes) out.append(Character.toUpperCase(Character.forDigit(one >> 4 & 15, 16))).append(Character.toUpperCase(Character.forDigit(one & 15, 16)));
        return out.toString();
    }

    private static String trim(Object[] v, boolean left, boolean right) {
        String text = Values.text(v[0]), signs = v.length > 1 ? Values.text(v[1]) : " ";
        int from = 0, to = text.length();
        while (left && from < to && signs.indexOf(text.charAt(from)) >= 0) from++;
        while (right && to > from && signs.indexOf(text.charAt(to - 1)) >= 0) to--;
        return text.substring(from, to);
    }

    /** Counts from 1, or from the end if the start is negative. */
    private static Object part(Object[] v) {
        byte[] bytes = v[0] instanceof byte[] ? (byte[]) v[0] : null;
        String text = bytes == null ? Values.text(v[0]) : null;
        long size = bytes != null ? bytes.length : signs(text), start = Values.number(v[1]).longValue(), count = v.length > 2 ? Values.number(v[2]).longValue() : Long.MAX_VALUE / 4;
        if (start < 0) start = size + start;
        else if (start > 0) start--;
        else if (count < Long.MAX_VALUE / 4) count--;
        long end = start + count;
        if (count < 0) {
            long swap = start;
            start = end;
            end = swap;
        }
        start = Math.max(0, Math.min(start, size));
        end = Math.max(start, Math.min(end, size));
        if (bytes != null) return java.util.Arrays.copyOfRange(bytes, (int) start, (int) end);
        return text.substring(text.offsetByCodePoints(0, (int) start), text.offsetByCodePoints(0, (int) end));
    }

    private static String format(String pattern, Object[] v) {
        StringBuilder out = new StringBuilder();
        int next = 1;
        for (int i = 0; i < pattern.length(); i++) {
            char sign = pattern.charAt(i);
            if (sign != '%') {
                out.append(sign);
                continue;
            }
            int start = i++;
            while (i < pattern.length() && "-+ 0#,.123456789l".indexOf(pattern.charAt(i)) >= 0) i++;
            if (i >= pattern.length()) break;
            char kind = pattern.charAt(i);
            if (kind == '%') {
                out.append('%');
                continue;
            }
            String look = pattern.substring(start, i).replace("l", "");
            Object value = next < v.length ? v[next++] : null;
            switch (kind) {
                case 'd': case 'i': case 'u': out.append(String.format(Locale.ROOT, look + "d", value == null ? 0 : Values.number(value).longValue())); break;
                case 'x': case 'X': case 'o': out.append(String.format(Locale.ROOT, look + kind, value == null ? 0 : Values.number(value).longValue())); break;
                case 'f': case 'e': case 'E': case 'g': case 'G': out.append(String.format(Locale.ROOT, look + kind, value == null ? 0 : Values.number(value).doubleValue())); break;
                case 'c': out.append(value == null || Values.text(value).isEmpty() ? "" : Values.text(value).substring(0, 1)); break;
                case 's': case 'z': out.append(String.format(Locale.ROOT, look + "s", value == null ? "" : Values.text(value))); break;
                case 'q': out.append(value == null ? "(NULL)" : Values.text(value).replace("'", "''")); break;
                case 'Q': out.append(value == null ? "NULL" : "'" + Values.text(value).replace("'", "''") + "'"); break;
                case 'w': out.append(value == null ? "(NULL)" : Values.text(value).replace("\"", "\"\"")); break;
                default: return out.toString();
            }
        }
        return out.toString();
    }
}
