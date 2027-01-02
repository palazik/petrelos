// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoField.EPOCH_DAY;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.chrono.Chronology;
import java.time.format.ResolverStyle;
import java.util.Map;

/** Days counted from other first days. */
public final class JulianFields {
    public static final TemporalField JULIAN_DAY = new Count("JulianDay", 2440588);
    public static final TemporalField MODIFIED_JULIAN_DAY = new Count("ModifiedJulianDay", 40587);
    public static final TemporalField RATA_DIE = new Count("RataDie", 719163);

    private JulianFields() {}

    private static final class Count implements TemporalField {
        private final String name;
        private final long ahead;

        Count(String name, long ahead) {
            this.name = name;
            this.ahead = ahead;
        }

        public TemporalUnit getBaseUnit() { return ChronoUnit.DAYS; }
        public TemporalUnit getRangeUnit() { return ChronoUnit.FOREVER; }
        public ValueRange range() { return ValueRange.of(-365243219162L + ahead, 365241780471L + ahead); }
        public boolean isDateBased() { return true; }
        public boolean isTimeBased() { return false; }
        public boolean isSupportedBy(TemporalAccessor temporal) { return temporal.isSupported(EPOCH_DAY); }

        public ValueRange rangeRefinedBy(TemporalAccessor temporal) {
            if (isSupportedBy(temporal)) return range();
            throw new DateTimeException("Unsupported field: " + this);
        }

        public long getFrom(TemporalAccessor temporal) { return temporal.getLong(EPOCH_DAY) + ahead; }

        @SuppressWarnings("unchecked") public <R extends Temporal> R adjustInto(R temporal, long value) {
            if (!range().isValidValue(value)) throw new DateTimeException("Invalid value: " + name + " " + value);
            return (R) temporal.with(EPOCH_DAY, Math.subtractExact(value, ahead));
        }

        public TemporalAccessor resolve(Map<TemporalField, Long> fields, TemporalAccessor partial, ResolverStyle style) {
            return LocalDate.ofEpochDay(Math.subtractExact(fields.remove(this), ahead));
        }

        public String toString() { return name; }
    }
}
