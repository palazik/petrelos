// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.ChronoZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;

public final class ZonedDateTime implements Temporal, ChronoZonedDateTime<LocalDate>, java.io.Serializable {
    private final LocalDateTime local;
    private final ZoneOffset offset;
    private final ZoneId zone;

    private ZonedDateTime(LocalDateTime local, ZoneOffset offset, ZoneId zone) {
        this.local = local;
        this.offset = offset;
        this.zone = zone;
    }

    public static ZonedDateTime now() { return now(Clock.systemDefaultZone()); }
    public static ZonedDateTime now(ZoneId zone) { return now(Clock.system(zone)); }
    public static ZonedDateTime now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static ZonedDateTime of(LocalDate date, LocalTime time, ZoneId zone) { return of(LocalDateTime.of(date, time), zone); }
    public static ZonedDateTime of(LocalDateTime local, ZoneId zone) { return ofLocal(local, zone, null); }

    public static ZonedDateTime of(int year, int month, int day, int hour, int minute, int second, int nano, ZoneId zone) {
        return of(LocalDateTime.of(year, month, day, hour, minute, second, nano), zone);
    }

    public static ZonedDateTime ofLocal(LocalDateTime local, ZoneId zone, ZoneOffset wanted) {
        java.util.Objects.requireNonNull(local, "localDateTime");
        java.util.Objects.requireNonNull(zone, "zone");
        if (zone instanceof ZoneOffset) return new ZonedDateTime(local, (ZoneOffset) zone, zone);
        ZoneRules rules = zone.getRules();
        ZoneOffsetTransition change = rules.getTransition(local);
        if (change == null) return new ZonedDateTime(local, rules.getOffset(local), zone);
        // A time that is left out is moved by as much as the clocks are.
        if (change.isGap()) return new ZonedDateTime(local.plusSeconds(change.getDuration().getSeconds()), change.getOffsetAfter(), zone);
        return new ZonedDateTime(local, wanted != null && change.isValidOffset(wanted) ? wanted : change.getOffsetBefore(), zone);
    }

    public static ZonedDateTime ofInstant(Instant instant, ZoneId zone) {
        ZoneOffset offset = zone.getRules().getOffset(instant);
        return new ZonedDateTime(LocalDateTime.ofEpochSecond(instant.getEpochSecond(), instant.getNano(), offset), offset, zone);
    }

    public static ZonedDateTime ofInstant(LocalDateTime local, ZoneOffset offset, ZoneId zone) {
        return zone.getRules().isValidOffset(local, offset) ? new ZonedDateTime(local, offset, zone) : ofInstant(local.toInstant(offset), zone);
    }

    public static ZonedDateTime ofStrict(LocalDateTime local, ZoneOffset offset, ZoneId zone) {
        ZoneRules rules = zone.getRules();
        if (rules.isValidOffset(local, offset)) return new ZonedDateTime(local, offset, zone);
        ZoneOffsetTransition change = rules.getTransition(local);
        if (change != null && change.isGap()) {
            throw new DateTimeException("LocalDateTime '" + local + "' does not exist in zone '" + zone + "' due to a gap in the local time-line, typically caused by daylight savings");
        }
        throw new DateTimeException("ZoneOffset '" + offset + "' is not valid for LocalDateTime '" + local + "' in zone '" + zone + "'");
    }

    public static ZonedDateTime from(TemporalAccessor temporal) {
        if (temporal instanceof ZonedDateTime) return (ZonedDateTime) temporal;
        try {
            ZoneId zone = ZoneId.from(temporal);
            if (temporal.isSupported(INSTANT_SECONDS)) return ofInstant(Instant.ofEpochSecond(temporal.getLong(INSTANT_SECONDS), temporal.get(NANO_OF_SECOND)), zone);
            return of(LocalDate.from(temporal), LocalTime.from(temporal), zone);
        } catch (DateTimeException e) {
            throw Month.cannot("ZonedDateTime", temporal, e);
        }
    }

