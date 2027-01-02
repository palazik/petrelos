// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.format.DateTimeFormatter;
import java.time.temporal.*;

public final class LocalTime implements Temporal, TemporalAdjuster, Comparable<LocalTime>, java.io.Serializable {
    static final long BILLION = 1000000000L, DAY = 86400 * BILLION;
    public static final LocalTime MIN = new LocalTime(0, 0, 0, 0), MAX = new LocalTime(23, 59, 59, 999999999);
    public static final LocalTime MIDNIGHT = MIN, NOON = new LocalTime(12, 0, 0, 0);

    private final byte hour, minute, second;
    private final int nano;

    private LocalTime(int hour, int minute, int second, int nano) {
        this.hour = (byte) hour;
        this.minute = (byte) minute;
        this.second = (byte) second;
        this.nano = nano;
    }

    public static LocalTime now() { return now(Clock.systemDefaultZone()); }
    public static LocalTime now(ZoneId zone) { return now(Clock.system(zone)); }
    public static LocalTime now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static LocalTime of(int hour, int minute) { return of(hour, minute, 0, 0); }
    public static LocalTime of(int hour, int minute, int second) { return of(hour, minute, second, 0); }

    public static LocalTime of(int hour, int minute, int second, int nano) {
        HOUR_OF_DAY.checkValidValue(hour);
        MINUTE_OF_HOUR.checkValidValue(minute);
        SECOND_OF_MINUTE.checkValidValue(second);
        NANO_OF_SECOND.checkValidValue(nano);
        return new LocalTime(hour, minute, second, nano);
    }

    public static LocalTime ofInstant(Instant instant, ZoneId zone) {
        long second = Math.floorMod(instant.getEpochSecond() + zone.getRules().getOffset(instant).getTotalSeconds(), 86400L);
        return ofNanoOfDay(second * BILLION + instant.getNano());
    }

    public static LocalTime ofSecondOfDay(long second) { return ofNanoOfDay(SECOND_OF_DAY.checkValidValue(second) * BILLION); }

    public static LocalTime ofNanoOfDay(long nano) {
        NANO_OF_DAY.checkValidValue(nano);
        int second = (int) (nano / BILLION);
        return new LocalTime(second / 3600, second / 60 % 60, second % 60, (int) (nano % BILLION));
    }

    public static LocalTime from(TemporalAccessor temporal) {
        LocalTime time = temporal.query(TemporalQueries.localTime());
        if (time == null) throw Month.cannot("LocalTime", temporal, null);
        return time;
    }

