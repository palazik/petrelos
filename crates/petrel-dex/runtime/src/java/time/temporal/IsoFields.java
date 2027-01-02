// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoField.*;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Map;

/** Quarters of a year, and the weeks of ISO 8601. */
public final class IsoFields {
    public static final TemporalField DAY_OF_QUARTER = Field.DAY_OF_QUARTER;
    public static final TemporalField QUARTER_OF_YEAR = Field.QUARTER_OF_YEAR;
    public static final TemporalField WEEK_OF_WEEK_BASED_YEAR = Field.WEEK_OF_WEEK_BASED_YEAR;
    public static final TemporalField WEEK_BASED_YEAR = Field.WEEK_BASED_YEAR;
    public static final TemporalUnit WEEK_BASED_YEARS = Unit.WEEK_BASED_YEARS;
    public static final TemporalUnit QUARTER_MONTHS = Unit.QUARTERS;

    private IsoFields() {}

    /** The Thursday of a week is in the year that the week belongs to. */
    private static LocalDate thursday(TemporalAccessor temporal) {
        LocalDate date = LocalDate.from(temporal);
        return date.plusDays(4 - date.getDayOfWeek().getValue());
    }

    private static int weeks(int year) {
        int first = LocalDate.of(year, 1, 1).getDayOfWeek().getValue();
        return first == 4 || first == 3 && java.time.Year.isLeap(year) ? 53 : 52;
    }

    private enum Unit implements TemporalUnit {
        WEEK_BASED_YEARS("WeekBasedYears", Duration.ofSeconds(31556952)), QUARTERS("Quarters", Duration.ofSeconds(31556952 / 4));

        private final String name;
        private final Duration length;

        Unit(String name, Duration length) {
            this.name = name;
            this.length = length;
        }

        public Duration getDuration() { return length; }
        public boolean isDurationEstimated() { return true; }
        public boolean isDateBased() { return true; }
        public boolean isTimeBased() { return false; }
        public boolean isSupportedBy(Temporal temporal) { return temporal.isSupported(EPOCH_DAY); }

        @SuppressWarnings("unchecked") public <R extends Temporal> R addTo(R temporal, long count) {
            if (this == QUARTERS) return (R) temporal.plus(count / 4, ChronoUnit.YEARS).plus(count % 4 * 3, ChronoUnit.MONTHS);
            return (R) temporal.with(WEEK_BASED_YEAR, Math.addExact(temporal.get(WEEK_BASED_YEAR), count));
        }

        public long between(Temporal from, Temporal to) {
            if (from.getClass() != to.getClass()) return from.until(to, this);
            if (this == QUARTERS) return from.until(to, ChronoUnit.MONTHS) / 3;
            return to.getLong(WEEK_BASED_YEAR) - from.getLong(WEEK_BASED_YEAR);
        }

        public String toString() { return name; }
    }

    private enum Field implements TemporalField {
        DAY_OF_QUARTER("DayOfQuarter", ChronoUnit.DAYS, QUARTER_MONTHS, ValueRange.of(1, 90, 92)),
        QUARTER_OF_YEAR("QuarterOfYear", QUARTER_MONTHS, ChronoUnit.YEARS, ValueRange.of(1, 4)),
        WEEK_OF_WEEK_BASED_YEAR("WeekOfWeekBasedYear", ChronoUnit.WEEKS, WEEK_BASED_YEARS, ValueRange.of(1, 52, 53)),
        WEEK_BASED_YEAR("WeekBasedYear", WEEK_BASED_YEARS, ChronoUnit.FOREVER, YEAR.range());

        private final String name;
        private final TemporalUnit base, whole;
        private final ValueRange range;

        Field(String name, TemporalUnit base, TemporalUnit whole, ValueRange range) {
            this.name = name;
            this.base = base;
            this.whole = whole;
            this.range = range;
        }

        public TemporalUnit getBaseUnit() { return base; }
        public TemporalUnit getRangeUnit() { return whole; }
        public ValueRange range() { return range; }
        public boolean isDateBased() { return true; }
        public boolean isTimeBased() { return false; }
        public String toString() { return name; }
        public String getDisplayName(Locale locale) { return this == WEEK_OF_WEEK_BASED_YEAR ? "week" : name; }

        public boolean isSupportedBy(TemporalAccessor temporal) {
            switch (this) {
                case DAY_OF_QUARTER: return temporal.isSupported(DAY_OF_YEAR) && temporal.isSupported(MONTH_OF_YEAR) && temporal.isSupported(YEAR);
                case QUARTER_OF_YEAR: return temporal.isSupported(MONTH_OF_YEAR);
                default: return temporal.isSupported(EPOCH_DAY);
            }
        }

        private void check(TemporalAccessor temporal) {
            if (!isSupportedBy(temporal)) throw new UnsupportedTemporalTypeException("Unsupported field: " + name);
        }

