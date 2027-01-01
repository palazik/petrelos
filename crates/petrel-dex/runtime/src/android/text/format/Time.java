// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.format;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

@Deprecated
public class Time {
    public static final String TIMEZONE_UTC = "UTC";
    public static final int EPOCH_JULIAN_DAY = 2440588, MONDAY_BEFORE_JULIAN_EPOCH = 2440585, SECOND = 1, MINUTE = 2, HOUR = 3, MONTH_DAY = 4, MONTH = 5,
        YEAR = 6, WEEK_DAY = 7, YEAR_DAY = 8, WEEK_NUM = 9, SUNDAY = 0, MONDAY = 1, TUESDAY = 2, WEDNESDAY = 3, THURSDAY = 4, FRIDAY = 5, SATURDAY = 6;

    public boolean allDay;
    public int second, minute, hour, monthDay, month, year, weekDay, yearDay, isDst;
    public long gmtoff;
    public String timezone;

    public Time(String zone) {
        if (zone == null) throw new NullPointerException("timezoneId is null!");
        clear(zone);
    }

    public Time() {
        this(TimeZone.getDefault().getID());
    }

    public Time(Time other) {
        set(other);
    }

    private Calendar calendar() {
        Calendar out = new GregorianCalendar(TimeZone.getTimeZone(timezone));
        out.clear();
        out.set(year, month, monthDay, hour, minute, second);
        return out;
    }

    private void take(Calendar from) {
        year = from.get(Calendar.YEAR);
        month = from.get(Calendar.MONTH);
        monthDay = from.get(Calendar.DATE);
        hour = from.get(Calendar.HOUR_OF_DAY);
        minute = from.get(Calendar.MINUTE);
        second = from.get(Calendar.SECOND);
        weekDay = from.get(Calendar.DAY_OF_WEEK) - 1;
        yearDay = from.get(Calendar.DAY_OF_YEAR) - 1;
        isDst = from.get(Calendar.DST_OFFSET) != 0 ? 1 : 0;
        gmtoff = (from.get(Calendar.ZONE_OFFSET) + from.get(Calendar.DST_OFFSET)) / 1000;
    }

    public long normalize(boolean ignoreDst) {
        Calendar now = calendar();
        long out = now.getTimeInMillis();
        take(now);
        return out;
    }

    public void switchTimezone(String zone) {
        long time = toMillis(true);
        timezone = zone;
        set(time);
    }

    public int getActualMaximum(int field) {
        switch (field) {
            case SECOND: case MINUTE: return 59;
            case HOUR: return 23;
            case MONTH_DAY: return month == 1 ? leap() ? 29 : 28 : month == 3 || month == 5 || month == 8 || month == 10 ? 30 : 31;
            case MONTH: return 11;
            case YEAR: return 2037;
            case WEEK_DAY: return 6;
            case YEAR_DAY: return leap() ? 365 : 364;
            case WEEK_NUM: throw new RuntimeException("WEEK_NUM not implemented");
            default: throw new RuntimeException("bad field=" + field);
        }
    }

    private boolean leap() { return year % 4 == 0 && (year % 100 != 0 || year % 400 == 0); }

    public void clear(String zone) {
        if (zone == null) throw new NullPointerException("timezone is null!");
        timezone = zone;
        allDay = false;
        second = minute = hour = monthDay = month = year = weekDay = yearDay = 0;
        gmtoff = 0;
        isDst = -1;
    }

    public static int compare(Time a, Time b) { return Long.compare(a.toMillis(false), b.toMillis(false)); }

    private static String two(int value) { return value < 10 ? "0" + value : String.valueOf(value); }

