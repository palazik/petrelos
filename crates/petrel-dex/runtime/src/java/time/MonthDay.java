// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;

import java.time.chrono.IsoChronology;
import java.time.format.*;
import java.time.temporal.*;

public final class MonthDay implements TemporalAccessor, TemporalAdjuster, Comparable<MonthDay>, java.io.Serializable {
    private static final DateTimeFormatter TEXT = new DateTimeFormatterBuilder().appendLiteral("--").appendValue(MONTH_OF_YEAR, 2).appendLiteral('-').appendValue(DAY_OF_MONTH, 2).toFormatter();

    private final int month, day;

    private MonthDay(int month, int day) {
        this.month = month;
        this.day = day;
    }

    public static MonthDay now() { return now(Clock.systemDefaultZone()); }
    public static MonthDay now(ZoneId zone) { return now(Clock.system(zone)); }
    public static MonthDay now(Clock clock) { return from(LocalDate.now(clock)); }
    public static MonthDay of(int month, int day) { return of(Month.of(month), day); }

    public static MonthDay of(Month month, int day) {
        DAY_OF_MONTH.checkValidValue(day);
        if (day > month.maxLength()) throw new DateTimeException("Illegal value for DayOfMonth field, value " + day + " is not valid for month " + month.name());
        return new MonthDay(month.getValue(), day);
    }

    public static MonthDay from(TemporalAccessor temporal) {
        if (temporal instanceof MonthDay) return (MonthDay) temporal;
        try {
            return of(temporal.get(MONTH_OF_YEAR), temporal.get(DAY_OF_MONTH));
        } catch (DateTimeException e) {
            throw Month.cannot("MonthDay", temporal, e);
        }
    }

    public static MonthDay parse(CharSequence text) { return parse(text, TEXT); }
    public static MonthDay parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, MonthDay::from); }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field == MONTH_OF_YEAR || field == DAY_OF_MONTH : field != null && field.isSupportedBy(this); }

    public ValueRange range(TemporalField field) {
        if (field == MONTH_OF_YEAR) return field.range();
        return field == DAY_OF_MONTH ? ValueRange.of(1, getMonth().minLength(), getMonth().maxLength()) : TemporalAccessor.super.range(field);
    }

    public int get(TemporalField field) { return range(field).checkValidIntValue(getLong(field), field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        if (field == DAY_OF_MONTH) return day;
        if (field == MONTH_OF_YEAR) return month;
        throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
    }

    public int getMonthValue() { return month; }
    public Month getMonth() { return Month.of(month); }
    public int getDayOfMonth() { return day; }
    public boolean isValidYear(int year) { return day != 29 || month != 2 || Year.isLeap(year); }
    public MonthDay withMonth(int month) { return with(Month.of(month)); }
    public MonthDay with(Month month) { return month.getValue() == this.month ? this : new MonthDay(month.getValue(), Math.min(day, month.maxLength())); }
    public MonthDay withDayOfMonth(int day) { return day == this.day ? this : of(month, day); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.chronology() ? (R) IsoChronology.INSTANCE : TemporalAccessor.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) {
        temporal = temporal.with(MONTH_OF_YEAR, month);
        return temporal.with(DAY_OF_MONTH, Math.min(temporal.range(DAY_OF_MONTH).getMaximum(), day));
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public LocalDate atYear(int year) { return LocalDate.of(year, month, isValidYear(year) ? day : 28); }
    public int compareTo(MonthDay other) { return month != other.month ? month - other.month : day - other.day; }
    public boolean isAfter(MonthDay other) { return compareTo(other) > 0; }
    public boolean isBefore(MonthDay other) { return compareTo(other) < 0; }
    public boolean equals(Object other) { return other instanceof MonthDay && compareTo((MonthDay) other) == 0; }
    public int hashCode() { return (month << 6) + day; }
    public String toString() { return LocalTime.two(LocalTime.two(new StringBuilder("--"), month).append('-'), day).toString(); }
}