    public static LocalTime parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_LOCAL_TIME); }
    public static LocalTime parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, LocalTime::from); }

    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field.isTimeBased() : field != null && field.isSupportedBy(this); }
    public boolean isSupported(TemporalUnit unit) { return unit instanceof ChronoUnit ? unit.isTimeBased() : unit != null && unit.isSupportedBy(this); }
    public int get(TemporalField field) { return Temporal.super.get(field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        switch ((ChronoField) field) {
            case NANO_OF_SECOND: return nano;
            case NANO_OF_DAY: return toNanoOfDay();
            case MICRO_OF_SECOND: return nano / 1000;
            case MICRO_OF_DAY: return toNanoOfDay() / 1000;
            case MILLI_OF_SECOND: return nano / 1000000;
            case MILLI_OF_DAY: return toNanoOfDay() / 1000000;
            case SECOND_OF_MINUTE: return second;
            case SECOND_OF_DAY: return toSecondOfDay();
            case MINUTE_OF_HOUR: return minute;
            case MINUTE_OF_DAY: return hour * 60 + minute;
            case HOUR_OF_AMPM: return hour % 12;
            case CLOCK_HOUR_OF_AMPM: return hour % 12 == 0 ? 12 : hour % 12;
            case HOUR_OF_DAY: return hour;
            case CLOCK_HOUR_OF_DAY: return hour == 0 ? 24 : hour;
            case AMPM_OF_DAY: return hour / 12;
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public int getHour() { return hour; }
    public int getMinute() { return minute; }
    public int getSecond() { return second; }
    public int getNano() { return nano; }
    public LocalTime with(TemporalAdjuster adjuster) { return adjuster instanceof LocalTime ? (LocalTime) adjuster : (LocalTime) adjuster.adjustInto(this); }

    public LocalTime with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        ((ChronoField) field).checkValidValue(value);
        switch ((ChronoField) field) {
            case NANO_OF_SECOND: return withNano((int) value);
            case NANO_OF_DAY: return ofNanoOfDay(value);
            case MICRO_OF_SECOND: return withNano((int) value * 1000);
            case MICRO_OF_DAY: return ofNanoOfDay(value * 1000);
            case MILLI_OF_SECOND: return withNano((int) value * 1000000);
            case MILLI_OF_DAY: return ofNanoOfDay(value * 1000000);
            case SECOND_OF_MINUTE: return withSecond((int) value);
            case SECOND_OF_DAY: return plusSeconds(value - toSecondOfDay());
            case MINUTE_OF_HOUR: return withMinute((int) value);
            case MINUTE_OF_DAY: return plusMinutes(value - (hour * 60 + minute));
            case HOUR_OF_AMPM: return plusHours(value - hour % 12);
            case CLOCK_HOUR_OF_AMPM: return plusHours(value % 12 - hour % 12);
            case HOUR_OF_DAY: return withHour((int) value);
            case CLOCK_HOUR_OF_DAY: return withHour((int) value % 24);
            case AMPM_OF_DAY: return plusHours((value - hour / 12) * 12);
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public LocalTime withHour(int hour) { return of(hour, minute, second, nano); }
    public LocalTime withMinute(int minute) { return of(hour, minute, second, nano); }
    public LocalTime withSecond(int second) { return of(hour, minute, second, nano); }
    public LocalTime withNano(int nano) { return of(hour, minute, second, nano); }

    public LocalTime truncatedTo(TemporalUnit unit) {
        if (unit == NANOS) return this;
        Duration length = unit.getDuration();
        if (length.getSeconds() > 86400) throw new UnsupportedTemporalTypeException("Unit is too large to be used for truncation");
        long size = length.toNanos();
        if (DAY % size != 0) throw new UnsupportedTemporalTypeException("Unit must divide into a standard day without remainder");
        return ofNanoOfDay(toNanoOfDay() / size * size);
    }

    public LocalTime plus(TemporalAmount amount) { return (LocalTime) amount.addTo(this); }
    public LocalTime minus(TemporalAmount amount) { return (LocalTime) amount.subtractFrom(this); }

    public LocalTime plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        if (!unit.isTimeBased()) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        long size = unit.getDuration().toNanos();
        return plusNanos(count % (DAY / size) * size);
    }

    public LocalTime minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public LocalTime plusHours(long count) { return plus(count, HOURS); }
    public LocalTime plusMinutes(long count) { return plus(count, MINUTES); }
    public LocalTime plusSeconds(long count) { return plus(count, SECONDS); }
    public LocalTime plusNanos(long count) { return count == 0 ? this : ofNanoOfDay(Math.floorMod(toNanoOfDay() + count % DAY, DAY)); }
    public LocalTime minusHours(long count) { return plusHours(-(count % 24)); }
    public LocalTime minusMinutes(long count) { return plusMinutes(-(count % 1440)); }
    public LocalTime minusSeconds(long count) { return plusSeconds(-(count % 86400)); }
    public LocalTime minusNanos(long count) { return plusNanos(-(count % DAY)); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.localTime()) return (R) this;
        return query == TemporalQueries.precision() ? (R) NANOS : query == TemporalQueries.localDate() || query == TemporalQueries.zone() || query == TemporalQueries.offset() ? null : Temporal.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(NANO_OF_DAY, toNanoOfDay()); }

    public long until(Temporal other, TemporalUnit unit) {
        LocalTime end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        if (!unit.isTimeBased()) throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        return (end.toNanoOfDay() - toNanoOfDay()) / unit.getDuration().toNanos();
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public LocalDateTime atDate(LocalDate date) { return LocalDateTime.of(date, this); }
    public OffsetTime atOffset(ZoneOffset offset) { return OffsetTime.of(this, offset); }
    public int toSecondOfDay() { return hour * 3600 + minute * 60 + second; }
    public long toNanoOfDay() { return toSecondOfDay() * BILLION + nano; }
    public long toEpochSecond(LocalDate date, ZoneOffset offset) { return date.toEpochDay() * 86400 + toSecondOfDay() - offset.getTotalSeconds(); }
    public int compareTo(LocalTime other) { return Integer.signum(Long.compare(toNanoOfDay(), other.toNanoOfDay())); }
    public boolean isAfter(LocalTime other) { return compareTo(other) > 0; }
    public boolean isBefore(LocalTime other) { return compareTo(other) < 0; }
    public boolean equals(Object other) { return other instanceof LocalTime && compareTo((LocalTime) other) == 0; }
    public int hashCode() { return Long.hashCode(toNanoOfDay()); }

    static StringBuilder two(StringBuilder out, int value) { return out.append(value < 10 ? "0" : "").append(value); }

    public String toString() {
        StringBuilder out = two(two(new StringBuilder(18), hour).append(':'), minute);
        if (second == 0 && nano == 0) return out.toString();
        two(out.append(':'), second);
        if (nano == 0) return out.toString();
        String part = Integer.toString(1000000000 + nano).substring(1);
        return out.append('.').append(part, 0, nano % 1000000 == 0 ? 3 : nano % 1000 == 0 ? 6 : 9).toString();
    }
}
