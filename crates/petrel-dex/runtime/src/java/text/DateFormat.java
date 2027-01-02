// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public abstract class DateFormat extends Format {
    public static final int FULL = 0, LONG = 1, MEDIUM = 2, SHORT = 3, DEFAULT = MEDIUM;
    private static final String[] DATES = {"EEEE, MMMM d, yyyy", "MMMM d, yyyy", "MMM d, yyyy", "M/d/yy"};
    private static final String[] TIMES = {"h:mm:ss a z", "h:mm:ss a z", "h:mm:ss a", "h:mm a"};

    protected Calendar calendar;
    protected NumberFormat numberFormat;

    protected DateFormat() {}

    public static final DateFormat getInstance() { return getDateTimeInstance(SHORT, SHORT); }
    public static final DateFormat getDateInstance() { return getDateInstance(DEFAULT); }
    public static final DateFormat getDateInstance(int style) { return getDateInstance(style, Locale.getDefault()); }
    public static final DateFormat getDateInstance(int style, Locale locale) { return new SimpleDateFormat(DATES[style], locale); }
    public static final DateFormat getTimeInstance() { return getTimeInstance(DEFAULT); }
    public static final DateFormat getTimeInstance(int style) { return getTimeInstance(style, Locale.getDefault()); }
    public static final DateFormat getTimeInstance(int style, Locale locale) { return new SimpleDateFormat(TIMES[style], locale); }
    public static final DateFormat getDateTimeInstance() { return getDateTimeInstance(DEFAULT, DEFAULT); }
    public static final DateFormat getDateTimeInstance(int date, int time) { return getDateTimeInstance(date, time, Locale.getDefault()); }

    public static final DateFormat getDateTimeInstance(int date, int time, Locale locale) {
        return new SimpleDateFormat(DATES[date] + (date < 2 ? " 'at' " : date == 2 ? ", " : ", ") + TIMES[time], locale);
    }

    public abstract StringBuffer format(Date date, StringBuffer out, FieldPosition place);
    public abstract Date parse(String text, ParsePosition place);
    public final String format(Date date) { return format(date, new StringBuffer(), new FieldPosition(0)).toString(); }
    public Object parseObject(String text, ParsePosition place) { return parse(text, place); }

    public final StringBuffer format(Object value, StringBuffer out, FieldPosition place) {
        if (value instanceof Number) value = new Date(((Number) value).longValue());
        if (!(value instanceof Date)) throw new IllegalArgumentException("Cannot format given Object as a Date");
        return format((Date) value, out, place);
    }

    public Date parse(String text) throws ParseException {
        ParsePosition place = new ParsePosition(0);
        Date date = parse(text, place);
        if (date == null) throw new ParseException("Unparseable date: \"" + text + "\"", Math.max(0, place.error));
        return date;
    }

    public Calendar getCalendar() { return calendar; }
    public void setCalendar(Calendar calendar) { this.calendar = calendar; }
    public TimeZone getTimeZone() { return calendar.getTimeZone(); }
    public void setTimeZone(TimeZone zone) { calendar.setTimeZone(zone); }
    public boolean isLenient() { return calendar.isLenient(); }
    public void setLenient(boolean on) { calendar.setLenient(on); }

    public Object clone() {
        DateFormat copy = (DateFormat) super.clone();
        copy.calendar = (Calendar) calendar.clone();
        return copy;
    }
    public static final int ERA_FIELD = 0, YEAR_FIELD = 1, MONTH_FIELD = 2, DATE_FIELD = 3, HOUR_OF_DAY1_FIELD = 4, HOUR_OF_DAY0_FIELD = 5, MINUTE_FIELD = 6, SECOND_FIELD = 7, MILLISECOND_FIELD = 8, DAY_OF_WEEK_FIELD = 9,
        DAY_OF_YEAR_FIELD = 10, DAY_OF_WEEK_IN_MONTH_FIELD = 11, WEEK_OF_YEAR_FIELD = 12, WEEK_OF_MONTH_FIELD = 13, AM_PM_FIELD = 14, HOUR1_FIELD = 15, HOUR0_FIELD = 16, TIMEZONE_FIELD = 17;
    public void setNumberFormat(NumberFormat format) { numberFormat = format; }
    public NumberFormat getNumberFormat() { return numberFormat == null ? numberFormat = NumberFormat.getIntegerInstance() : numberFormat; }
    public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
}
