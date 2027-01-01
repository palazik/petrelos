// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.Locale;
import java.util.TimeZone;

/** Dates and times in SQL. Inside they are milliseconds since 1970. */
final class Times {
    private Times() {}

    private static final long DAY = 86400000;

    private static long days(long year, long month, long day) {
        year += Math.floorDiv(month - 1, 12L);
        month = Math.floorMod(month - 1, 12L) + 1;
        long y = month <= 2 ? year - 1 : year, era = Math.floorDiv(y, 400L), of = y - era * 400;
        long inYear = (153 * (month + (month > 2 ? -3 : 9)) + 2) / 5 + day - 1;
        return era * 146097 + of * 365 + of / 4 - of / 100 + inYear - 719468;
    }

    /** Year, month and day. */
    private static long[] date(long days) {
        days += 719468;
        long era = Math.floorDiv(days, 146097L), of = days - era * 146097, year = (of - of / 1460 + of / 36524 - of / 146096) / 365;
        long rest = of - (365 * year + year / 4 - year / 100), month = (5 * rest + 2) / 153;
        return new long[] {year + era * 400 + (month >= 10 ? 1 : 0), month + (month < 10 ? 3 : -9), rest - (153 * month + 2) / 5 + 1};
    }

    private static Long number(String text, int from, int count) {
        if (from + count > text.length()) return null;
        long out = 0;
        for (int i = from; i < from + count; i++) {
            if (text.charAt(i) < '0' || text.charAt(i) > '9') return null;
            out = out * 10 + text.charAt(i) - '0';
        }
        return out;
    }