        public ValueRange rangeRefinedBy(TemporalAccessor temporal) {
            check(temporal);
            if (this == DAY_OF_QUARTER) {
                long quarter = temporal.getLong(IsoFields.QUARTER_OF_YEAR);
                return ValueRange.of(1, quarter == 1 ? java.time.Year.isLeap(temporal.getLong(YEAR)) ? 91 : 90 : quarter == 2 ? 91 : 92);
            }
            return this == WEEK_OF_WEEK_BASED_YEAR ? ValueRange.of(1, weeks(thursday(temporal).getYear())) : range;
        }

        public long getFrom(TemporalAccessor temporal) {
            check(temporal);
            switch (this) {
                case DAY_OF_QUARTER: {
                    int month = temporal.get(MONTH_OF_YEAR);
                    LocalDate first = LocalDate.of(temporal.get(YEAR), (month - 1) / 3 * 3 + 1, 1);
                    return temporal.get(DAY_OF_YEAR) - first.getDayOfYear() + 1;
                }
                case QUARTER_OF_YEAR: return (temporal.getLong(MONTH_OF_YEAR) + 2) / 3;
                case WEEK_OF_WEEK_BASED_YEAR: return (thursday(temporal).getDayOfYear() - 1) / 7 + 1;
                default: return thursday(temporal).getYear();
            }
        }

        @SuppressWarnings("unchecked") public <R extends Temporal> R adjustInto(R temporal, long value) {
            if (this == WEEK_BASED_YEAR) {
                check(temporal);
                int year = range.checkValidIntValue(value, this);
                LocalDate date = LocalDate.from(temporal);
                long week = Math.min(WEEK_OF_WEEK_BASED_YEAR.getFrom(date), weeks(year));
                LocalDate fourth = LocalDate.of(year, 1, 4);
                return (R) temporal.with(fourth.plusDays(date.getDayOfWeek().getValue() - fourth.getDayOfWeek().getValue() + (week - 1) * 7));
            }
            if (this == WEEK_OF_WEEK_BASED_YEAR) range.checkValidValue(value, this);
            long now = getFrom(temporal);
            range.checkValidValue(value, this);
            if (this == QUARTER_OF_YEAR) return (R) temporal.with(MONTH_OF_YEAR, temporal.getLong(MONTH_OF_YEAR) + (value - now) * 3);
            if (this == DAY_OF_QUARTER) return (R) temporal.with(DAY_OF_YEAR, temporal.getLong(DAY_OF_YEAR) + value - now);
            return (R) temporal.plus(Math.subtractExact(value, now), ChronoUnit.WEEKS);
        }

        public TemporalAccessor resolve(Map<TemporalField, Long> fields, TemporalAccessor partial, ResolverStyle style) {
            if (this == DAY_OF_QUARTER) {
                Long year = fields.get(YEAR), quarter = fields.get(IsoFields.QUARTER_OF_YEAR);
                if (year == null || quarter == null) return null;
                int y = YEAR.checkValidIntValue(year);
                long days = fields.get(IsoFields.DAY_OF_QUARTER);
                LocalDate first;
                if (style == ResolverStyle.LENIENT) {
                    first = LocalDate.of(y, 1, 1).plusMonths(Math.multiplyExact(Math.subtractExact(quarter, 1L), 3L));
                    days = Math.subtractExact(days, 1L);
                } else {
                    first = LocalDate.of(y, (IsoFields.QUARTER_OF_YEAR.range().checkValidIntValue(quarter, IsoFields.QUARTER_OF_YEAR) - 1) * 3 + 1, 1);
                    (style == ResolverStyle.STRICT ? rangeRefinedBy(first) : range).checkValidValue(days, this);
                    days--;
                }
                for (TemporalField used : new TemporalField[] {this, YEAR, IsoFields.QUARTER_OF_YEAR}) fields.remove(used);
                return first.plusDays(days);
            }
            if (this != WEEK_OF_WEEK_BASED_YEAR) return null;
            Long year = fields.get(IsoFields.WEEK_BASED_YEAR), day = fields.get(DAY_OF_WEEK);
            if (year == null || day == null) return null;
            int y = YEAR.range().checkValidIntValue(year, IsoFields.WEEK_BASED_YEAR);
            long week = fields.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), d = day;
            LocalDate fourth = LocalDate.of(y, 1, 4);
            if (style != ResolverStyle.LENIENT) {
                DAY_OF_WEEK.checkValidValue(d);
                (style == ResolverStyle.STRICT ? ValueRange.of(1, weeks(y)) : range).checkValidValue(week, this);
            }
            for (TemporalField used : new TemporalField[] {this, IsoFields.WEEK_BASED_YEAR, DAY_OF_WEEK}) fields.remove(used);
            return fourth.plusWeeks(Math.subtractExact(week, 1L)).plusDays(Math.subtractExact(d, (long) fourth.getDayOfWeek().getValue()));
        }
    }
}
