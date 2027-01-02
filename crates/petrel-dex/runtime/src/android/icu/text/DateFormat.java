// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.text;

import android.icu.util.TimeZone;
import android.icu.util.ULocale;
import java.util.Date;
import java.util.Locale;

/** As in `java.text`, and by the fields that are wanted. */
public class DateFormat implements Cloneable {
    public static final int FULL = 0, LONG = 1, MEDIUM = 2, SHORT = 3, DEFAULT = 2, NONE = -1;
    public static final String YEAR = "y", MONTH = "LLLL", ABBR_MONTH = "LLL", DAY = "d", WEEKDAY = "cccc", ABBR_WEEKDAY = "ccc", MONTH_DAY = "MMMMd", ABBR_MONTH_DAY = "MMMd", YEAR_MONTH = "yMMMM",
        YEAR_ABBR_MONTH = "yMMM", YEAR_MONTH_DAY = "yMMMMd", YEAR_ABBR_MONTH_DAY = "yMMMd", MONTH_WEEKDAY_DAY = "MMMMEEEEd", ABBR_MONTH_WEEKDAY_DAY = "MMMEd", YEAR_MONTH_WEEKDAY_DAY = "yMMMMEEEEd",
        YEAR_ABBR_MONTH_WEEKDAY_DAY = "yMMMEd", HOUR = "j", HOUR24 = "H", MINUTE = "m", HOUR_MINUTE = "jm", HOUR24_MINUTE = "Hm", SECOND = "s", HOUR_MINUTE_SECOND = "jms", HOUR24_MINUTE_SECOND = "Hms";
    private final java.text.DateFormat own;

    DateFormat(java.text.DateFormat own) { this.own = own; }

    public static DateFormat getInstanceForSkeleton(String wanted) { return getInstanceForSkeleton(wanted, Locale.getDefault()); }
    public static DateFormat getInstanceForSkeleton(String wanted, ULocale locale) { return getInstanceForSkeleton(wanted, locale.toLocale()); }

    public static DateFormat getInstanceForSkeleton(String wanted, Locale locale) {
        return new DateFormat(new java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, wanted), locale));
    }

    public static DateFormat getPatternInstance(String wanted, Locale locale) { return getInstanceForSkeleton(wanted, locale); }
    public static DateFormat getDateInstance(int style, Locale locale) { return new DateFormat(java.text.DateFormat.getDateInstance(style, locale)); }
    public static DateFormat getDateInstance(int style, ULocale locale) { return getDateInstance(style, locale.toLocale()); }
    public static DateFormat getTimeInstance(int style, Locale locale) { return new DateFormat(java.text.DateFormat.getTimeInstance(style, locale)); }
    public static DateFormat getTimeInstance(int style, ULocale locale) { return getTimeInstance(style, locale.toLocale()); }
    public static DateFormat getDateTimeInstance(int date, int time, Locale locale) { return new DateFormat(java.text.DateFormat.getDateTimeInstance(date, time, locale)); }
    public final String format(Date date) { return own.format(date); }
    public final String format(Object date) { return own.format(date instanceof Number ? new Date(((Number) date).longValue()) : date); }
    public Date parse(String text) throws java.text.ParseException { return own.parse(text); }
    public void setTimeZone(TimeZone zone) { own.setTimeZone(zone.petrelOwn()); }
    public void setContext(DisplayContext context) {}
}
