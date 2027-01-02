// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import static java.time.temporal.ChronoField.*;

import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.Comparator;

public interface ChronoLocalDate extends Temporal, TemporalAdjuster, Comparable<ChronoLocalDate> {
    static Comparator<ChronoLocalDate> timeLineOrder() { return (a, b) -> Long.compare(a.toEpochDay(), b.toEpochDay()); }

    static ChronoLocalDate from(TemporalAccessor temporal) {
        if (temporal instanceof ChronoLocalDate) return (ChronoLocalDate) temporal;
        Chronology chrono = temporal.query(TemporalQueries.chronology());
        if (chrono == null) throw new DateTimeException("Unable to obtain ChronoLocalDate from TemporalAccessor: " + temporal.getClass());
        return chrono.date(temporal);
    }

    Chronology getChronology();
    int lengthOfMonth();
    long until(Temporal end, TemporalUnit unit);
    ChronoPeriod until(ChronoLocalDate end);

    default Era getEra() { return getChronology().eraOf(get(ERA)); }
    default boolean isLeapYear() { return getChronology().isLeapYear(getLong(YEAR)); }
    default int lengthOfYear() { return isLeapYear() ? 366 : 365; }
    default boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field.isDateBased() : field != null && field.isSupportedBy(this); }
    default boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit.isDateBased() : unit != null && unit.isSupportedBy(this); }
    default ChronoLocalDate with(TemporalAdjuster adjuster) { return (ChronoLocalDate) Temporal.super.with(adjuster); }

    default ChronoLocalDate with(TemporalField field, long value) {
        if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        return field.adjustInto(this, value);
    }

    default ChronoLocalDate plus(TemporalAmount amount) { return (ChronoLocalDate) Temporal.super.plus(amount); }
    default ChronoLocalDate minus(TemporalAmount amount) { return (ChronoLocalDate) Temporal.super.minus(amount); }

    default ChronoLocalDate plus(long count, TemporalUnit unit) {
        if (unit instanceof ChronoUnit) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        return unit.addTo(this, count);
    }

    default ChronoLocalDate minus(long count, TemporalUnit unit) { return (ChronoLocalDate) Temporal.super.minus(count, unit); }

    @SuppressWarnings("unchecked") default <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.zoneId() || query == TemporalQueries.zone() || query == TemporalQueries.offset() || query == TemporalQueries.localTime()) return null;
        if (query == TemporalQueries.chronology()) return (R) getChronology();
        return query == TemporalQueries.precision() ? (R) ChronoUnit.DAYS : query.queryFrom(this);
    }

    default Temporal adjustInto(Temporal temporal) { return temporal.with(EPOCH_DAY, toEpochDay()); }
    default String format(DateTimeFormatter formatter) { return formatter.format(this); }
    ChronoLocalDateTime<?> atTime(LocalTime time);
    default long toEpochDay() { return getLong(EPOCH_DAY); }

    default int compareTo(ChronoLocalDate other) {
        int by = Long.compare(toEpochDay(), other.toEpochDay());
        return by == 0 ? getChronology().compareTo(other.getChronology()) : by;
    }

    default boolean isAfter(ChronoLocalDate other) { return toEpochDay() > other.toEpochDay(); }
    default boolean isBefore(ChronoLocalDate other) { return toEpochDay() < other.toEpochDay(); }
    default boolean isEqual(ChronoLocalDate other) { return toEpochDay() == other.toEpochDay(); }
    boolean equals(Object other);
    int hashCode();
    String toString();
}
