// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.format.DateTimeFormatter;
import java.time.temporal.*;

public final class Instant implements Temporal, TemporalAdjuster, Comparable<Instant>, java.io.Serializable {
    private static final long LEAST = -31557014167219200L, MOST = 31556889864403199L, BILLION = 1000000000L;
    public static final Instant EPOCH = new Instant(0, 0);
    public static final Instant MIN = new Instant(LEAST, 0), MAX = new Instant(MOST, 999999999);

    private final long seconds;
    private final int nanos;

    private Instant(long seconds, int nanos) {
        this.seconds = seconds;
        this.nanos = nanos;
    }

    private static Instant of(long seconds, int nanos) {
        if ((seconds | nanos) == 0) return EPOCH;
        if (seconds < LEAST || seconds > MOST) throw new DateTimeException("Instant exceeds minimum or maximum instant");
        return new Instant(seconds, nanos);
    }

    public static Instant now() { return ofEpochMilli(System.currentTimeMillis()); }
    public static Instant now(Clock clock) { return clock.instant(); }
    public static Instant ofEpochSecond(long seconds) { return of(seconds, 0); }
    public static Instant ofEpochSecond(long seconds, long nanos) { return of(Math.addExact(seconds, Math.floorDiv(nanos, BILLION)), (int) Math.floorMod(nanos, BILLION)); }
    public static Instant ofEpochMilli(long millis) { return of(Math.floorDiv(millis, 1000L), (int) Math.floorMod(millis, 1000L) * 1000000); }
    public static Instant parse(CharSequence text) { return DateTimeFormatter.ISO_INSTANT.parse(text, Instant::from); }

    public static Instant from(TemporalAccessor temporal) {
        if (temporal instanceof Instant) return (Instant) temporal;
        try {
            return ofEpochSecond(temporal.getLong(INSTANT_SECONDS), temporal.get(NANO_OF_SECOND));
        } catch (DateTimeException e) {
            throw Month.cannot("Instant", temporal, e);
        }
    }

    public boolean isSupported(TemporalField field) {
        if (field instanceof ChronoField) return field == INSTANT_SECONDS || field == NANO_OF_SECOND || field == MICRO_OF_SECOND || field == MILLI_OF_SECOND;
        return field != null && field.isSupportedBy(this);
    }

    public boolean isSupported(TemporalUnit unit) {
        if (unit instanceof ChronoUnit) return unit.isTimeBased() || unit == DAYS;
        return unit != null && unit.isSupportedBy(this);
    }

