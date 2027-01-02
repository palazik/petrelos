// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** A distance to Greenwich, and perhaps a summer time by a rule. */
public class SimpleTimeZone extends TimeZone {
    public static final int WALL_TIME = 0, STANDARD_TIME = 1, UTC_TIME = 2;
    private static final int HOUR = 3600000, DAY = 86400000;

    private int offset, saving = HOUR, firstYear;
    /** Month, day, day of the week, time and its kind. A day of the week below 0 means: the first one from that day on. */
    private int[] start, end;

    public SimpleTimeZone(int offset, String id) {
        this.offset = offset;
        setID(id);
    }

    public SimpleTimeZone(int offset, String id, int month, int day, int weekday, int time, int endMonth, int endDay, int endWeekday, int endTime) { this(offset, id, month, day, weekday, time, WALL_TIME, endMonth, endDay, endWeekday, endTime, WALL_TIME, HOUR); }
    public SimpleTimeZone(int offset, String id, int month, int day, int weekday, int time, int endMonth, int endDay, int endWeekday, int endTime, int saving) { this(offset, id, month, day, weekday, time, WALL_TIME, endMonth, endDay, endWeekday, endTime, WALL_TIME, saving); }

    public SimpleTimeZone(int offset, String id, int month, int day, int weekday, int time, int kind, int endMonth, int endDay, int endWeekday, int endTime, int endKind, int saving) {
        this(offset, id);
        start = rule(month, day, weekday, time, kind);
        end = rule(endMonth, endDay, endWeekday, endTime, endKind);
        setDSTSavings(saving);
    }

    private static int[] rule(int month, int day, int weekday, int time, int kind) {
        if (day == 0) return null;
        if (month < 0 || month > 11) throw new IllegalArgumentException("Illegal start month " + month);
        if (time < 0 || time > DAY) throw new IllegalArgumentException("Illegal start time " + time);
        return new int[] {month, day, weekday, time, kind};
    }

    public void setStartYear(int year) { firstYear = year; }
    public void setStartRule(int month, int day, int weekday, int time) { start = rule(month, day, weekday, time, WALL_TIME); }
    public void setStartRule(int month, int day, int time) { setStartRule(month, day, 0, time); }
    public void setStartRule(int month, int day, int weekday, int time, boolean after) { start = rule(month, after ? day : -day, -weekday, time, WALL_TIME); }
    public void setEndRule(int month, int day, int weekday, int time) { end = rule(month, day, weekday, time, WALL_TIME); }
    public void setEndRule(int month, int day, int time) { setEndRule(month, day, 0, time); }
    public void setEndRule(int month, int day, int weekday, int time, boolean after) { end = rule(month, after ? day : -day, -weekday, time, WALL_TIME); }

    public void setDSTSavings(int millis) {
        if (millis <= 0) throw new IllegalArgumentException("Illegal daylight saving value: " + millis);
        saving = millis;
    }

    public int getDSTSavings() { return start != null && end != null ? saving : 0; }
    public int getRawOffset() { return offset; }
    public void setRawOffset(int millis) { offset = millis; }
    public boolean useDaylightTime() { return start != null && end != null; }
    public boolean observesDaylightTime() { return useDaylightTime(); }
    public boolean inDaylightTime(Date date) { return getOffset(date.getTime()) != offset; }

    /** When this rule is met in that year, in the time of Greenwich. `ahead` is the summer time before it. */
    private long when(int[] rule, int year, int ahead) {
        java.time.LocalDate day;
        int date = rule[1], weekday = Math.abs(rule[2]);
        java.time.LocalDate first = java.time.LocalDate.of(year, rule[0] + 1, 1);
        if (weekday == 0) {
            day = first.plusDays(date - 1);
        } else if (rule[2] > 0) {
            // The first, second … or, below 0, the last one of them in the month.
            java.time.LocalDate from = date > 0 ? first : first.plusMonths(1).minusDays(1);
            int now = from.getDayOfWeek().getValue() % 7 + 1;
            day = date > 0 ? from.plusDays((weekday - now + 7) % 7 + (date - 1) * 7) : from.minusDays((now - weekday + 7) % 7 + (-date - 1) * 7);
        } else {
            // The first one from that day on, or the last one up to it.
            java.time.LocalDate from = first.plusDays(Math.abs(date) - 1);
            int now = from.getDayOfWeek().getValue() % 7 + 1;
            day = date > 0 ? from.plusDays((weekday - now + 7) % 7) : from.minusDays((now - weekday + 7) % 7);
        }
        return day.toEpochDay() * DAY + rule[3] - (rule[4] == UTC_TIME ? 0 : offset) - (rule[4] == WALL_TIME ? ahead : 0);
    }

    public int getOffset(long date) {
        if (!useDaylightTime()) return offset;
        int year = java.time.LocalDate.ofEpochDay(Math.floorDiv(date + offset, (long) DAY)).getYear();
        if (year < firstYear) return offset;
        long from = when(start, year, 0), to = when(end, year, saving);
        boolean summer = from <= to ? date >= from && date < to : date >= from || date < to;
        return summer ? offset + saving : offset;
    }

    public int getOffset(int era, int year, int month, int day, int weekday, int millis) {
        return getOffset(java.time.LocalDate.of(era == GregorianCalendar.BC ? 1 - year : year, month + 1, day).toEpochDay() * DAY + millis - offset);
    }

    public boolean hasSameRules(TimeZone other) {
        if (!(other instanceof SimpleTimeZone)) return false;
        SimpleTimeZone that = (SimpleTimeZone) other;
        return offset == that.offset && useDaylightTime() == that.useDaylightTime() && (!useDaylightTime() || saving == that.saving && firstYear == that.firstYear && Arrays.equals(start, that.start) && Arrays.equals(end, that.end));
    }

    public boolean equals(Object other) { return other instanceof SimpleTimeZone && getID().equals(((SimpleTimeZone) other).getID()) && hasSameRules((SimpleTimeZone) other); }
    public int hashCode() { return offset ^ Arrays.hashCode(start) ^ Arrays.hashCode(end); }
    public String toString() { return "java.util.SimpleTimeZone[id=" + getID() + ",offset=" + offset + ",dstSavings=" + saving + ",useDaylight=" + useDaylightTime() + "]"; }
}
