// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import static java.time.temporal.ChronoField.*;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.Comparator;

public interface ChronoLocalDateTime<D extends ChronoLocalDate> extends Temporal, TemporalAdjuster, Comparable<ChronoLocalDateTime<?>> {
    static Comparator<ChronoLocalDateTime<?>> timeLineOrder() {
        return (a, b) -> {
            int by = Long.compare(a.toLocalDate().toEpochDay(), b.toLocalDate().toEpochDay());
            return by == 0 ? a.toLocalTime().compareTo(b.toLocalTime()) : by;
        };
    }

    static ChronoLocalDateTime<?> from(TemporalAccessor temporal) {
        if (temporal instanceof ChronoLocalDateTime) return (ChronoLocalDateTime<?>) temporal;
        Chronology chrono = temporal.query(TemporalQueries.chronology());
        if (chrono == null) throw new DateTimeException("Unable to obtain ChronoLocalDateTime from TemporalAccessor: " + temporal.getClass());
        return chrono.localDateTime(temporal);
    }

    D toLocalDate();
    LocalTime toLocalTime();
    boolean isSupported(TemporalField field);
    ChronoLocalDateTime<D> with(TemporalField field, long value);
    ChronoLocalDateTime<D> plus(long count, TemporalUnit unit);
    ChronoZonedDateTime<D> atZone(ZoneId zone);

    default Chronology getChronology() { return toLocalDate().getChronology(); }
    default boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit != ChronoUnit.FOREVER : unit != null && unit.isSupportedBy(this); }
    @SuppressWarnings("unchecked") default ChronoLocalDateTime<D> with(TemporalAdjuster adjuster) { return (ChronoLocalDateTime<D>) Temporal.super.with(adjuster); }
    @SuppressWarnings("unchecked") default ChronoLocalDateTime<D> plus(TemporalAmount amount) { return (ChronoLocalDateTime<D>) Temporal.super.plus(amount); }
    @SuppressWarnings("unchecked") default ChronoLocalDateTime<D> minus(TemporalAmount amount) { return (ChronoLocalDateTime<D>) Temporal.super.minus(amount); }
    @SuppressWarnings("unchecked") default ChronoLocalDateTime<D> minus(long count, TemporalUnit unit) { return (ChronoLocalDateTime<D>) Temporal.super.minus(count, unit); }

    @SuppressWarnings("unchecked") default <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.zoneId() || query == TemporalQueries.zone() || query == TemporalQueries.offset()) return null;
        if (query == TemporalQueries.localTime()) return (R) toLocalTime();
        if (query == TemporalQueries.chronology()) return (R) getChronology();
        return query == TemporalQueries.precision() ? (R) ChronoUnit.NANOS : query.queryFrom(this);
    }

    default Temporal adjustInto(Temporal temporal) { return temporal.with(EPOCH_DAY, toLocalDate().toEpochDay()).with(NANO_OF_DAY, toLocalTime().toNanoOfDay()); }
    default String format(DateTimeFormatter formatter) { return formatter.format(this); }
    default Instant toInstant(ZoneOffset offset) { return Instant.ofEpochSecond(toEpochSecond(offset), toLocalTime().getNano()); }
    default long toEpochSecond(ZoneOffset offset) { return toLocalDate().toEpochDay() * 86400 + toLocalTime().toSecondOfDay() - offset.getTotalSeconds(); }

    default int compareTo(ChronoLocalDateTime<?> other) {
        int by = timeLineOrder().compare(this, other);
        return by == 0 ? getChronology().compareTo(other.getChronology()) : by;
    }

    default boolean isAfter(ChronoLocalDateTime<?> other) { return timeLineOrder().compare(this, other) > 0; }
    default boolean isBefore(ChronoLocalDateTime<?> other) { return timeLineOrder().compare(this, other) < 0; }
    default boolean isEqual(ChronoLocalDateTime<?> other) { return timeLineOrder().compare(this, other) == 0; }
    boolean equals(Object other);
    int hashCode();
    String toString();
}
