// SPDX-License-Identifier: GPL-3.0-or-later
package java.sql;

public class Time extends java.util.Date {
    public Time(long time) { super(time); }
    @Deprecated public Time(int hour, int minute, int second) { super(70, 0, 1, hour, minute, second); }
    public void setTime(long time) { super.setTime(time); }

    public static Time valueOf(String text) {
        if (text == null) throw new IllegalArgumentException();
        String[] parts = text.split(":", -1);
        if (parts.length != 3) throw new IllegalArgumentException();
        return new Time(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    public static Time valueOf(java.time.LocalTime time) { return new Time(time.getHour(), time.getMinute(), time.getSecond()); }
    public java.time.LocalTime toLocalTime() { return java.time.LocalTime.of(getHours(), getMinutes(), getSeconds(), (int) Math.floorMod(getTime(), 1000L) * 1000000); }
    public java.time.Instant toInstant() { throw new UnsupportedOperationException(); }
    public int getYear() { throw new IllegalArgumentException(); }
    public int getMonth() { throw new IllegalArgumentException(); }
    public int getDay() { throw new IllegalArgumentException(); }
    public int getDate() { throw new IllegalArgumentException(); }
    public void setYear(int value) { throw new IllegalArgumentException(); }
    public void setMonth(int value) { throw new IllegalArgumentException(); }
    public void setDate(int value) { throw new IllegalArgumentException(); }
    public String toString() { return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", getHours(), getMinutes(), getSeconds()); }
}