    public static ZonedDateTime parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_ZONED_DATE_TIME); }
    public static ZonedDateTime parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, ZonedDateTime::from); }

    private ZonedDateTime local(LocalDateTime next) { return ofLocal(next, zone, offset); }
    private ZonedDateTime offset(ZoneOffset next) { return !next.equals(offset) && zone.getRules().isValidOffset(local, next) ? new ZonedDateTime(local, next, zone) : this; }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField || field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return ChronoZonedDateTime.super.isSupported(unit); }
    public ValueRange range(TemporalField field) { return ChronoZonedDateTime.super.range(field); }
    public int get(TemporalField field) { return ChronoZonedDateTime.super.get(field); }
    public long getLong(TemporalField field) { return ChronoZonedDateTime.super.getLong(field); }
    public ZoneOffset getOffset() { return offset; }
    public ZoneId getZone() { return zone; }

    public ZonedDateTime withEarlierOffsetAtOverlap() {
        ZoneOffsetTransition change = zone.getRules().getTransition(local);
        return change != null && change.isOverlap() && !change.getOffsetBefore().equals(offset) ? new ZonedDateTime(local, change.getOffsetBefore(), zone) : this;
    }

    public ZonedDateTime withLaterOffsetAtOverlap() {
        ZoneOffsetTransition change = zone.getRules().getTransition(local);
        return change != null && !change.getOffsetAfter().equals(offset) ? new ZonedDateTime(local, change.getOffsetAfter(), zone) : this;
    }

    public ZonedDateTime withZoneSameLocal(ZoneId zone) { return this.zone.equals(zone) ? this : ofLocal(local, zone, offset); }
    public ZonedDateTime withZoneSameInstant(ZoneId zone) { return this.zone.equals(zone) ? this : ofInstant(toInstant(), zone); }
    public ZonedDateTime withFixedOffsetZone() { return zone.equals(offset) ? this : new ZonedDateTime(local, offset, offset); }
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

    public ZonedDateTime with(TemporalAdjuster adjuster) {
        if (adjuster instanceof LocalDate || adjuster instanceof LocalTime || adjuster instanceof LocalDateTime) return local(local.with(adjuster));
        if (adjuster instanceof OffsetDateTime) return ofLocal(((OffsetDateTime) adjuster).toLocalDateTime(), zone, ((OffsetDateTime) adjuster).getOffset());
        if (adjuster instanceof Instant) return ofInstant((Instant) adjuster, zone);
        return adjuster instanceof ZoneOffset ? offset((ZoneOffset) adjuster) : (ZonedDateTime) adjuster.adjustInto(this);
    }

    public ZonedDateTime with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        if (field == INSTANT_SECONDS) return ofInstant(Instant.ofEpochSecond(value, getNano()), zone);
        if (field == OFFSET_SECONDS) return offset(ZoneOffset.ofTotalSeconds(OFFSET_SECONDS.checkValidIntValue(value)));
        return local(local.with(field, value));
    }

    public ZonedDateTime withYear(int year) { return local(local.withYear(year)); }
    public ZonedDateTime withMonth(int month) { return local(local.withMonth(month)); }
    public ZonedDateTime withDayOfMonth(int day) { return local(local.withDayOfMonth(day)); }
    public ZonedDateTime withDayOfYear(int day) { return local(local.withDayOfYear(day)); }
    public ZonedDateTime withHour(int hour) { return local(local.withHour(hour)); }
    public ZonedDateTime withMinute(int minute) { return local(local.withMinute(minute)); }
    public ZonedDateTime withSecond(int second) { return local(local.withSecond(second)); }
    public ZonedDateTime withNano(int nano) { return local(local.withNano(nano)); }
    public ZonedDateTime truncatedTo(TemporalUnit unit) { return local(local.truncatedTo(unit)); }
    public ZonedDateTime plus(TemporalAmount amount) { return amount instanceof Period ? local(local.plus(amount)) : (ZonedDateTime) amount.addTo(this); }
    public ZonedDateTime minus(TemporalAmount amount) { return amount instanceof Period ? local(local.minus(amount)) : (ZonedDateTime) amount.subtractFrom(this); }

    public ZonedDateTime plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        LocalDateTime next = local.plus(count, unit);
        // Hours go by, and days are those of the calendar.
        return unit.isDateBased() ? local(next) : ofInstant(next, offset, zone);
    }

    public ZonedDateTime minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public ZonedDateTime plusYears(long count) { return plus(count, YEARS); }
    public ZonedDateTime plusMonths(long count) { return plus(count, MONTHS); }
    public ZonedDateTime plusWeeks(long count) { return plus(count, WEEKS); }
    public ZonedDateTime plusDays(long count) { return plus(count, DAYS); }
    public ZonedDateTime plusHours(long count) { return plus(count, HOURS); }
    public ZonedDateTime plusMinutes(long count) { return plus(count, MINUTES); }
    public ZonedDateTime plusSeconds(long count) { return plus(count, SECONDS); }
    public ZonedDateTime plusNanos(long count) { return plus(count, NANOS); }
    public ZonedDateTime minusYears(long count) { return minus(count, YEARS); }
    public ZonedDateTime minusMonths(long count) { return minus(count, MONTHS); }
    public ZonedDateTime minusWeeks(long count) { return minus(count, WEEKS); }
    public ZonedDateTime minusDays(long count) { return minus(count, DAYS); }
    public ZonedDateTime minusHours(long count) { return minus(count, HOURS); }
    public ZonedDateTime minusMinutes(long count) { return minus(count, MINUTES); }
    public ZonedDateTime minusSeconds(long count) { return minus(count, SECONDS); }
    public ZonedDateTime minusNanos(long count) { return minus(count, NANOS); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.localDate() ? (R) toLocalDate() : ChronoZonedDateTime.super.query(query);
    }

    public long until(Temporal other, TemporalUnit unit) {
        ZonedDateTime end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        end = end.withZoneSameInstant(zone);
        return unit.isDateBased() ? local.until(end.local, unit) : toOffsetDateTime().until(end.toOffsetDateTime(), unit);
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public OffsetDateTime toOffsetDateTime() { return OffsetDateTime.of(local, offset); }

    public boolean equals(Object other) {
        if (!(other instanceof ZonedDateTime)) return false;
        ZonedDateTime o = (ZonedDateTime) other;
        return local.equals(o.local) && offset.equals(o.offset) && zone.equals(o.zone);
    }

    public int hashCode() { return local.hashCode() ^ offset.hashCode() ^ Integer.rotateLeft(zone.hashCode(), 3); }
    public String toString() { return local.toString() + offset + (offset == zone ? "" : "[" + zone + "]"); }
}
