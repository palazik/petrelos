// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.format.DateTimeFormatter;
import java.time.temporal.*;

public final class OffsetTime implements Temporal, TemporalAdjuster, Comparable<OffsetTime>, java.io.Serializable {
    public static final OffsetTime MIN = LocalTime.MIN.atOffset(ZoneOffset.MAX), MAX = LocalTime.MAX.atOffset(ZoneOffset.MIN);

    private final LocalTime time;
    private final ZoneOffset offset;

    private OffsetTime(LocalTime time, ZoneOffset offset) {
        this.time = java.util.Objects.requireNonNull(time, "time");
        this.offset = java.util.Objects.requireNonNull(offset, "offset");
    }

    public static OffsetTime now() { return now(Clock.systemDefaultZone()); }
    public static OffsetTime now(ZoneId zone) { return now(Clock.system(zone)); }
    public static OffsetTime now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static OffsetTime of(LocalTime time, ZoneOffset offset) { return new OffsetTime(time, offset); }
    public static OffsetTime of(int hour, int minute, int second, int nano, ZoneOffset offset) { return new OffsetTime(LocalTime.of(hour, minute, second, nano), offset); }
    public static OffsetTime ofInstant(Instant instant, ZoneId zone) { return new OffsetTime(LocalTime.ofInstant(instant, zone), zone.getRules().getOffset(instant)); }

    public static OffsetTime from(TemporalAccessor temporal) {
        if (temporal instanceof OffsetTime) return (OffsetTime) temporal;
        try {
            return new OffsetTime(LocalTime.from(temporal), ZoneOffset.from(temporal));
        } catch (DateTimeException e) {
            throw Month.cannot("OffsetTime", temporal, e);
        }
    }

    public static OffsetTime parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_OFFSET_TIME); }
    public static OffsetTime parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, OffsetTime::from); }

    private OffsetTime with(LocalTime time, ZoneOffset offset) { return this.time == time && this.offset.equals(offset) ? this : new OffsetTime(time, offset); }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field.isTimeBased() || field == OFFSET_SECONDS : field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit.isTimeBased() : unit != null && unit.isSupportedBy(this); }

    public ValueRange range(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.rangeRefinedBy(this);
        return field == OFFSET_SECONDS ? field.range() : time.range(field);
    }

    public int get(TemporalField field) { return Temporal.super.get(field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        return field == OFFSET_SECONDS ? offset.getTotalSeconds() : time.getLong(field);
    }

    public ZoneOffset getOffset() { return offset; }
    public OffsetTime withOffsetSameLocal(ZoneOffset offset) { return with(time, offset); }
    public OffsetTime withOffsetSameInstant(ZoneOffset offset) { return offset.equals(this.offset) ? this : new OffsetTime(time.plusSeconds(offset.getTotalSeconds() - this.offset.getTotalSeconds()), offset); }
    public LocalTime toLocalTime() { return time; }
    public int getHour() { return time.getHour(); }
    public int getMinute() { return time.getMinute(); }
    public int getSecond() { return time.getSecond(); }
    public int getNano() { return time.getNano(); }

    public OffsetTime with(TemporalAdjuster adjuster) {
        if (adjuster instanceof LocalTime) return with((LocalTime) adjuster, offset);
        return adjuster instanceof ZoneOffset ? with(time, (ZoneOffset) adjuster) : (OffsetTime) adjuster.adjustInto(this);
    }

    public OffsetTime with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        if (field == OFFSET_SECONDS) return with(time, ZoneOffset.ofTotalSeconds(OFFSET_SECONDS.checkValidIntValue(value)));
        return with(time.with(field, value), offset);
    }

    public OffsetTime withHour(int hour) { return with(time.withHour(hour), offset); }
    public OffsetTime withMinute(int minute) { return with(time.withMinute(minute), offset); }
    public OffsetTime withSecond(int second) { return with(time.withSecond(second), offset); }
    public OffsetTime withNano(int nano) { return with(time.withNano(nano), offset); }
    public OffsetTime truncatedTo(TemporalUnit unit) { return with(time.truncatedTo(unit), offset); }
    public OffsetTime plus(TemporalAmount amount) { return (OffsetTime) amount.addTo(this); }
    public OffsetTime minus(TemporalAmount amount) { return (OffsetTime) amount.subtractFrom(this); }
    public OffsetTime plus(long count, TemporalUnit unit) { return unit instanceof ChronoUnit ? with(time.plus(count, unit), offset) : unit.addTo(this, count); }
    public OffsetTime minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public OffsetTime plusHours(long count) { return with(time.plusHours(count), offset); }
    public OffsetTime plusMinutes(long count) { return with(time.plusMinutes(count), offset); }
    public OffsetTime plusSeconds(long count) { return with(time.plusSeconds(count), offset); }
    public OffsetTime plusNanos(long count) { return with(time.plusNanos(count), offset); }
    public OffsetTime minusHours(long count) { return with(time.minusHours(count), offset); }
    public OffsetTime minusMinutes(long count) { return with(time.minusMinutes(count), offset); }
    public OffsetTime minusSeconds(long count) { return with(time.minusSeconds(count), offset); }
    public OffsetTime minusNanos(long count) { return with(time.minusNanos(count), offset); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.offset() || query == TemporalQueries.zone()) return (R) offset;
        if (query == TemporalQueries.zoneId() || query == TemporalQueries.chronology() || query == TemporalQueries.localDate()) return null;
        if (query == TemporalQueries.localTime()) return (R) time;
        return query == TemporalQueries.precision() ? (R) NANOS : query.queryFrom(this);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(NANO_OF_DAY, time.toNanoOfDay()).with(OFFSET_SECONDS, offset.getTotalSeconds()); }
    private long nanos() { return time.toNanoOfDay() - offset.getTotalSeconds() * LocalTime.BILLION; }

    public long until(Temporal other, TemporalUnit unit) {
        OffsetTime end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        if (!unit.isTimeBased()) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        return (end.nanos() - nanos()) / unit.getDuration().toNanos();
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public OffsetDateTime atDate(LocalDate date) { return OffsetDateTime.of(date, time, offset); }
    public long toEpochSecond(LocalDate date) { return date.toEpochSecond(time, offset); }

    public int compareTo(OffsetTime other) {
        int by = Long.compare(nanos(), other.nanos());
        return by == 0 ? time.compareTo(other.time) : by;
    }

    public boolean isAfter(OffsetTime other) { return nanos() > other.nanos(); }
    public boolean isBefore(OffsetTime other) { return nanos() < other.nanos(); }
    public boolean isEqual(OffsetTime other) { return nanos() == other.nanos(); }
    public boolean equals(Object other) { return other instanceof OffsetTime && time.equals(((OffsetTime) other).time) && offset.equals(((OffsetTime) other).offset); }
    public int hashCode() { return time.hashCode() ^ offset.hashCode(); }
    public String toString() { return time.toString() + offset; }
}
