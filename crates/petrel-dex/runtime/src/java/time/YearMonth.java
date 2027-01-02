// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.IsoChronology;
import java.time.format.*;
import java.time.temporal.*;

public final class YearMonth implements Temporal, TemporalAdjuster, Comparable<YearMonth>, java.io.Serializable {
    private static final DateTimeFormatter TEXT = new DateTimeFormatterBuilder().appendValue(YEAR, 4, 10, SignStyle.EXCEEDS_PAD).appendLiteral('-').appendValue(MONTH_OF_YEAR, 2).toFormatter();

    private final int year, month;

    private YearMonth(int year, int month) {
        this.year = year;
        this.month = month;
    }

    public static YearMonth now() { return now(Clock.systemDefaultZone()); }
    public static YearMonth now(ZoneId zone) { return now(Clock.system(zone)); }
    public static YearMonth now(Clock clock) { return from(LocalDate.now(clock)); }
    public static YearMonth of(int year, Month month) { return of(year, month.getValue()); }
    public static YearMonth of(int year, int month) { return new YearMonth(YEAR.checkValidIntValue(year), MONTH_OF_YEAR.checkValidIntValue(month)); }

    public static YearMonth from(TemporalAccessor temporal) {
        if (temporal instanceof YearMonth) return (YearMonth) temporal;
        try {
            return of(temporal.get(YEAR), temporal.get(MONTH_OF_YEAR));
        } catch (DateTimeException e) {
            throw Month.cannot("YearMonth", temporal, e);
        }
    }

    public static YearMonth parse(CharSequence text) { return parse(text, TEXT); }
    public static YearMonth parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, YearMonth::from); }

    public boolean isSupported(TemporalField field) {
        if (!(field instanceof ChronoField)) return field != null && field.isSupportedBy(this);
        return field == YEAR || field == MONTH_OF_YEAR || field == PROLEPTIC_MONTH || field == YEAR_OF_ERA || field == ERA;
    }

    public boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit == MONTHS || Year.of(1).isSupported(unit) : unit != null && unit.isSupportedBy(this); }
    public ValueRange range(TemporalField field) { return field == YEAR_OF_ERA ? ValueRange.of(1, year <= 0 ? 1000000000 : 999999999) : Temporal.super.range(field); }
    public int get(TemporalField field) { return range(field).checkValidIntValue(getLong(field), field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        switch ((ChronoField) field) {
            case MONTH_OF_YEAR: return month;
            case PROLEPTIC_MONTH: return year * 12L + month - 1;
            case YEAR_OF_ERA: return year < 1 ? 1 - year : year;
            case YEAR: return year;
            case ERA: return year < 1 ? 0 : 1;
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public int getYear() { return year; }
    public int getMonthValue() { return month; }
    public Month getMonth() { return Month.of(month); }
    public boolean isLeapYear() { return Year.isLeap(year); }
    public boolean isValidDay(int day) { return day >= 1 && day <= lengthOfMonth(); }
    public int lengthOfMonth() { return getMonth().length(isLeapYear()); }
    public int lengthOfYear() { return isLeapYear() ? 366 : 365; }
    public YearMonth with(TemporalAdjuster adjuster) { return (YearMonth) adjuster.adjustInto(this); }

    public YearMonth with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        ((ChronoField) field).checkValidValue(value);
        switch ((ChronoField) field) {
            case MONTH_OF_YEAR: return withMonth((int) value);
            case PROLEPTIC_MONTH: return plusMonths(value - getLong(field));
            case YEAR_OF_ERA: return withYear((int) (year < 1 ? 1 - value : value));
            case YEAR: return withYear((int) value);
            case ERA: return getLong(ERA) == value ? this : withYear(1 - year);
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public YearMonth withYear(int year) { return of(year, month); }
    public YearMonth withMonth(int month) { return of(year, month); }
    public YearMonth plus(TemporalAmount amount) { return (YearMonth) amount.addTo(this); }
    public YearMonth minus(TemporalAmount amount) { return (YearMonth) amount.subtractFrom(this); }

    public YearMonth plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        switch ((ChronoUnit) unit) {
            case MONTHS: return plusMonths(count);
            case YEARS: return plusYears(count);
            case DECADES: return plusYears(Math.multiplyExact(count, 10L));
            case CENTURIES: return plusYears(Math.multiplyExact(count, 100L));
            case MILLENNIA: return plusYears(Math.multiplyExact(count, 1000L));
            case ERAS: return with(ERA, Math.addExact(getLong(ERA), count));
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    public YearMonth minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public YearMonth plusYears(long count) { return count == 0 ? this : of(YEAR.checkValidIntValue(year + count), month); }

    public YearMonth plusMonths(long count) {
        long all = year * 12L + month - 1 + count;
        return count == 0 ? this : of(YEAR.checkValidIntValue(Math.floorDiv(all, 12L)), (int) Math.floorMod(all, 12L) + 1);
    }

    public YearMonth minusYears(long count) { return count == Long.MIN_VALUE ? plusYears(Long.MAX_VALUE).plusYears(1) : plusYears(-count); }
    public YearMonth minusMonths(long count) { return count == Long.MIN_VALUE ? plusMonths(Long.MAX_VALUE).plusMonths(1) : plusMonths(-count); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.chronology()) return (R) IsoChronology.INSTANCE;
        return query == TemporalQueries.precision() ? (R) MONTHS : Temporal.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(PROLEPTIC_MONTH, getLong(PROLEPTIC_MONTH)); }

    public long until(Temporal other, TemporalUnit unit) {
        YearMonth end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        long months = end.getLong(PROLEPTIC_MONTH) - getLong(PROLEPTIC_MONTH);
        switch ((ChronoUnit) unit) {
            case MONTHS: return months;
            case YEARS: return months / 12;
            case DECADES: return months / 120;
            case CENTURIES: return months / 1200;
            case MILLENNIA: return months / 12000;
            case ERAS: return end.getLong(ERA) - getLong(ERA);
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public LocalDate atDay(int day) { return LocalDate.of(year, month, day); }
    public LocalDate atEndOfMonth() { return LocalDate.of(year, month, lengthOfMonth()); }
    public int compareTo(YearMonth other) { return year != other.year ? year - other.year : month - other.month; }
    public boolean isAfter(YearMonth other) { return compareTo(other) > 0; }
    public boolean isBefore(YearMonth other) { return compareTo(other) < 0; }
    public boolean equals(Object other) { return other instanceof YearMonth && compareTo((YearMonth) other) == 0; }
    public int hashCode() { return year ^ month << 27; }
    public String toString() { return LocalTime.two(LocalDate.year(new StringBuilder(9), year, false).append('-'), month).toString(); }
}