    public int get(TemporalField field) {
        if (!(field instanceof ChronoField)) return range(field).checkValidIntValue(field.getFrom(this), field);
        if (field == INSTANT_SECONDS) INSTANT_SECONDS.checkValidIntValue(seconds);
        return (int) getLong(field);
    }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        switch ((ChronoField) field) {
            case NANO_OF_SECOND: return nanos;
            case MICRO_OF_SECOND: return nanos / 1000;
            case MILLI_OF_SECOND: return nanos / 1000000;
            case INSTANT_SECONDS: return seconds;
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public long getEpochSecond() { return seconds; }
    public int getNano() { return nanos; }
    public Instant with(TemporalAdjuster adjuster) { return (Instant) adjuster.adjustInto(this); }

    public Instant with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        ((ChronoField) field).checkValidValue(value);
        switch ((ChronoField) field) {
            case NANO_OF_SECOND: return of(seconds, (int) value);
            case MICRO_OF_SECOND: return of(seconds, (int) value * 1000);
            case MILLI_OF_SECOND: return of(seconds, (int) value * 1000000);
            case INSTANT_SECONDS: return of(value, nanos);
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public Instant truncatedTo(TemporalUnit unit) {
        if (unit == NANOS) return this;
        Duration length = unit.getDuration();
        if (length.getSeconds() > 86400) throw new UnsupportedTemporalTypeException("Unit is too large to be used for truncation");
        long size = length.toNanos();
        if (86400 * BILLION % size != 0) throw new UnsupportedTemporalTypeException("Unit must divide into a standard day without remainder");
        long now = Math.floorMod(seconds, 86400L) * BILLION + nanos;
        return plusNanos(now / size * size - now);
    }

    public Instant plus(TemporalAmount amount) { return (Instant) amount.addTo(this); }
    public Instant minus(TemporalAmount amount) { return (Instant) amount.subtractFrom(this); }

    public Instant plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        switch ((ChronoUnit) unit) {
            case NANOS: return plusNanos(count);
            case MICROS: return plus(count / 1000000, count % 1000000 * 1000);
            case MILLIS: return plusMillis(count);
            case SECONDS: return plusSeconds(count);
            case MINUTES: case HOURS: case HALF_DAYS: case DAYS:
                return plusSeconds(Math.multiplyExact(count, unit.getDuration().getSeconds()));
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    public Instant minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    private Instant plus(long more, long moreNanos) { return (more | moreNanos) == 0 ? this : ofEpochSecond(Math.addExact(Math.addExact(seconds, more), moreNanos / BILLION), nanos + moreNanos % BILLION); }
    public Instant plusSeconds(long count) { return plus(count, 0L); }
    public Instant plusMillis(long count) { return plus(count / 1000, count % 1000 * 1000000); }
    public Instant plusNanos(long count) { return plus(0L, count); }
    public Instant minusSeconds(long count) { return minus(count, SECONDS); }
    public Instant minusMillis(long count) { return minus(count, MILLIS); }
    public Instant minusNanos(long count) { return minus(count, NANOS); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.precision() ? (R) NANOS : Temporal.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(INSTANT_SECONDS, seconds).with(NANO_OF_SECOND, nanos); }

    public long until(Temporal other, TemporalUnit unit) {
        Instant end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        switch ((ChronoUnit) unit) {
            case NANOS: return nanos(end);
            case MICROS: {
                long all = Math.multiplyExact(Math.subtractExact(end.seconds, seconds), 1000000L);
                int rest = end.nanos - nanos;
                return all > 0 && rest < 0 ? all - 1000000 + (rest + 1000000000) / 1000 : all < 0 && rest > 0 ? all + 1000000 + (rest - 1000000000) / 1000 : Math.addExact(all, (long) rest / 1000);
            }
            case MILLIS: return Math.subtractExact(end.toEpochMilli(), toEpochMilli());
            case SECONDS: case MINUTES: case HOURS: case HALF_DAYS: case DAYS: {
                long all = Math.subtractExact(end.seconds, seconds);
                int rest = end.nanos - nanos;
                if (all > 0 && rest < 0) all--;
                else if (all < 0 && rest > 0) all++;
                return all / unit.getDuration().getSeconds();
            }
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    private long nanos(Instant end) { return Math.addExact(Math.multiplyExact(Math.subtractExact(end.seconds, seconds), BILLION), (long) end.nanos - nanos); }

    public OffsetDateTime atOffset(ZoneOffset offset) { return OffsetDateTime.ofInstant(this, offset); }
    public ZonedDateTime atZone(ZoneId zone) { return ZonedDateTime.ofInstant(this, zone); }

    public long toEpochMilli() {
        if (seconds >= 0 || nanos == 0) return Math.addExact(Math.multiplyExact(seconds, 1000L), (long) nanos / 1000000);
        return Math.addExact(Math.multiplyExact(seconds + 1, 1000L), (long) nanos / 1000000 - 1000);
    }

    public int compareTo(Instant other) { return seconds != other.seconds ? Long.compare(seconds, other.seconds) : nanos - other.nanos; }
    public boolean isAfter(Instant other) { return compareTo(other) > 0; }
    public boolean isBefore(Instant other) { return compareTo(other) < 0; }
    public boolean equals(Object other) { return other instanceof Instant && compareTo((Instant) other) == 0; }
    public int hashCode() { return Long.hashCode(seconds) + 51 * nanos; }
    public String toString() { return DateTimeFormatter.ISO_INSTANT.format(this); }
}
