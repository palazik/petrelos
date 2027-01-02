// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.Comparator;

public final class OffsetDateTime implements Temporal, TemporalAdjuster, Comparable<OffsetDateTime>, java.io.Serializable {
    public static final OffsetDateTime MIN = LocalDateTime.MIN.atOffset(ZoneOffset.MAX), MAX = LocalDateTime.MAX.atOffset(ZoneOffset.MIN);

    private final LocalDateTime local;
    private final ZoneOffset offset;

    private OffsetDateTime(LocalDateTime local, ZoneOffset offset) {
        this.local = java.util.Objects.requireNonNull(local, "dateTime");
        this.offset = java.util.Objects.requireNonNull(offset, "offset");
    }

    public static Comparator<OffsetDateTime> timeLineOrder() { return OffsetDateTime::compare; }
    public static OffsetDateTime now() { return now(Clock.systemDefaultZone()); }
    public static OffsetDateTime now(ZoneId zone) { return now(Clock.system(zone)); }
    public static OffsetDateTime now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static OffsetDateTime of(LocalDate date, LocalTime time, ZoneOffset offset) { return new OffsetDateTime(LocalDateTime.of(date, time), offset); }
    public static OffsetDateTime of(LocalDateTime local, ZoneOffset offset) { return new OffsetDateTime(local, offset); }

    public static OffsetDateTime of(int year, int month, int day, int hour, int minute, int second, int nano, ZoneOffset offset) {
        return new OffsetDateTime(LocalDateTime.of(year, month, day, hour, minute, second, nano), offset);
    }

    public static OffsetDateTime ofInstant(Instant instant, ZoneId zone) {
        ZoneOffset offset = zone.getRules().getOffset(instant);
        return new OffsetDateTime(LocalDateTime.ofEpochSecond(instant.getEpochSecond(), instant.getNano(), offset), offset);
    }

    public static OffsetDateTime from(TemporalAccessor temporal) {
        if (temporal instanceof OffsetDateTime) return (OffsetDateTime) temporal;
        try {
            ZoneOffset offset = ZoneOffset.from(temporal);
            LocalDate date = temporal.query(TemporalQueries.localDate());
            LocalTime time = temporal.query(TemporalQueries.localTime());
            return date != null && time != null ? of(date, time, offset) : ofInstant(Instant.from(temporal), offset);
        } catch (DateTimeException e) {
            throw Month.cannot("OffsetDateTime", temporal, e);
        }
    }

