// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import static java.time.temporal.ChronoField.*;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.Comparator;

public interface ChronoZonedDateTime<D extends ChronoLocalDate> extends Temporal, Comparable<ChronoZonedDateTime<?>> {
    static Comparator<ChronoZonedDateTime<?>> timeLineOrder() {
        return (a, b) -> {
            int by = Long.compare(a.toEpochSecond(), b.toEpochSecond());
            return by == 0 ? Integer.compare(a.toLocalTime().getNano(), b.toLocalTime().getNano()) : by;
        };
    }

    static ChronoZonedDateTime<?> from(TemporalAccessor temporal) {
        if (temporal instanceof ChronoZonedDateTime) return (ChronoZonedDateTime<?>) temporal;
        Chronology chrono = temporal.query(TemporalQueries.chronology());
        if (chrono == null) throw new DateTimeException("Unable to obtain ChronoZonedDateTime from TemporalAccessor: " + temporal.getClass());
        return chrono.zonedDateTime(temporal);
    }

    ChronoLocalDateTime<D> toLocalDateTime();
    ZoneOffset getOffset();
    ZoneId getZone();
    ChronoZonedDateTime<D> withEarlierOffsetAtOverlap();
    ChronoZonedDateTime<D> withLaterOffsetAtOverlap();
    ChronoZonedDateTime<D> withZoneSameLocal(ZoneId zone);
    ChronoZonedDateTime<D> withZoneSameInstant(ZoneId zone);
    boolean isSupported(TemporalField field);
    ChronoZonedDateTime<D> with(TemporalField field, long value);
    ChronoZonedDateTime<D> plus(long count, TemporalUnit unit);

    default ValueRange range(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.rangeRefinedBy(this);
        return field == INSTANT_SECONDS || field == OFFSET_SECONDS ? field.range() : toLocalDateTime().range(field);
    }

    default int get(TemporalField field) {
        if (field == INSTANT_SECONDS) throw new UnsupportedTemporalTypeException("Invalid field 'InstantSeconds' for get() method, use getLong() instead");
        if (field == OFFSET_SECONDS) return getOffset().getTotalSeconds();
        return field instanceof ChronoField ? toLocalDateTime().get(field) : Temporal.super.get(field);
    }

    default long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        return field == INSTANT_SECONDS ? toEpochSecond() : field == OFFSET_SECONDS ? getOffset().getTotalSeconds() : toLocalDateTime().getLong(field);
    }

    default D toLocalDate() { return toLocalDateTime().toLocalDate(); }
    default LocalTime toLocalTime() { return toLocalDateTime().toLocalTime(); }
    default Chronology getChronology() { return toLocalDate().getChronology(); }
    default boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit != ChronoUnit.FOREVER : unit != null && unit.isSupportedBy(this); }
    @SuppressWarnings("unchecked") default ChronoZonedDateTime<D> with(TemporalAdjuster adjuster) { return (ChronoZonedDateTime<D>) Temporal.super.with(adjuster); }
    @SuppressWarnings("unchecked") default ChronoZonedDateTime<D> plus(TemporalAmount amount) { return (ChronoZonedDateTime<D>) Temporal.super.plus(amount); }
    @SuppressWarnings("unchecked") default ChronoZonedDateTime<D> minus(TemporalAmount amount) { return (ChronoZonedDateTime<D>) Temporal.super.minus(amount); }
    @SuppressWarnings("unchecked") default ChronoZonedDateTime<D> minus(long count, TemporalUnit unit) { return (ChronoZonedDateTime<D>) Temporal.super.minus(count, unit); }

    @SuppressWarnings("unchecked") default <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.zone() || query == TemporalQueries.zoneId()) return (R) getZone();
        if (query == TemporalQueries.offset()) return (R) getOffset();
        if (query == TemporalQueries.localTime()) return (R) toLocalTime();
        if (query == TemporalQueries.chronology()) return (R) getChronology();
        return query == TemporalQueries.precision() ? (R) ChronoUnit.NANOS : query.queryFrom(this);
    }

    default String format(DateTimeFormatter formatter) { return formatter.format(this); }
    default Instant toInstant() { return Instant.ofEpochSecond(toEpochSecond(), toLocalTime().getNano()); }
    default long toEpochSecond() { return toLocalDateTime().toEpochSecond(getOffset()); }

    default int compareTo(ChronoZonedDateTime<?> other) {
        int by = timeLineOrder().compare(this, other);
        if (by == 0) by = ((ChronoLocalDateTime<?>) toLocalDateTime()).compareTo(other.toLocalDateTime());
        if (by == 0) by = getZone().getId().compareTo(other.getZone().getId());
        return by == 0 ? getChronology().compareTo(other.getChronology()) : by;
    }

    default boolean isAfter(ChronoZonedDateTime<?> other) { return timeLineOrder().compare(this, other) > 0; }
    default boolean isBefore(ChronoZonedDateTime<?> other) { return timeLineOrder().compare(this, other) < 0; }
    default boolean isEqual(ChronoZonedDateTime<?> other) { return timeLineOrder().compare(this, other) == 0; }
    boolean equals(Object other);
    int hashCode();
    String toString();
}
