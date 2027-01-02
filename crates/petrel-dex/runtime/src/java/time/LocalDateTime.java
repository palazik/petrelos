// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.ChronoLocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;

public final class LocalDateTime implements Temporal, TemporalAdjuster, ChronoLocalDateTime<LocalDate>, java.io.Serializable {
    public static final LocalDateTime MIN = new LocalDateTime(LocalDate.MIN, LocalTime.MIN), MAX = new LocalDateTime(LocalDate.MAX, LocalTime.MAX);

    private final LocalDate date;
    private final LocalTime time;

    private LocalDateTime(LocalDate date, LocalTime time) {
        this.date = date;
        this.time = time;
    }

    public static LocalDateTime now() { return now(Clock.systemDefaultZone()); }
    public static LocalDateTime now(ZoneId zone) { return now(Clock.system(zone)); }
    public static LocalDateTime now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static LocalDateTime of(int year, Month month, int day, int hour, int minute) { return of(year, month.getValue(), day, hour, minute, 0, 0); }
    public static LocalDateTime of(int year, Month month, int day, int hour, int minute, int second) { return of(year, month.getValue(), day, hour, minute, second, 0); }
    public static LocalDateTime of(int year, Month month, int day, int hour, int minute, int second, int nano) { return of(year, month.getValue(), day, hour, minute, second, nano); }
    public static LocalDateTime of(int year, int month, int day, int hour, int minute) { return of(year, month, day, hour, minute, 0, 0); }
    public static LocalDateTime of(int year, int month, int day, int hour, int minute, int second) { return of(year, month, day, hour, minute, second, 0); }

    public static LocalDateTime of(int year, int month, int day, int hour, int minute, int second, int nano) {
        return new LocalDateTime(LocalDate.of(year, month, day), LocalTime.of(hour, minute, second, nano));
    }

    public static LocalDateTime of(LocalDate date, LocalTime time) {
        java.util.Objects.requireNonNull(date, "date");
        java.util.Objects.requireNonNull(time, "time");
        return new LocalDateTime(date, time);
    }

    public static LocalDateTime ofInstant(Instant instant, ZoneId zone) { return ofEpochSecond(instant.getEpochSecond(), instant.getNano(), zone.getRules().getOffset(instant)); }

    public static LocalDateTime ofEpochSecond(long second, int nano, ZoneOffset offset) {
        NANO_OF_SECOND.checkValidValue(nano);
        long local = second + offset.getTotalSeconds();
        return new LocalDateTime(LocalDate.ofEpochDay(Math.floorDiv(local, 86400L)), LocalTime.ofNanoOfDay(Math.floorMod(local, 86400L) * LocalTime.BILLION + nano));
    }

    public static LocalDateTime from(TemporalAccessor temporal) {
        if (temporal instanceof LocalDateTime) return (LocalDateTime) temporal;
        if (temporal instanceof ZonedDateTime) return ((ZonedDateTime) temporal).toLocalDateTime();
        if (temporal instanceof OffsetDateTime) return ((OffsetDateTime) temporal).toLocalDateTime();
        try {
            return new LocalDateTime(LocalDate.from(temporal), LocalTime.from(temporal));
        } catch (DateTimeException e) {
            throw Month.cannot("LocalDateTime", temporal, e);
        }
    }

