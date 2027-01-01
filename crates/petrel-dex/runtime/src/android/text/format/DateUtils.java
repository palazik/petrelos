// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.format;

import android.content.Context;
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Formatter;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

public class DateUtils {
    public static final long SECOND_IN_MILLIS = 1000, MINUTE_IN_MILLIS = 60000, HOUR_IN_MILLIS = 3600000, DAY_IN_MILLIS = 86400000,
        WEEK_IN_MILLIS = 604800000, YEAR_IN_MILLIS = 31449600000L;
    public static final int FORMAT_SHOW_TIME = 1, FORMAT_SHOW_WEEKDAY = 2, FORMAT_SHOW_YEAR = 4, FORMAT_NO_YEAR = 8, FORMAT_SHOW_DATE = 16,
        FORMAT_NO_MONTH_DAY = 32, FORMAT_12HOUR = 64, FORMAT_24HOUR = 128, FORMAT_CAP_AMPM = 256, FORMAT_NO_NOON = 512, FORMAT_CAP_NOON = 1024,
        FORMAT_NO_MIDNIGHT = 2048, FORMAT_CAP_MIDNIGHT = 4096, FORMAT_UTC = 8192, FORMAT_ABBREV_TIME = 16384, FORMAT_ABBREV_WEEKDAY = 32768,
        FORMAT_ABBREV_MONTH = 65536, FORMAT_NUMERIC_DATE = 131072, FORMAT_ABBREV_RELATIVE = 262144, FORMAT_ABBREV_ALL = 524288,
        FORMAT_CAP_NOON_MIDNIGHT = 5120, FORMAT_NO_NOON_MIDNIGHT = 2560;
    public static final String HOUR_MINUTE_24 = "%H:%M", MONTH_FORMAT = "%B", ABBREV_MONTH_FORMAT = "%b", NUMERIC_MONTH_FORMAT = "%m", MONTH_DAY_FORMAT = "%-d",
        YEAR_FORMAT = "%Y", YEAR_FORMAT_TWO_DIGITS = "%g", WEEKDAY_FORMAT = "%A", ABBREV_WEEKDAY_FORMAT = "%a";
    public static final int[] sameYearTable = null, sameMonthTable = null;
    public static final int LENGTH_LONG = 10, LENGTH_MEDIUM = 20, LENGTH_SHORT = 30, LENGTH_SHORTER = 40, LENGTH_SHORTEST = 50;

    private static DateFormatSymbols names() { return DateFormatSymbols.getInstance(Locale.getDefault()); }

    private static String shorter(String[] full, String[] brief, int at, int length) {
        return length == LENGTH_LONG ? full[at] : length == LENGTH_SHORTEST ? brief[at].substring(0, 1) : length == LENGTH_SHORTER && brief.length == 8 ? brief[at].substring(0, 2) : brief[at];
    }

    @Deprecated
    public static String getDayOfWeekString(int day, int length) { return shorter(names().getWeekdays(), names().getShortWeekdays(), day, length); }
    @Deprecated
    public static String getAMPMString(int half) { return names().getAmPmStrings()[half - Calendar.AM]; }
    @Deprecated
    public static String getMonthString(int month, int length) { return shorter(names().getMonths(), names().getShortMonths(), month, length); }

    public static CharSequence getRelativeTimeSpanString(long time) { return getRelativeTimeSpanString(time, System.currentTimeMillis(), MINUTE_IN_MILLIS); }
    public static CharSequence getRelativeTimeSpanString(long time, long now, long least) { return getRelativeTimeSpanString(time, now, least, FORMAT_SHOW_DATE | FORMAT_SHOW_YEAR | FORMAT_ABBREV_MONTH); }

    private static String away(long count, String one, String brief, boolean past, boolean abbreviated) {
        String unit = abbreviated ? brief : count == 1 ? one : one + "s";
        return past ? count + " " + unit + " ago" : "in " + count + " " + unit;
    }

    private static long days(long a, long b) {
        TimeZone zone = TimeZone.getDefault();
        return Math.floorDiv(b + zone.getOffset(b), DAY_IN_MILLIS) - Math.floorDiv(a + zone.getOffset(a), DAY_IN_MILLIS);
    }