    public static OffsetDateTime parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME); }
    public static OffsetDateTime parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, OffsetDateTime::from); }

    private OffsetDateTime with(LocalDateTime local, ZoneOffset offset) { return this.local == local && this.offset.equals(offset) ? this : new OffsetDateTime(local, offset); }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField || field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit != FOREVER : unit != null && unit.isSupportedBy(this); }

    public ValueRange range(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.rangeRefinedBy(this);
        return field == INSTANT_SECONDS || field == OFFSET_SECONDS ? field.range() : local.range(field);
    }

    public int get(TemporalField field) {
        if (field == INSTANT_SECONDS) throw new UnsupportedTemporalTypeException("Invalid field 'InstantSeconds' for get() method, use getLong() instead");
        return Temporal.super.get(field);
    }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        return field == INSTANT_SECONDS ? toEpochSecond() : field == OFFSET_SECONDS ? offset.getTotalSeconds() : local.getLong(field);
    }

    public ZoneOffset getOffset() { return offset; }
    public OffsetDateTime withOffsetSameLocal(ZoneOffset offset) { return with(local, offset); }

    public OffsetDateTime withOffsetSameInstant(ZoneOffset offset) {
        return offset.equals(this.offset) ? this : new OffsetDateTime(local.plusSeconds(offset.getTotalSeconds() - this.offset.getTotalSeconds()), offset);
    }

    public LocalDateTime toLocalDateTime() { return local; }
    public LocalDate toLocalDate() { return local.toLocalDate(); }
    public LocalTime toLocalTime() { return local.toLocalTime(); }
    public int getYear() { return local.getYear(); }
    public int getMonthValue() { return local.getMonthValue(); }
    public Month getMonth() { return local.getMonth(); }
    public int getDayOfMonth() { return local.getDayOfMonth(); }
    public int getDayOfYear() { return local.getDayOfYear(); }
    public DayOfWeek getDayOfWeek() { return local.getDayOfWeek(); }
    public int getHour() { return local.getHour(); }
    public int getMinute() { return local.getMinute(); }
    public int getSecond() { return local.getSecond(); }
    public int getNano() { return local.getNano(); }

    public OffsetDateTime with(TemporalAdjuster adjuster) {
        if (adjuster instanceof LocalDate || adjuster instanceof LocalTime || adjuster instanceof LocalDateTime) return with(local.with(adjuster), offset);
        if (adjuster instanceof Instant) return ofInstant((Instant) adjuster, offset);
        return adjuster instanceof ZoneOffset ? with(local, (ZoneOffset) adjuster) : (OffsetDateTime) adjuster.adjustInto(this);
    }

    public OffsetDateTime with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        if (field == INSTANT_SECONDS) return ofInstant(Instant.ofEpochSecond(value, getNano()), offset);
        if (field == OFFSET_SECONDS) return with(local, ZoneOffset.ofTotalSeconds(OFFSET_SECONDS.checkValidIntValue(value)));
        return with(local.with(field, value), offset);
    }

    public OffsetDateTime withYear(int year) { return with(local.withYear(year), offset); }
    public OffsetDateTime withMonth(int month) { return with(local.withMonth(month), offset); }
    public OffsetDateTime withDayOfMonth(int day) { return with(local.withDayOfMonth(day), offset); }
    public OffsetDateTime withDayOfYear(int day) { return with(local.withDayOfYear(day), offset); }
    public OffsetDateTime withHour(int hour) { return with(local.withHour(hour), offset); }
    public OffsetDateTime withMinute(int minute) { return with(local.withMinute(minute), offset); }
    public OffsetDateTime withSecond(int second) { return with(local.withSecond(second), offset); }
    public OffsetDateTime withNano(int nano) { return with(local.withNano(nano), offset); }
    public OffsetDateTime truncatedTo(TemporalUnit unit) { return with(local.truncatedTo(unit), offset); }
    public OffsetDateTime plus(TemporalAmount amount) { return (OffsetDateTime) amount.addTo(this); }
    public OffsetDateTime minus(TemporalAmount amount) { return (OffsetDateTime) amount.subtractFrom(this); }
    public OffsetDateTime plus(long count, TemporalUnit unit) { return unit instanceof ChronoUnit ? with(local.plus(count, unit), offset) : unit.addTo(this, count); }
    public OffsetDateTime minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public OffsetDateTime plusYears(long count) { return plus(count, YEARS); }
    public OffsetDateTime plusMonths(long count) { return plus(count, MONTHS); }
    public OffsetDateTime plusWeeks(long count) { return plus(count, WEEKS); }
    public OffsetDateTime plusDays(long count) { return plus(count, DAYS); }
    public OffsetDateTime plusHours(long count) { return plus(count, HOURS); }
    public OffsetDateTime plusMinutes(long count) { return plus(count, MINUTES); }
    public OffsetDateTime plusSeconds(long count) { return plus(count, SECONDS); }
    public OffsetDateTime plusNanos(long count) { return plus(count, NANOS); }
    public OffsetDateTime minusYears(long count) { return minus(count, YEARS); }
    public OffsetDateTime minusMonths(long count) { return minus(count, MONTHS); }
    public OffsetDateTime minusWeeks(long count) { return minus(count, WEEKS); }
    public OffsetDateTime minusDays(long count) { return minus(count, DAYS); }
    public OffsetDateTime minusHours(long count) { return minus(count, HOURS); }
    public OffsetDateTime minusMinutes(long count) { return minus(count, MINUTES); }
    public OffsetDateTime minusSeconds(long count) { return minus(count, SECONDS); }
    public OffsetDateTime minusNanos(long count) { return minus(count, NANOS); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.offset() || query == TemporalQueries.zone()) return (R) offset;
        if (query == TemporalQueries.zoneId()) return null;
        if (query == TemporalQueries.localDate()) return (R) toLocalDate();
        if (query == TemporalQueries.localTime()) return (R) toLocalTime();
        if (query == TemporalQueries.chronology()) return (R) IsoChronology.INSTANCE;
        return query == TemporalQueries.precision() ? (R) NANOS : query.queryFrom(this);
    }

    public Temporal adjustInto(Temporal temporal) {
        return temporal.with(EPOCH_DAY, toLocalDate().toEpochDay()).with(NANO_OF_DAY, toLocalTime().toNanoOfDay()).with(OFFSET_SECONDS, offset.getTotalSeconds());
    }

    public long until(Temporal other, TemporalUnit unit) {
        OffsetDateTime end = from(other);
        return unit instanceof ChronoUnit ? local.until(end.withOffsetSameInstant(offset).local, unit) : unit.between(this, end);
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public ZonedDateTime atZoneSameInstant(ZoneId zone) { return ZonedDateTime.ofInstant(local, offset, zone); }
    public ZonedDateTime atZoneSimilarLocal(ZoneId zone) { return ZonedDateTime.ofLocal(local, zone, offset); }
    public OffsetTime toOffsetTime() { return OffsetTime.of(toLocalTime(), offset); }
    public ZonedDateTime toZonedDateTime() { return ZonedDateTime.of(local, offset); }
    public Instant toInstant() { return local.toInstant(offset); }
    public long toEpochSecond() { return local.toEpochSecond(offset); }

    private int compare(OffsetDateTime other) {
        int by = Long.compare(toEpochSecond(), other.toEpochSecond());
        return by == 0 ? Integer.compare(getNano(), other.getNano()) : by;
    }

    public int compareTo(OffsetDateTime other) {
        int by = compare(other);
        return by == 0 ? local.compareTo(other.local) : by;
    }

    public boolean isAfter(OffsetDateTime other) { return compare(other) > 0; }
    public boolean isBefore(OffsetDateTime other) { return compare(other) < 0; }
    public boolean isEqual(OffsetDateTime other) { return compare(other) == 0; }
    public boolean equals(Object other) { return other instanceof OffsetDateTime && local.equals(((OffsetDateTime) other).local) && offset.equals(((OffsetDateTime) other).offset); }
    public int hashCode() { return local.hashCode() ^ offset.hashCode(); }
    public String toString() { return local.toString() + offset; }
}
