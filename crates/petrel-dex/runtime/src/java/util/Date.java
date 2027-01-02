// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.text.SimpleDateFormat;

public class Date implements java.io.Serializable, Cloneable, Comparable<Date> {
    private long time;

    public Date() {
        this(System.currentTimeMillis());
    }

    public Date(long time) {
        this.time = time;
    }

    public Date(int year, int month, int day) {
        this(year, month, day, 0, 0, 0);
    }

    public Date(int year, int month, int day, int hour, int minute) {
        this(year, month, day, hour, minute, 0);
    }

    public Date(int year, int month, int day, int hour, int minute, int second) {
        this(new GregorianCalendar(year + 1900, month, day, hour, minute, second).getTimeInMillis());
    }

    public long getTime() { return time; }
    public void setTime(long time) { this.time = time; }
    public boolean before(Date other) { return time < other.time; }
    public boolean after(Date other) { return time > other.time; }
    public int compareTo(Date other) { return Long.compare(time, other.time); }
    public boolean equals(Object other) { return other instanceof Date && ((Date) other).time == time; }
    public int hashCode() { return Long.hashCode(time); }
    public Object clone() { return new Date(time); }

    private int part(int field) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(time);
        return calendar.get(field);
    }

    private void setPart(int field, int value) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(time);
        calendar.set(field, value);
        time = calendar.getTimeInMillis();
    }

    public int getYear() { return part(Calendar.YEAR) - 1900; }
    public int getMonth() { return part(Calendar.MONTH); }
    public int getDate() { return part(Calendar.DATE); }
    public int getDay() { return part(Calendar.DAY_OF_WEEK) - 1; }
    public int getHours() { return part(Calendar.HOUR_OF_DAY); }
    public int getMinutes() { return part(Calendar.MINUTE); }
    public int getSeconds() { return part(Calendar.SECOND); }
    public static Date from(java.time.Instant instant) {
        try {
            return new Date(instant.toEpochMilli());
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public java.time.Instant toInstant() { return java.time.Instant.ofEpochMilli(time); }
    public int getTimezoneOffset() { return -TimeZone.getDefault().getOffset(time) / 60000; }
    public void setYear(int value) { setPart(Calendar.YEAR, value + 1900); }
    public void setMonth(int value) { setPart(Calendar.MONTH, value); }
    public void setDate(int value) { setPart(Calendar.DATE, value); }
    public void setHours(int value) { setPart(Calendar.HOUR_OF_DAY, value); }
    public void setMinutes(int value) { setPart(Calendar.MINUTE, value); }
    public void setSeconds(int value) { setPart(Calendar.SECOND, value); }
    public String toString() { return new SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US).format(this); }
    public String toLocaleString() { return java.text.DateFormat.getDateTimeInstance().format(this); }
    public static long UTC(int year, int month, int day, int hour, int minute, int second) {
        GregorianCalendar all = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        all.clear();
        all.set(year + 1900, month, day, hour, minute, second);
        return all.getTimeInMillis();
    }

    public Date(String text) { this(parse(text)); }

    public String toGMTString() {
        SimpleDateFormat out = new SimpleDateFormat("d MMM yyyy HH:mm:ss 'GMT'", Locale.US);
        out.setTimeZone(TimeZone.getTimeZone("UTC"));
        return out.format(this);
    }

    private static final String[] WORDS = {"am", "pm", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december", "gmt", "ut", "utc", "est", "edt", "cst", "cdt", "mst", "mdt", "pst", "pdt"};
    private static final int[] WEST = {0, 0, 0, 5, 4, 6, 5, 7, 6, 8, 7};

    /** Reads dates in many ways. Each number is what the sign after it says, or else the first thing that is still open. */
    public static long parse(String text) {
        IllegalArgumentException bad = new IllegalArgumentException();
        if (text == null) throw bad;
        int year = Integer.MIN_VALUE, month = -1, day = -1, hour = -1, minute = -1, second = -1, zone = Integer.MIN_VALUE, at = 0, length = text.length();
        char before = 0;
        while (at < length) {
            char c = text.charAt(at++);
            if (c <= ' ' || c == ',') {
                before = before == '+' || before == '-' ? 0 : before;
            } else if (c == '(') {
                for (int depth = 1; at < length && depth > 0; at++) depth += text.charAt(at) == '(' ? 1 : text.charAt(at) == ')' ? -1 : 0;
            } else if (c >= '0' && c <= '9') {
                int n = c - '0';
                while (at < length && text.charAt(at) >= '0' && text.charAt(at) <= '9') n = n * 10 + text.charAt(at++) - '0';
                char after = at < length ? text.charAt(at) : ' ';
                if (before == '+' || before == '-' && year != Integer.MIN_VALUE) {
                    if (zone != 0 && zone != Integer.MIN_VALUE) throw bad;
                    int minutes = n < 24 ? n * 60 : n % 100 + n / 100 * 60;
                    if (after == ':' && n < 24 && at + 2 < length + 1) {
                        int part = 0;
                        at++;
                        while (at < length && text.charAt(at) >= '0' && text.charAt(at) <= '9') part = part * 10 + text.charAt(at++) - '0';
                        minutes += part;
                    }
                    zone = before == '+' ? -minutes : minutes;
                } else if (n >= 70) {
                    if (year != Integer.MIN_VALUE || !(after <= ' ' || after == ',' || after == '/')) throw bad;
                    year = n;
                } else if (after == ':') {
                    if (hour < 0) hour = n;
                    else if (minute < 0) minute = n;
                    else throw bad;
                } else if (after == '/') {
                    if (month < 0) month = n - 1;
                    else if (day < 0) day = n;
                    else throw bad;
                } else if (after > ' ' && after != ',' && after != '-') {
                    throw bad;
                } else if (hour >= 0 && minute < 0) {
                    minute = n;
                } else if (minute >= 0 && second < 0) {
                    second = n;
                } else if (day < 0) {
                    day = n;
                } else if (year == Integer.MIN_VALUE && month >= 0) {
                    year = n;
                } else {
                    throw bad;
                }
                before = 0;
            } else if (c == '/' || c == ':' || c == '+' || c == '-') {
                before = c;
            } else {
                int start = at - 1;
                while (at < length && Character.isLetter(text.charAt(at))) at++;
                String word = text.substring(start, at).toLowerCase(Locale.ROOT);
                int which = WORDS.length - 1;
                while (word.length() > 1 && which >= 0 && !WORDS[which].startsWith(word)) which--;
                if (word.length() < 2 || which < 0) throw bad;
                if (which < 2) {
                    if (hour < 1 || hour > 12) throw bad;
                    hour = hour % 12 + 12 * which;
                } else if (which >= 21) {
                    zone = WEST[which - 21] * 60;
                } else if (which >= 9) {
                    if (month >= 0) throw bad;
                    month = which - 9;
                }
                before = 0;
            }
        }
        if (year == Integer.MIN_VALUE || month < 0 || day < 0) throw bad;
        if (year < 100) {
            // A short year is the one within eighty years back and twenty ahead.
            int first = new Date().getYear() + 1900 - 80;
            year += first / 100 * 100;
            if (year < first) year += 100;
        }
        hour = Math.max(hour, 0);
        minute = Math.max(minute, 0);
        second = Math.max(second, 0);
        return zone == Integer.MIN_VALUE ? new Date(year - 1900, month, day, hour, minute, second).getTime() : UTC(year - 1900, month, day, hour, minute, second) + zone * 60000L;
    }
}