    public static LocalDateTime parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME); }
    public static LocalDateTime parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, LocalDateTime::from); }

    private LocalDateTime with(LocalDate date, LocalTime time) { return this.date == date && this.time == time ? this : new LocalDateTime(date, time); }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field.isDateBased() || field.isTimeBased() : field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return ChronoLocalDateTime.super.isSupported(unit); }

    public ValueRange range(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.rangeRefinedBy(this);
        return field.isTimeBased() ? time.range(field) : date.range(field);
    }

    public int get(TemporalField field) { return ChronoLocalDateTime.super.get(field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        return field.isTimeBased() ? time.getLong(field) : date.getLong(field);
    }

    public LocalDate toLocalDate() { return date; }
    public LocalTime toLocalTime() { return time; }
    public int getYear() { return date.getYear(); }
    public int getMonthValue() { return date.getMonthValue(); }
    public Month getMonth() { return date.getMonth(); }
    public int getDayOfMonth() { return date.getDayOfMonth(); }
    public int getDayOfYear() { return date.getDayOfYear(); }
    public DayOfWeek getDayOfWeek() { return date.getDayOfWeek(); }
    public int getHour() { return time.getHour(); }
    public int getMinute() { return time.getMinute(); }
    public int getSecond() { return time.getSecond(); }
    public int getNano() { return time.getNano(); }

    public LocalDateTime with(TemporalAdjuster adjuster) {
        if (adjuster instanceof LocalDate) return with((LocalDate) adjuster, time);
        if (adjuster instanceof LocalTime) return with(date, (LocalTime) adjuster);
        return adjuster instanceof LocalDateTime ? (LocalDateTime) adjuster : (LocalDateTime) adjuster.adjustInto(this);
    }

    public LocalDateTime with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        return field.isTimeBased() ? with(date, time.with(field, value)) : with(date.with(field, value), time);
    }

    public LocalDateTime withYear(int year) { return with(date.withYear(year), time); }
    public LocalDateTime withMonth(int month) { return with(date.withMonth(month), time); }
    public LocalDateTime withDayOfMonth(int day) { return with(date.withDayOfMonth(day), time); }
    public LocalDateTime withDayOfYear(int day) { return with(date.withDayOfYear(day), time); }
    public LocalDateTime withHour(int hour) { return with(date, time.withHour(hour)); }
    public LocalDateTime withMinute(int minute) { return with(date, time.withMinute(minute)); }
    public LocalDateTime withSecond(int second) { return with(date, time.withSecond(second)); }
    public LocalDateTime withNano(int nano) { return with(date, time.withNano(nano)); }
    public LocalDateTime truncatedTo(TemporalUnit unit) { return with(date, time.truncatedTo(unit)); }

    public LocalDateTime plus(TemporalAmount amount) { return amount instanceof Period ? with(date.plus(amount), time) : (LocalDateTime) amount.addTo(this); }
    public LocalDateTime minus(TemporalAmount amount) { return amount instanceof Period ? with(date.minus(amount), time) : (LocalDateTime) amount.subtractFrom(this); }

    public LocalDateTime plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        if (!unit.isTimeBased()) return with(date.plus(count, unit), time);
        long size = unit.getDuration().toNanos(), day = LocalTime.DAY / size;
        return add(count / day, count % day * size);
    }

    /** Nanoseconds of less than a day. */
    private LocalDateTime add(long days, long nanos) {
        long now = time.toNanoOfDay() + nanos;
        long rest = Math.floorMod(now, LocalTime.DAY);
        LocalTime next = nanos == 0 ? time : LocalTime.ofNanoOfDay(rest);
        return with(date.plusDays(days + Math.floorDiv(now, LocalTime.DAY)), next);
    }

    public LocalDateTime minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public LocalDateTime plusYears(long count) { return with(date.plusYears(count), time); }
    public LocalDateTime plusMonths(long count) { return with(date.plusMonths(count), time); }
    public LocalDateTime plusWeeks(long count) { return with(date.plusWeeks(count), time); }
    public LocalDateTime plusDays(long count) { return with(date.plusDays(count), time); }
    public LocalDateTime plusHours(long count) { return plus(count, HOURS); }
    public LocalDateTime plusMinutes(long count) { return plus(count, MINUTES); }
    public LocalDateTime plusSeconds(long count) { return plus(count, SECONDS); }
    public LocalDateTime plusNanos(long count) { return plus(count, NANOS); }
    public LocalDateTime minusYears(long count) { return with(date.minusYears(count), time); }
    public LocalDateTime minusMonths(long count) { return with(date.minusMonths(count), time); }
    public LocalDateTime minusWeeks(long count) { return with(date.minusWeeks(count), time); }
    public LocalDateTime minusDays(long count) { return with(date.minusDays(count), time); }
    public LocalDateTime minusHours(long count) { return minus(count, HOURS); }
    public LocalDateTime minusMinutes(long count) { return minus(count, MINUTES); }
    public LocalDateTime minusSeconds(long count) { return minus(count, SECONDS); }
    public LocalDateTime minusNanos(long count) { return minus(count, NANOS); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.localDate() ? (R) date : ChronoLocalDateTime.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return ChronoLocalDateTime.super.adjustInto(temporal); }

    public long until(Temporal other, TemporalUnit unit) {
        LocalDateTime end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        if (!unit.isTimeBased()) {
            LocalDate day = end.date;
            if (day.isAfter(date) && end.time.isBefore(time)) day = day.minusDays(1);
            else if (day.isBefore(date) && end.time.isAfter(time)) day = day.plusDays(1);
            return date.until(day, unit);
        }
        long days = end.date.toEpochDay() - date.toEpochDay(), rest = end.time.toNanoOfDay() - time.toNanoOfDay();
        if (days > 0 && rest < 0) {
            days--;
            rest += LocalTime.DAY;
        } else if (days < 0 && rest > 0) {
            days++;
            rest -= LocalTime.DAY;
        }
        long size = unit.getDuration().toNanos();
        return Math.addExact(Math.multiplyExact(days, LocalTime.DAY / size), rest / size);
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public OffsetDateTime atOffset(ZoneOffset offset) { return OffsetDateTime.of(this, offset); }
    public ZonedDateTime atZone(ZoneId zone) { return ZonedDateTime.of(this, zone); }

    private int compare(LocalDateTime other) {
        int by = date.compareTo(other.date);
        return by == 0 ? time.compareTo(other.time) : by;
    }

    public int compareTo(ChronoLocalDateTime<?> other) { return other instanceof LocalDateTime ? compare((LocalDateTime) other) : ChronoLocalDateTime.super.compareTo(other); }
    public boolean isAfter(ChronoLocalDateTime<?> other) { return other instanceof LocalDateTime ? compare((LocalDateTime) other) > 0 : ChronoLocalDateTime.super.isAfter(other); }
    public boolean isBefore(ChronoLocalDateTime<?> other) { return other instanceof LocalDateTime ? compare((LocalDateTime) other) < 0 : ChronoLocalDateTime.super.isBefore(other); }
    public boolean isEqual(ChronoLocalDateTime<?> other) { return other instanceof LocalDateTime ? compare((LocalDateTime) other) == 0 : ChronoLocalDateTime.super.isEqual(other); }
    public boolean equals(Object other) { return other instanceof LocalDateTime && compare((LocalDateTime) other) == 0; }
    public int hashCode() { return date.hashCode() ^ time.hashCode(); }
    public String toString() { return date + "T" + time; }
}
