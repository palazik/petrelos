// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoUnit.*;

import java.util.Locale;

public enum ChronoField implements TemporalField {
    NANO_OF_SECOND("NanoOfSecond", NANOS, SECONDS, 0, 999999999), NANO_OF_DAY("NanoOfDay", NANOS, DAYS, 0, 86400000000000L - 1),
    MICRO_OF_SECOND("MicroOfSecond", MICROS, SECONDS, 0, 999999), MICRO_OF_DAY("MicroOfDay", MICROS, DAYS, 0, 86400000000L - 1),
    MILLI_OF_SECOND("MilliOfSecond", MILLIS, SECONDS, 0, 999), MILLI_OF_DAY("MilliOfDay", MILLIS, DAYS, 0, 86400000 - 1),
    SECOND_OF_MINUTE("SecondOfMinute", SECONDS, MINUTES, 0, 59), SECOND_OF_DAY("SecondOfDay", SECONDS, DAYS, 0, 86400 - 1),
    MINUTE_OF_HOUR("MinuteOfHour", MINUTES, HOURS, 0, 59), MINUTE_OF_DAY("MinuteOfDay", MINUTES, DAYS, 0, 1440 - 1),
    HOUR_OF_AMPM("HourOfAmPm", HOURS, HALF_DAYS, 0, 11), CLOCK_HOUR_OF_AMPM("ClockHourOfAmPm", HOURS, HALF_DAYS, 1, 12),
    HOUR_OF_DAY("HourOfDay", HOURS, DAYS, 0, 23), CLOCK_HOUR_OF_DAY("ClockHourOfDay", HOURS, DAYS, 1, 24),
    AMPM_OF_DAY("AmPmOfDay", HALF_DAYS, DAYS, 0, 1), DAY_OF_WEEK("DayOfWeek", DAYS, WEEKS, 1, 7),
    ALIGNED_DAY_OF_WEEK_IN_MONTH("AlignedDayOfWeekInMonth", DAYS, WEEKS, 1, 7),
    ALIGNED_DAY_OF_WEEK_IN_YEAR("AlignedDayOfWeekInYear", DAYS, WEEKS, 1, 7),
    DAY_OF_MONTH("DayOfMonth", DAYS, MONTHS, ValueRange.of(1, 28, 31)), DAY_OF_YEAR("DayOfYear", DAYS, YEARS, ValueRange.of(1, 365, 366)),
    EPOCH_DAY("EpochDay", DAYS, FOREVER, -365243219162L, 365241780471L),
    ALIGNED_WEEK_OF_MONTH("AlignedWeekOfMonth", WEEKS, MONTHS, ValueRange.of(1, 4, 5)),
    ALIGNED_WEEK_OF_YEAR("AlignedWeekOfYear", WEEKS, YEARS, 1, 53), MONTH_OF_YEAR("MonthOfYear", MONTHS, YEARS, 1, 12),
    PROLEPTIC_MONTH("ProlepticMonth", MONTHS, FOREVER, -999999999L * 12, 999999999L * 12 + 11),
    YEAR_OF_ERA("YearOfEra", YEARS, FOREVER, ValueRange.of(1, 999999999, 1000000000)), YEAR("Year", YEARS, FOREVER, -999999999, 999999999),
    ERA("Era", ERAS, FOREVER, 0, 1), INSTANT_SECONDS("InstantSeconds", SECONDS, FOREVER, Long.MIN_VALUE, Long.MAX_VALUE),
    OFFSET_SECONDS("OffsetSeconds", SECONDS, FOREVER, -18 * 3600, 18 * 3600);

    private final String name;
    private final TemporalUnit base, whole;
    private final ValueRange range;

    ChronoField(String name, TemporalUnit base, TemporalUnit whole, long min, long max) { this(name, base, whole, ValueRange.of(min, max)); }

    ChronoField(String name, TemporalUnit base, TemporalUnit whole, ValueRange range) {
        this.name = name;
        this.base = base;
        this.whole = whole;
        this.range = range;
    }

    public String getDisplayName(Locale locale) {
        switch (this) {
            case YEAR: return "year";
            case MONTH_OF_YEAR: return "month";
            case ALIGNED_WEEK_OF_YEAR: return "week";
            case DAY_OF_WEEK: return "day of the week";
            case DAY_OF_MONTH: return "day";
            case AMPM_OF_DAY: return "AM/PM";
            case HOUR_OF_DAY: return "hour";
            case MINUTE_OF_HOUR: return "minute";
            case SECOND_OF_MINUTE: return "second";
            case OFFSET_SECONDS: return "time zone";
            case ERA: return "era";
            default: return name;
        }
    }

    public TemporalUnit getBaseUnit() { return base; }
    public TemporalUnit getRangeUnit() { return whole; }
    public ValueRange range() { return range; }
    public boolean isDateBased() { return compareTo(DAY_OF_WEEK) >= 0 && compareTo(ERA) <= 0; }
    public boolean isTimeBased() { return compareTo(DAY_OF_WEEK) < 0; }
    public long checkValidValue(long value) { return range.checkValidValue(value, this); }
    public int checkValidIntValue(long value) { return range.checkValidIntValue(value, this); }
    public boolean isSupportedBy(TemporalAccessor temporal) { return temporal.isSupported(this); }
    public ValueRange rangeRefinedBy(TemporalAccessor temporal) { return temporal.range(this); }
    public long getFrom(TemporalAccessor temporal) { return temporal.getLong(this); }
    @SuppressWarnings("unchecked") public <R extends Temporal> R adjustInto(R temporal, long value) { return (R) temporal.with(this, value); }
    public String toString() { return name; }
}