    /** The signs of `strftime`. */
    public String format(String pattern) {
        StringBuilder out = new StringBuilder();
        java.text.DateFormatSymbols names = java.text.DateFormatSymbols.getInstance(Locale.getDefault());
        int half = hour % 12 == 0 ? 12 : hour % 12;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c != '%' || i + 1 == pattern.length()) {
                out.append(c);
                continue;
            }
            c = pattern.charAt(++i);
            boolean bare = c == '-' && i + 1 < pattern.length();
            if (bare) c = pattern.charAt(++i);
            switch (c) {
                case 'A': out.append(names.getWeekdays()[weekDay + 1]); break;
                case 'a': out.append(names.getShortWeekdays()[weekDay + 1]); break;
                case 'B': out.append(names.getMonths()[month]); break;
                case 'b': case 'h': out.append(names.getShortMonths()[month]); break;
                case 'C': out.append(two(year / 100)); break;
                case 'D': out.append(format("%m/%d/%y")); break;
                case 'd': out.append(bare ? "" + monthDay : two(monthDay)); break;
                case 'e': out.append(monthDay < 10 && !bare ? " " : "").append(monthDay); break;
                case 'F': out.append(format("%Y-%m-%d")); break;
                case 'H': out.append(bare ? "" + hour : two(hour)); break;
                case 'I': out.append(bare ? "" + half : two(half)); break;
                case 'j': out.append(String.format("%03d", yearDay + 1)); break;
                case 'k': out.append(hour < 10 && !bare ? " " : "").append(hour); break;
                case 'l': out.append(half < 10 && !bare ? " " : "").append(half); break;
                case 'M': out.append(bare ? "" + minute : two(minute)); break;
                case 'm': out.append(bare ? "" + (month + 1) : two(month + 1)); break;
                case 'n': out.append('\n'); break;
                case 'p': out.append(names.getAmPmStrings()[hour / 12]); break;
                case 'P': out.append(names.getAmPmStrings()[hour / 12].toLowerCase(Locale.ROOT)); break;
                case 'R': out.append(format("%H:%M")); break;
                case 'r': out.append(format("%I:%M:%S %p")); break;
                case 'S': out.append(bare ? "" + second : two(second)); break;
                case 's': out.append(toMillis(false) / 1000); break;
                case 'T': case 'X': out.append(format("%H:%M:%S")); break;
                case 't': out.append('\t'); break;
                case 'u': out.append(weekDay == 0 ? 7 : weekDay); break;
                case 'V': out.append(two(getWeekNumber())); break;
                case 'w': out.append(weekDay); break;
                case 'x': out.append(format("%m/%d/%Y")); break;
                case 'c': out.append(format("%a %b %e %H:%M:%S %Y")); break;
                case 'y': case 'g': out.append(two(year % 100)); break;
                case 'Y': case 'G': out.append(year); break;
                case 'Z': out.append(TimeZone.getTimeZone(timezone).getDisplayName(isDst > 0, TimeZone.SHORT)); break;
                case 'z': out.append(offset("")); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private String offset(String sign) {
        long minutes = Math.abs(gmtoff) / 60;
        return (gmtoff < 0 ? "-" : "+") + two((int) minutes / 60) + sign + two((int) minutes % 60);
    }

    public String toString() { return format("%Y%m%dT%H%M%S") + timezone + "(" + weekDay + "," + yearDay + "," + gmtoff + "," + isDst + "," + toMillis(false) / 1000 + ")"; }

    private static int read(String text, int at, int count) {
        int out = 0;
        for (int i = at; i < at + count; i++) {
            char c = i < text.length() ? text.charAt(i) : 0;
            if (c < '0' || c > '9') throw new android.util.TimeFormatException("Parse error at pos=" + i);
            out = out * 10 + c - '0';
        }
        return out;
    }

    /** As "20081013T160000Z". */
    public boolean parse(String text) {
        if (text == null) throw new NullPointerException("time string is null");
        if (text.length() < 8) throw new android.util.TimeFormatException("String is too short: \"" + text + "\" Expected at least 8 characters.");
        boolean utc = false;
        set(read(text, 6, 2), read(text, 4, 2) - 1, read(text, 0, 4));
        if (text.length() > 8) {
            if (text.length() < 15 || text.charAt(8) != 'T') throw new android.util.TimeFormatException("Unexpected character at pos=8");
            hour = read(text, 9, 2);
            minute = read(text, 11, 2);
            second = read(text, 13, 2);
            allDay = false;
            utc = text.length() > 15 && text.charAt(15) == 'Z';
        }
        if (utc) timezone = TIMEZONE_UTC;
        weekDay = yearDay = 0;
        isDst = -1;
        gmtoff = 0;
        return utc;
    }

    /** As "2008-10-13T16:00:00.000-07:00". */
    public boolean parse3339(String text) {
        if (text == null) throw new NullPointerException("time string is null");
        if (text.length() < 10) throw new android.util.TimeFormatException("String too short --- expected at least 10 characters.");
        set(read(text, 8, 2), read(text, 5, 2) - 1, read(text, 0, 4));
        if (text.length() < 19) return false;
        allDay = false;
        hour = read(text, 11, 2);
        minute = read(text, 14, 2);
        second = read(text, 17, 2);
        int at = 19;
        if (at < text.length() && text.charAt(at) == '.') while (++at < text.length() && Character.isDigit(text.charAt(at))) continue;
        boolean utc = at < text.length();
        if (utc && text.charAt(at) != 'Z') {
            int away = read(text, at + 1, 2) * 60 + read(text, at + 4, 2);
            minute += text.charAt(at) == '-' ? away : -away;
        }
        if (utc) {
            timezone = TIMEZONE_UTC;
            normalize(false);
        }
        return utc;
    }

    public static String getCurrentTimezone() { return TimeZone.getDefault().getID(); }
    public void setToNow() { set(System.currentTimeMillis()); }
    public long toMillis(boolean ignoreDst) { return calendar().getTimeInMillis(); }

    public void set(long millis) {
        allDay = false;
        Calendar at = new GregorianCalendar(TimeZone.getTimeZone(timezone));
        at.setTimeInMillis(millis);
        take(at);
    }

    public String format2445() { return format(allDay ? "%Y%m%d" : TIMEZONE_UTC.equals(timezone) ? "%Y%m%dT%H%M%SZ" : "%Y%m%dT%H%M%S"); }

    public void set(Time other) {
        timezone = other.timezone;
        allDay = other.allDay;
        second = other.second;
        minute = other.minute;
        hour = other.hour;
        monthDay = other.monthDay;
        month = other.month;
        year = other.year;
        weekDay = other.weekDay;
        yearDay = other.yearDay;
        isDst = other.isDst;
        gmtoff = other.gmtoff;
    }

    public void set(int second, int minute, int hour, int monthDay, int month, int year) {
        allDay = false;
        this.second = second;
        this.minute = minute;
        this.hour = hour;
        this.monthDay = monthDay;
        this.month = month;
        this.year = year;
        weekDay = yearDay = 0;
        isDst = -1;
        gmtoff = 0;
    }

    public void set(int monthDay, int month, int year) {
        set(0, 0, 0, monthDay, month, year);
        allDay = true;
    }

    public boolean before(Time other) { return compare(this, other) < 0; }
    public boolean after(Time other) { return compare(this, other) > 0; }

    /** The week with the first Thursday is the first one. */
    public int getWeekNumber() {
        int thursday = yearDay + 3 - (weekDay + 6) % 7;
        if (thursday >= 0 && thursday <= (leap() ? 365 : 364)) return thursday / 7 + 1;
        Time near = new Time(this);
        near.monthDay += 3 - (weekDay + 6) % 7;
        near.normalize(true);
        return near.yearDay / 7 + 1;
    }

    public String format3339(boolean allDay) {
        if (allDay) return format("%Y-%m-%d");
        return format("%Y-%m-%dT%H:%M:%S.000") + (TIMEZONE_UTC.equals(timezone) ? "Z" : offset(":"));
    }

    public static boolean isEpoch(Time time) { return getJulianDay(time.toMillis(true), time.gmtoff) == EPOCH_JULIAN_DAY; }
    public static int getJulianDay(long millis, long gmtoff) { return (int) Math.floorDiv(millis + gmtoff * 1000, DateUtils.DAY_IN_MILLIS) + EPOCH_JULIAN_DAY; }

    public long setJulianDay(int day) {
        long millis = (day - EPOCH_JULIAN_DAY) * DateUtils.DAY_IN_MILLIS;
        set(millis);
        monthDay += day - getJulianDay(millis, gmtoff);
        hour = minute = second = 0;
        return normalize(true);
    }

    public static int getWeeksSinceEpochFromJulianDay(int day, int firstDay) {
        int diff = THURSDAY - firstDay;
        if (diff < 0) diff += 7;
        return (day - (EPOCH_JULIAN_DAY - diff)) / 7;
    }

    public static int getJulianMondayFromWeeksSinceEpoch(int week) { return MONDAY_BEFORE_JULIAN_EPOCH + week * 7; }
}
