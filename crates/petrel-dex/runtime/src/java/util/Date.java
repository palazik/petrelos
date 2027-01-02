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
}