    private static Long parse(String text) {
        text = text.trim();
        if (text.equalsIgnoreCase("now")) return System.currentTimeMillis();
        long out = days(2000, 1, 1) * DAY;
        int at = 0;
        if (text.length() >= 10 && text.charAt(4) == '-' && text.charAt(7) == '-') {
            Long year = number(text, 0, 4), month = number(text, 5, 2), day = number(text, 8, 2);
            if (year == null || month == null || day == null || month < 1 || month > 12 || day < 1 || day > 31) return null;
            out = days(year, month, day) * DAY;
            at = 10;
            while (at < text.length() && (text.charAt(at) == ' ' || text.charAt(at) == 'T')) at++;
            if (at == text.length()) return out;
        }
        if (at + 5 <= text.length() && text.charAt(at + 2) == ':') {
            Long hour = number(text, at, 2), minute = number(text, at + 3, 2);
            if (hour == null || minute == null || hour > 24 || minute > 59) return null;
            out += hour * 3600000 + minute * 60000;
            at += 5;
            if (at < text.length() && text.charAt(at) == ':') {
                Long second = number(text, at + 1, 2);
                if (second == null) return null;
                out += second * 1000;
                at += 3;
                if (at < text.length() && text.charAt(at) == '.') {
                    int end = at + 1;
                    while (end < text.length() && text.charAt(end) >= '0' && text.charAt(end) <= '9') end++;
                    out += Math.round(Double.parseDouble("0" + text.substring(at, end)) * 1000);
                    at = end;
                }
            }
            String zone = text.substring(at).trim();
            if (zone.isEmpty() || zone.equalsIgnoreCase("z")) return out;
            Long hours = number(zone, 1, 2), minutes = number(zone, 4, 2);
            if (zone.length() != 6 || hours == null || minutes == null || zone.charAt(0) != '+' && zone.charAt(0) != '-') return null;
            long off = (hours * 60 + minutes) * 60000;
            return zone.charAt(0) == '+' ? out - off : out + off;
        }
        try {
            return fromJulian(Double.parseDouble(text));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long fromJulian(double days) { return Math.round((days - 2440587.5) * DAY); }

    private static Long change(long time, String what, Object first) {
        what = what.trim().toLowerCase(Locale.ROOT);
        long day = Math.floorDiv(time, DAY);
        long[] date = date(day);
        switch (what) {
            case "localtime": return time + TimeZone.getDefault().getOffset(time);
            case "utc": return time - TimeZone.getDefault().getOffset(time - TimeZone.getDefault().getRawOffset());
            case "unixepoch": return first instanceof Number || first instanceof String ? Math.round(Values.number(first).doubleValue() * 1000) : null;
            case "auto": case "julianday": case "subsec": case "subsecond": return time;
            case "start of day": return day * DAY;
            case "start of month": return days(date[0], date[1], 1) * DAY;
            case "start of year": return days(date[0], 1, 1) * DAY;
        }
        if (what.startsWith("weekday ")) {
            int wanted = Values.number(what.substring(8)).intValue();
            return time + Math.floorMod(wanted - Math.floorMod(day + 4, 7L), 7L) * DAY;
        }
        int space = what.indexOf(' ');
        if (space < 0) return null;
        double count;
        try {
            count = Double.parseDouble(what.substring(0, space));
        } catch (NumberFormatException e) {
            return null;
        }
        String unit = what.substring(space + 1).trim();
        if (unit.endsWith("s")) unit = unit.substring(0, unit.length() - 1);
        switch (unit) {
            case "day": return time + Math.round(count * DAY);
            case "hour": return time + Math.round(count * 3600000);
            case "minute": return time + Math.round(count * 60000);
            case "second": return time + Math.round(count * 1000);
            case "month": return days(date[0], date[1] + (long) count, date[2]) * DAY + Math.floorMod(time, DAY);
            case "year": return days(date[0] + (long) count, date[1], date[2]) * DAY + Math.floorMod(time, DAY);
        }
        return null;
    }

    private static Long time(Object[] v, int from) {
        if (v.length <= from) return System.currentTimeMillis();
        Long out = v[from] == null ? null : v[from] instanceof Number ? (Long) fromJulian(((Number) v[from]).doubleValue()) : parse(Values.text(v[from]));
        // A plain number of seconds is no day, but what follows may say so.
        if (out == null && v.length > from + 1 && v[from] != null) out = 0L;
        for (int i = from + 1; i < v.length && out != null; i++) out = v[i] == null ? null : change(out, Values.text(v[i]), v[from]);
        return out;
    }

    static Object julian(Object[] v, int from) {
        Long time = time(v, from);
        return time == null ? null : (Object) ((double) time / DAY + 2440587.5);
    }

    private static void two(StringBuilder out, long value) { out.append(value < 10 ? "0" : "").append(value); }

    static String format(String pattern, Object[] v, int from) {
        Long time = time(v, from);
        if (time == null) return null;
        long day = Math.floorDiv(time, DAY), rest = Math.floorMod(time, DAY);
        long[] date = date(day);
        long inYear = day - days(date[0], 1, 1), week = Math.floorMod(day + 4, 7L);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < pattern.length(); i++) {
            char sign = pattern.charAt(i);
            if (sign != '%' || i + 1 == pattern.length()) {
                out.append(sign);
                continue;
            }
            switch (pattern.charAt(++i)) {
                case 'Y': out.append(String.format(Locale.ROOT, "%04d", date[0])); break;
                case 'm': two(out, date[1]); break;
                case 'd': two(out, date[2]); break;
                case 'H': two(out, rest / 3600000); break;
                case 'M': two(out, rest / 60000 % 60); break;
                case 'S': two(out, rest / 1000 % 60); break;
                case 'f':
                    two(out, rest / 1000 % 60);
                    out.append(String.format(Locale.ROOT, ".%03d", rest % 1000));
                    break;
                case 's': out.append(Math.floorDiv(time, 1000L)); break;
                case 'j': out.append(String.format(Locale.ROOT, "%03d", inYear + 1)); break;
                case 'J': out.append(Values.real((double) time / DAY + 2440587.5)); break;
                case 'w': out.append(week); break;
                case 'W': two(out, (inYear + 7 - Math.floorMod(week - 1, 7L)) / 7); break;
                case '%': out.append('%'); break;
                default: return null;
            }
        }
        return out.toString();
    }
}