    public static CharSequence getRelativeTimeSpanString(long time, long now, long least, int flags) {
        boolean brief = (flags & (FORMAT_ABBREV_RELATIVE | FORMAT_ABBREV_ALL)) != 0, past = now >= time;
        long far = Math.abs(now - time);
        if (far < MINUTE_IN_MILLIS && least < MINUTE_IN_MILLIS) return away(far / SECOND_IN_MILLIS, "second", "sec.", past, brief);
        if (far < HOUR_IN_MILLIS && least < HOUR_IN_MILLIS) return away(far / MINUTE_IN_MILLIS, "minute", "min.", past, brief);
        if (far < DAY_IN_MILLIS && least < DAY_IN_MILLIS) return away(far / HOUR_IN_MILLIS, "hour", "hr.", past, brief);
        if (far < WEEK_IN_MILLIS && least < WEEK_IN_MILLIS) {
            long days = Math.abs(days(time, now));
            return days == 0 ? "Today" : days == 1 ? past ? "Yesterday" : "Tomorrow" : away(days, "day", "day" + (days == 1 ? "" : "s"), past, false);
        }
        return formatDateRange(null, time, time, flags);
    }

    public static CharSequence getRelativeDateTimeString(Context context, long time, long least, long until, int flags) {
        long now = System.currentTimeMillis(), far = Math.abs(now - time);
        String clock = formatDateRange(context, time, time, FORMAT_SHOW_TIME);
        if (until > WEEK_IN_MILLIS) until = WEEK_IN_MILLIS;
        else if (until <= 0) until = DAY_IN_MILLIS;
        CharSequence day = far < until ? getRelativeTimeSpanString(time, now, least, flags) : formatDateRange(context, time, time, (flags & ~FORMAT_SHOW_TIME) | FORMAT_SHOW_DATE);
        return day + ", " + clock;
    }

    public static CharSequence getRelativeTimeSpanString(Context context, long time, boolean preposition) {
        long now = System.currentTimeMillis();
        Calendar a = new GregorianCalendar(), b = new GregorianCalendar();
        a.setTimeInMillis(now);
        b.setTimeInMillis(time);
        boolean today = days(time, now) == 0;
        int flags = today ? FORMAT_SHOW_TIME : a.get(Calendar.YEAR) != b.get(Calendar.YEAR) ? FORMAT_SHOW_DATE | FORMAT_SHOW_YEAR | FORMAT_NUMERIC_DATE : FORMAT_SHOW_DATE | FORMAT_ABBREV_MONTH;
        return (preposition ? today ? "at " : "on " : "") + formatDateRange(context, time, time, flags);
    }

    public static CharSequence getRelativeTimeSpanString(Context context, long time) { return getRelativeTimeSpanString(context, time, false); }
    public static CharSequence formatDuration(long millis) { return formatDuration(millis, LENGTH_LONG); }

    public static CharSequence formatDuration(long millis, int length) {
        boolean full = length == LENGTH_LONG;
        long count = (millis + HOUR_IN_MILLIS / 2) / HOUR_IN_MILLIS;
        String one = "hour", brief = length >= LENGTH_SHORTEST ? "h" : "hr";
        if (millis < MINUTE_IN_MILLIS) {
            count = (millis + 500) / SECOND_IN_MILLIS;
            one = "second";
            brief = length >= LENGTH_SHORTEST ? "s" : "sec";
        } else if (millis < HOUR_IN_MILLIS) {
            count = (millis + 30000) / MINUTE_IN_MILLIS;
            one = "minute";
            brief = length >= LENGTH_SHORTEST ? "m" : "min";
        }
        return full ? count + " " + one + (count == 1 ? "" : "s") : count + (length >= LENGTH_SHORTEST ? "" : " ") + brief;
    }

    public static String formatElapsedTime(long seconds) { return formatElapsedTime(null, seconds); }

    private static void two(StringBuilder out, long value) { (value < 10 ? out.append('0') : out).append(value); }

    public static String formatElapsedTime(StringBuilder reuse, long all) {
        StringBuilder out = reuse == null ? new StringBuilder(8) : reuse;
        out.setLength(0);
        long hours = all / 3600, minutes = all / 60 % 60, seconds = all % 60;
        if (hours > 0) {
            out.append(hours).append(':');
            two(out, minutes);
        } else {
            two(out, minutes);
        }
        out.append(':');
        two(out, seconds);
        return out.toString();
    }

    public static final CharSequence formatSameDayTime(long then, long now, int dateStyle, int timeStyle) {
        java.text.DateFormat format = days(then, now) == 0 ? java.text.DateFormat.getTimeInstance(timeStyle) : java.text.DateFormat.getDateInstance(dateStyle);
        return format.format(new java.util.Date(then));
    }

