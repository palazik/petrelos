// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoUnit.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.format.DateTimeParseException;
import java.time.temporal.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Duration implements TemporalAmount, Comparable<Duration>, java.io.Serializable {
    public static final Duration ZERO = new Duration(0, 0);
    private static final long BILLION = 1000000000L;
    private static final BigInteger BIG = BigInteger.valueOf(BILLION);

    private final long seconds;
    private final int nanos;

    private Duration(long seconds, int nanos) {
        this.seconds = seconds;
        this.nanos = nanos;
    }

    private static Duration of(long seconds, int nanos) { return (seconds | nanos) == 0 ? ZERO : new Duration(seconds, nanos); }
    public static Duration ofDays(long days) { return of(Math.multiplyExact(days, 86400L), 0); }
    public static Duration ofHours(long hours) { return of(Math.multiplyExact(hours, 3600L), 0); }
    public static Duration ofMinutes(long minutes) { return of(Math.multiplyExact(minutes, 60L), 0); }
    public static Duration ofSeconds(long seconds) { return of(seconds, 0); }
    public static Duration ofSeconds(long seconds, long nanos) { return of(Math.addExact(seconds, Math.floorDiv(nanos, BILLION)), (int) Math.floorMod(nanos, BILLION)); }
    public static Duration ofMillis(long millis) { return of(Math.floorDiv(millis, 1000L), (int) Math.floorMod(millis, 1000L) * 1000000); }
    public static Duration ofNanos(long nanos) { return of(Math.floorDiv(nanos, BILLION), (int) Math.floorMod(nanos, BILLION)); }
    public static Duration of(long count, TemporalUnit unit) { return ZERO.plus(count, unit); }

    public static Duration from(TemporalAmount amount) {
        Duration sum = ZERO;
        for (TemporalUnit unit : amount.getUnits()) sum = sum.plus(amount.get(unit), unit);
        return sum;
    }

    public static Duration between(Temporal from, Temporal to) {
        try {
            return ofNanos(from.until(to, NANOS));
        } catch (DateTimeException | ArithmeticException e) {
            long seconds = from.until(to, SECONDS), nanos;
            try {
                nanos = to.getLong(ChronoField.NANO_OF_SECOND) - from.getLong(ChronoField.NANO_OF_SECOND);
                if (seconds > 0 && nanos < 0) seconds++;
                else if (seconds < 0 && nanos > 0) seconds--;
            } catch (DateTimeException without) {
                nanos = 0;
            }
            return ofSeconds(seconds, nanos);
        }
    }

    private static String digits(CharSequence text, int[] at) {
        int from = at[0];
        while (at[0] < text.length() && (Character.isDigit(text.charAt(at[0])) || at[0] == from && (text.charAt(from) == '-' || text.charAt(from) == '+'))) at[0]++;
        return text.subSequence(from, at[0]).toString();
    }

    public static Duration parse(CharSequence text) {
        int[] at = {0};
        int size = text.length();
        try {
            boolean minus = size > 0 && text.charAt(0) == '-';
            if (size > 0 && (minus || text.charAt(0) == '+')) at[0]++;
            if (at[0] >= size || Character.toUpperCase(text.charAt(at[0]++)) != 'P' || at[0] == size) throw new NumberFormatException();
            BigInteger sum = BigInteger.ZERO;
            String order = "DTHMS";
            int next = 0;
            boolean some = false;
            while (at[0] < size) {
                if (Character.toUpperCase(text.charAt(at[0])) == 'T') {
                    if (next > 1 || ++at[0] == size) throw new NumberFormatException();
                    next = 2;
                    continue;
                }
                String number = digits(text, at), rest = "";
                if (number.isEmpty() || number.equals("-") || number.equals("+") || at[0] == size) throw new NumberFormatException();
                boolean part = text.charAt(at[0]) == '.' || text.charAt(at[0]) == ',';
                if (part) {
                    int from = ++at[0];
                    while (at[0] < size && Character.isDigit(text.charAt(at[0]))) at[0]++;
                    rest = text.subSequence(from, at[0]).toString();
                    if (rest.length() > 9 || at[0] == size) throw new NumberFormatException();
                }
                int unit = order.indexOf(Character.toUpperCase(text.charAt(at[0]++)));
                if (unit < next || unit == 1 || part && unit != 4) throw new NumberFormatException();
                long value = Long.parseLong(number);
                long scaled = Math.multiplyExact(value, unit == 0 ? 86400L : unit == 2 ? 3600L : unit == 3 ? 60L : 1L);
                sum = sum.add(BigInteger.valueOf(scaled).multiply(BIG));
                if (!rest.isEmpty()) {
                    long nanos = Long.parseLong((rest + "000000000").substring(0, 9));
                    sum = sum.add(BigInteger.valueOf(number.charAt(0) == '-' ? -nanos : nanos));
                }
                next = unit + 1;
                some = true;
            }
            if (!some) throw new NumberFormatException();
            return of(minus ? sum.negate() : sum);
        } catch (NumberFormatException e) {
            throw new DateTimeParseException("Text cannot be parsed to a Duration", text, 0);
        } catch (ArithmeticException e) {
            throw new DateTimeParseException("Text cannot be parsed to a Duration: overflow", text, 0, e);
        }
    }

    private static Duration of(BigInteger nanos) {
        BigInteger[] parts = nanos.divideAndRemainder(BIG);
        if (parts[0].bitLength() > 63) throw new ArithmeticException("Exceeds capacity of Duration: " + nanos);
        return ofSeconds(parts[0].longValue(), parts[1].intValue());
    }

    private BigInteger big() { return BigInteger.valueOf(seconds).multiply(BIG).add(BigInteger.valueOf(nanos)); }

    public long get(TemporalUnit unit) {
        if (unit == SECONDS) return seconds;
        if (unit == NANOS) return nanos;
        throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
    }

    public List<TemporalUnit> getUnits() { return Collections.unmodifiableList(Arrays.<TemporalUnit>asList(SECONDS, NANOS)); }
    public boolean isPositive() { return (seconds | nanos) > 0; }
    public boolean isZero() { return (seconds | nanos) == 0; }
    public boolean isNegative() { return seconds < 0; }
    public long getSeconds() { return seconds; }
    public int getNano() { return nanos; }
    public Duration withSeconds(long seconds) { return of(seconds, nanos); }
    public Duration withNanos(int nanos) { return of(seconds, ChronoField.NANO_OF_SECOND.checkValidIntValue(nanos)); }
    public Duration plus(Duration other) { return ofSeconds(Math.addExact(seconds, other.seconds), (long) nanos + other.nanos); }

    public Duration plus(long count, TemporalUnit unit) {
        if (unit == DAYS) return plusDays(count);
        if (unit.isDurationEstimated()) throw new UnsupportedTemporalTypeException("Unit must not have an estimated duration");
        if (count == 0) return this;
        if (unit == NANOS) return plusNanos(count);
        if (unit == MICROS) return plusSeconds(count / 1000000).plusNanos(count % 1000000 * 1000);
        if (unit == MILLIS) return plusMillis(count);
        if (unit == SECONDS) return plusSeconds(count);
        return plus(unit.getDuration().multipliedBy(count));
    }

    public Duration plusDays(long days) { return plusSeconds(Math.multiplyExact(days, 86400L)); }
    public Duration plusHours(long hours) { return plusSeconds(Math.multiplyExact(hours, 3600L)); }
    public Duration plusMinutes(long minutes) { return plusSeconds(Math.multiplyExact(minutes, 60L)); }
    public Duration plusSeconds(long more) { return of(Math.addExact(seconds, more), nanos); }
    public Duration plusMillis(long millis) { return plusSeconds(millis / 1000).plusNanos(millis % 1000 * 1000000); }
    public Duration plusNanos(long more) { return ofSeconds(Math.addExact(seconds, more / BILLION), nanos + more % BILLION); }
    public Duration minus(Duration other) { return other.seconds == Long.MIN_VALUE ? plus(Long.MAX_VALUE, -other.nanos).plusSeconds(1) : plus(-other.seconds, -other.nanos); }
    private Duration plus(long moreSeconds, int moreNanos) { return ofSeconds(Math.addExact(seconds, moreSeconds), (long) nanos + moreNanos); }
    public Duration minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public Duration minusDays(long days) { return minus(days, DAYS); }
    public Duration minusHours(long hours) { return minus(hours, HOURS); }
    public Duration minusMinutes(long minutes) { return minus(minutes, MINUTES); }
    public Duration minusSeconds(long count) { return minus(count, SECONDS); }
    public Duration minusMillis(long millis) { return minus(millis, MILLIS); }
    public Duration minusNanos(long count) { return minus(count, NANOS); }

    public Duration multipliedBy(long by) {
        if (by == 0) return ZERO;
        return by == 1 ? this : of(big().multiply(BigInteger.valueOf(by)));
    }

    public Duration dividedBy(long by) {
        if (by == 0) throw new ArithmeticException("Cannot divide by zero");
        return by == 1 ? this : of(big().divide(BigInteger.valueOf(by)));
    }

    public long dividedBy(Duration by) {
        if (by.isZero()) throw new ArithmeticException("Cannot divide by zero");
        return big().divide(by.big()).longValueExact();
    }

    public Duration negated() { return multipliedBy(-1); }
    public Duration abs() { return isNegative() ? negated() : this; }
    public Temporal addTo(Temporal temporal) { return change(temporal, 1); }
    public Temporal subtractFrom(Temporal temporal) { return change(temporal, -1); }

    private Temporal change(Temporal temporal, int way) {
        if (seconds != 0) temporal = way > 0 ? temporal.plus(seconds, SECONDS) : temporal.minus(seconds, SECONDS);
        if (nanos != 0) temporal = way > 0 ? temporal.plus(nanos, NANOS) : temporal.minus(nanos, NANOS);
        return temporal;
    }

    public long toDays() { return seconds / 86400; }
    public long toHours() { return seconds / 3600; }
    public long toMinutes() { return seconds / 60; }
    public long toSeconds() { return seconds; }

    public long toMillis() {
        // A negative time has nanoseconds that go the other way.
        boolean back = seconds < 0 && nanos > 0;
        return Math.addExact(Math.multiplyExact(back ? seconds + 1 : seconds, 1000L), (long) (back ? nanos - BILLION : nanos) / 1000000);
    }

    public long toNanos() {
        boolean back = seconds < 0 && nanos > 0;
        return Math.addExact(Math.multiplyExact(back ? seconds + 1 : seconds, BILLION), back ? nanos - BILLION : nanos);
    }

    public long toDaysPart() { return seconds / 86400; }
    public int toHoursPart() { return (int) (toHours() % 24); }
    public int toMinutesPart() { return (int) (toMinutes() % 60); }
    public int toSecondsPart() { return (int) (seconds % 60); }
    public int toMillisPart() { return nanos / 1000000; }
    public int toNanosPart() { return nanos; }

    public Duration truncatedTo(TemporalUnit unit) {
        if (unit == SECONDS && (seconds >= 0 || nanos == 0)) return of(seconds, 0);
        if (unit == NANOS) return this;
        Duration length = unit.getDuration();
        if (length.seconds > 86400) throw new UnsupportedTemporalTypeException("Unit is too large to be used for truncation");
        long size = length.toNanos();
        if (86400 * BILLION % size != 0) throw new UnsupportedTemporalTypeException("Unit must divide into a standard day without remainder");
        long now = seconds % 86400 * BILLION + nanos;
        return plusNanos(now / size * size - now);
    }

    public int compareTo(Duration other) { return seconds != other.seconds ? Long.compare(seconds, other.seconds) : nanos - other.nanos; }
    public boolean equals(Object other) { return other instanceof Duration && compareTo((Duration) other) == 0; }
    public int hashCode() { return Long.hashCode(seconds) + 51 * nanos; }

    public String toString() {
        if (isZero()) return "PT0S";
        boolean back = seconds < 0 && nanos > 0;
        long whole = back ? seconds + 1 : seconds, hours = whole / 3600;
        int minutes = (int) (whole % 3600 / 60), rest = (int) (whole % 60);
        StringBuilder out = new StringBuilder("PT");
        if (hours != 0) out.append(hours).append('H');
        if (minutes != 0) out.append(minutes).append('M');
        if (rest == 0 && nanos == 0) return out.toString();
        out.append(back && rest == 0 ? "-0" : "" + rest);
        if (nanos != 0) {
            String part = Long.toString(BILLION + (back ? BILLION - nanos : nanos)).substring(1);
            int end = 9;
            while (part.charAt(end - 1) == '0') end--;
            out.append('.').append(part, 0, end);
        }
        return out.append('S').toString();
    }
}
