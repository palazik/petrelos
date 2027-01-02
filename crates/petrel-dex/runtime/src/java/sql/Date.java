// SPDX-License-Identifier: GPL-3.0-or-later
package java.sql;

public class Date extends java.util.Date {
    public Date(long time) { super(time); }
    @Deprecated public Date(int year, int month, int day) { super(year, month, day); }
    public void setTime(long time) { super.setTime(time); }

    public static Date valueOf(String text) {
        if (text == null) throw new IllegalArgumentException();
        String[] parts = text.split("-", -1);
        if (parts.length != 3 || parts[0].length() != 4 || parts[1].isEmpty() || parts[1].length() > 2 || parts[2].isEmpty() || parts[2].length() > 2) throw new IllegalArgumentException();
        int month = Integer.parseInt(parts[1]), day = Integer.parseInt(parts[2]);
        if (month < 1 || month > 12 || day < 1 || day > 31) throw new IllegalArgumentException();
        return new Date(Integer.parseInt(parts[0]) - 1900, month - 1, day);
    }

    public static Date valueOf(java.time.LocalDate date) { return new Date(date.getYear() - 1900, date.getMonthValue() - 1, date.getDayOfMonth()); }
    public java.time.LocalDate toLocalDate() { return java.time.LocalDate.of(getYear() + 1900, getMonth() + 1, getDate()); }
    public java.time.Instant toInstant() { throw new UnsupportedOperationException(); }
    public int getHours() { throw new IllegalArgumentException(); }
    public int getMinutes() { throw new IllegalArgumentException(); }
    public int getSeconds() { throw new IllegalArgumentException(); }
    public void setHours(int value) { throw new IllegalArgumentException(); }
    public void setMinutes(int value) { throw new IllegalArgumentException(); }
    public void setSeconds(int value) { throw new IllegalArgumentException(); }
    public String toString() { return String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", getYear() + 1900, getMonth() + 1, getDate()); }
}