    public static boolean isToday(long when) { return days(when, System.currentTimeMillis()) == 0; }
    public static String formatDateRange(Context context, long from, long to, int flags) { return formatDateRange(context, new Formatter(new StringBuilder(50), Locale.getDefault()), from, to, flags).toString(); }
    public static Formatter formatDateRange(Context context, Formatter out, long from, long to, int flags) { return formatDateRange(context, out, from, to, flags, null); }

    public static Formatter formatDateRange(Context context, Formatter out, long from, long to, int flags, String zone) {
        if (zone == null && (flags & FORMAT_UTC) != 0) zone = "UTC";
        TimeZone in = zone == null ? TimeZone.getDefault() : TimeZone.getTimeZone(zone);
        Calendar a = new GregorianCalendar(in), b = new GregorianCalendar(in), now = new GregorianCalendar(in);
        a.setTimeInMillis(from);
        b.setTimeInMillis(to);
        // Until midnight is still the day before.
        if (to > from && (flags & FORMAT_SHOW_TIME) == 0 && b.get(Calendar.HOUR_OF_DAY) == 0 && b.get(Calendar.MINUTE) == 0) b.setTimeInMillis(to - 1);
        boolean sameYear = a.get(Calendar.YEAR) == b.get(Calendar.YEAR), sameMonth = sameYear && a.get(Calendar.MONTH) == b.get(Calendar.MONTH);
        boolean sameDay = sameMonth && a.get(Calendar.DATE) == b.get(Calendar.DATE), time = (flags & FORMAT_SHOW_TIME) != 0;
        boolean date = (flags & (FORMAT_SHOW_DATE | FORMAT_SHOW_WEEKDAY | FORMAT_SHOW_YEAR)) != 0 || !time || !sameDay;
        Locale locale = Locale.getDefault();
        String days = date ? DateFormat.getBestDateTimePattern(locale, skeleton(flags, !sameYear || a.get(Calendar.YEAR) != now.get(Calendar.YEAR), date && !sameDay)) : "";
        boolean late = (flags & FORMAT_24HOUR) != 0 || (flags & FORMAT_12HOUR) == 0 && (context == null ? DateFormat.is24HourLocale(locale) : DateFormat.is24HourFormat(context));
        String clock = time ? late ? "HH:mm" : "h:mm a" : "";
        String first = days.isEmpty() ? "" : DateFormat.format(days, a).toString(), last = days.isEmpty() ? "" : DateFormat.format(days, b).toString();
        String text;
        if (!time) {
            text = sameDay || first.equals(last) ? first : first + " \u2013 " + last;
        } else {
            String one = clock(clock, a, flags), two = clock(clock, b, flags);
            String whole = first.isEmpty() ? one : first + ", " + one;
            text = from == to ? whole : sameDay ? whole + " \u2013 " + two : whole + " \u2013 " + last + ", " + two;
        }
        out.format("%s", text);
        return out;
    }

    private static String clock(String pattern, Calendar at, int flags) {
        // A full hour may be said without its minutes.
        if ((flags & (FORMAT_ABBREV_TIME | FORMAT_ABBREV_ALL)) != 0 && at.get(Calendar.MINUTE) == 0 && pattern.startsWith("h")) pattern = "h a";
        return DateFormat.format(pattern, at).toString();
    }

    private static String skeleton(int flags, boolean otherYear, boolean range) {
        StringBuilder out = new StringBuilder();
        boolean brief = (flags & FORMAT_ABBREV_ALL) != 0;
        boolean date = (flags & FORMAT_SHOW_DATE) != 0 || range || (flags & (FORMAT_SHOW_WEEKDAY | FORMAT_SHOW_YEAR)) == 0;
        if ((flags & FORMAT_SHOW_WEEKDAY) != 0) out.append(brief || (flags & FORMAT_ABBREV_WEEKDAY) != 0 ? "EEE" : "EEEE");
        if (date || (flags & FORMAT_SHOW_YEAR) != 0) {
            if ((flags & FORMAT_SHOW_YEAR) != 0 || (flags & FORMAT_NO_YEAR) == 0 && otherYear) out.append('y');
            out.append((flags & FORMAT_NUMERIC_DATE) != 0 ? "M" : brief || (flags & FORMAT_ABBREV_MONTH) != 0 ? "MMM" : "MMMM");
            if ((flags & FORMAT_NO_MONTH_DAY) == 0) out.append('d');
        }
        return out.toString();
    }

    public static String formatDateTime(Context context, long time, int flags) { return formatDateRange(context, time, time, flags); }
}
