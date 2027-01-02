// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.IsoChronology;
import java.time.format.*;
import java.time.temporal.*;

public final class Year implements Temporal, TemporalAdjuster, Comparable<Year>, java.io.Serializable {
    public static final int MIN_VALUE = -999999999, MAX_VALUE = 999999999;
    private static final DateTimeFormatter TEXT = new DateTimeFormatterBuilder().parseLenient().appendValue(YEAR, 1, 10, SignStyle.NORMAL).toFormatter();

    private final int year;

    private Year(int year) { this.year = year; }

    public static Year now() { return now(Clock.systemDefaultZone()); }
    public static Year now(ZoneId zone) { return now(Clock.system(zone)); }
    public static Year now(Clock clock) { return of(LocalDate.now(clock).getYear()); }
    public static Year of(int year) { return new Year(YEAR.checkValidIntValue(year)); }

    public static Year from(TemporalAccessor temporal) {
        if (temporal instanceof Year) return (Year) temporal;
        try {
            return of(temporal.get(YEAR));
        } catch (DateTimeException e) {
            throw Month.cannot("Year", temporal, e);
        }
    }

    public static Year parse(CharSequence text) { return parse(text, TEXT); }
    public static Year parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, Year::from); }
    public static boolean isLeap(long year) { return (year & 3) == 0 && (year % 100 != 0 || year % 400 == 0); }
    public int getValue() { return year; }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field == YEAR || field == YEAR_OF_ERA || field == ERA : field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit == YEARS || unit == DECADES || unit == CENTURIES || unit == MILLENNIA || unit == ERAS : unit != null && unit.isSupportedBy(this); }
    public ValueRange range(TemporalField field) { return field == YEAR_OF_ERA ? ValueRange.of(1, year <= 0 ? 1000000000 : 999999999) : Temporal.super.range(field); }
    public int get(TemporalField field) { return range(field).checkValidIntValue(getLong(field), field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        if (field == YEAR_OF_ERA) return year < 1 ? 1 - year : year;
        if (field == YEAR) return year;
        if (field == ERA) return year < 1 ? 0 : 1;
        throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
    }

    public boolean isLeap() { return isLeap(year); }
    public boolean isValidMonthDay(MonthDay day) { return day != null && day.isValidYear(year); }
    public int length() { return isLeap() ? 366 : 365; }
    public Year with(TemporalAdjuster adjuster) { return (Year) adjuster.adjustInto(this); }

    public Year with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        ((ChronoField) field).checkValidValue(value);
        if (field == YEAR_OF_ERA) return of((int) (year < 1 ? 1 - value : value));
        if (field == YEAR) return of((int) value);
        if (field == ERA) return getLong(ERA) == value ? this : of(1 - year);
        throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
    }

    public Year plus(TemporalAmount amount) { return (Year) amount.addTo(this); }
    public Year minus(TemporalAmount amount) { return (Year) amount.subtractFrom(this); }

    public Year plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        if (unit == ERAS) return with(ERA, Math.addExact(getLong(ERA), count));
        if (!isSupported(unit)) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        return plusYears(Math.multiplyExact(count, unit == YEARS ? 1L : unit == DECADES ? 10L : unit == CENTURIES ? 100L : 1000L));
    }

    public Year minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public Year plusYears(long count) { return count == 0 ? this : of(YEAR.checkValidIntValue(year + count)); }
    public Year minusYears(long count) { return count == Long.MIN_VALUE ? plusYears(Long.MAX_VALUE).plusYears(1) : plusYears(-count); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.chronology()) return (R) IsoChronology.INSTANCE;
        return query == TemporalQueries.precision() ? (R) YEARS : Temporal.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(YEAR, year); }

    public long until(Temporal other, TemporalUnit unit) {
        Year end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        if (unit == ERAS) return end.getLong(ERA) - getLong(ERA);
        if (!isSupported(unit)) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        return ((long) end.year - year) / (unit == YEARS ? 1 : unit == DECADES ? 10 : unit == CENTURIES ? 100 : 1000);
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public LocalDate atDay(int day) { return LocalDate.ofYearDay(year, day); }
    public YearMonth atMonth(Month month) { return YearMonth.of(year, month); }
    public YearMonth atMonth(int month) { return YearMonth.of(year, month); }
    public LocalDate atMonthDay(MonthDay day) { return day.atYear(year); }
    public int compareTo(Year other) { return year - other.year; }
    public boolean isAfter(Year other) { return year > other.year; }
    public boolean isBefore(Year other) { return year < other.year; }
    public boolean equals(Object other) { return other instanceof Year && year == ((Year) other).year; }
    public int hashCode() { return year; }
    public String toString() { return Integer.toString(year); }
}
