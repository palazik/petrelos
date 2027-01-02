// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.*;

import java.time.chrono.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.stream.LongStream;
import java.util.stream.Stream;

public final class LocalDate implements Temporal, TemporalAdjuster, ChronoLocalDate, java.io.Serializable {
    public static final LocalDate MIN = new LocalDate(-999999999, 1, 1), MAX = new LocalDate(999999999, 12, 31), EPOCH = new LocalDate(1970, 1, 1);
    /** Days in 400 years, after which everything comes again, and those from 1 March of the year 0 to 1970. */
    private static final int AGAIN = 146097, TO_1970 = 719468;

    private final int year;
    private final byte month, day;

    private LocalDate(int year, int month, int day) {
        this.year = year;
        this.month = (byte) month;
        this.day = (byte) day;
    }

    public static LocalDate now() { return now(Clock.systemDefaultZone()); }
    public static LocalDate now(ZoneId zone) { return now(Clock.system(zone)); }
    public static LocalDate now(Clock clock) { return ofInstant(clock.instant(), clock.getZone()); }
    public static LocalDate of(int year, Month month, int day) { return of(year, month.getValue(), day); }

    public static LocalDate of(int year, int month, int day) {
        YEAR.checkValidValue(year);
        MONTH_OF_YEAR.checkValidValue(month);
        DAY_OF_MONTH.checkValidValue(day);
        if (day > 28 && day > Month.of(month).length(Year.isLeap(year))) {
            if (day == 29) throw new DateTimeException("Invalid date 'February 29' as '" + year + "' is not a leap year");
            throw new DateTimeException("Invalid date '" + Month.of(month) + " " + day + "'");
        }
        return new LocalDate(year, month, day);
    }

    public static LocalDate ofYearDay(int year, int day) {
        YEAR.checkValidValue(year);
        DAY_OF_YEAR.checkValidValue(day);
        boolean leap = Year.isLeap(year);
        if (day == 366 && !leap) throw new DateTimeException("Invalid date 'DayOfYear 366' as '" + year + "' is not a leap year");
        int month = Math.min((day - 1) / 31 + 2, 12);
        while (Month.of(month).firstDayOfYear(leap) > day) month--;
        return new LocalDate(year, month, day - Month.of(month).firstDayOfYear(leap) + 1);
    }

    public static LocalDate ofInstant(Instant instant, ZoneId zone) {
        return ofEpochDay(Math.floorDiv(instant.getEpochSecond() + zone.getRules().getOffset(instant).getTotalSeconds(), 86400L));
    }

    public static LocalDate ofEpochDay(long epochDay) {
        EPOCH_DAY.checkValidValue(epochDay);
        // Years that begin in March have the leap day at their end.
        long days = epochDay + TO_1970, round = Math.floorDiv(days, (long) AGAIN);
        int in = (int) (days - round * AGAIN);
        int year = (in - in / 1460 + in / 36524 - in / 146096) / 365;
        int rest = in - (365 * year + year / 4 - year / 100), month = (5 * rest + 2) / 153;
        int day = rest - (153 * month + 2) / 5 + 1;
        long all = round * 400 + year + (month > 9 ? 1 : 0);
        return new LocalDate(YEAR.checkValidIntValue(all), month > 9 ? month - 9 : month + 3, day);
    }

    public static LocalDate from(TemporalAccessor temporal) {
        LocalDate date = temporal.query(TemporalQueries.localDate());
        if (date == null) throw Month.cannot("LocalDate", temporal, null);
        return date;
    }

    public static LocalDate parse(CharSequence text) { return parse(text, DateTimeFormatter.ISO_LOCAL_DATE); }
    public static LocalDate parse(CharSequence text, DateTimeFormatter formatter) { return formatter.parse(text, LocalDate::from); }

    /** The day, or the last one of the month if there are fewer. */
    private static LocalDate near(int year, int month, int day) { return new LocalDate(year, month, day < 29 ? day : Math.min(day, Month.of(month).length(Year.isLeap(year)))); }

    public boolean isSupported(TemporalField field) { return ChronoLocalDate.super.isSupported(field); }
    public boolean isSupported(TemporalUnit unit) { return ChronoLocalDate.super.isSupported(unit); }

    public ValueRange range(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.rangeRefinedBy(this);
        if (!field.isDateBased()) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        switch ((ChronoField) field) {
            case DAY_OF_MONTH: return ValueRange.of(1, lengthOfMonth());
            case DAY_OF_YEAR: return ValueRange.of(1, lengthOfYear());
            case ALIGNED_WEEK_OF_MONTH: return ValueRange.of(1, lengthOfMonth() == 28 ? 4 : 5);
            case YEAR_OF_ERA: return year <= 0 ? ValueRange.of(1, 1000000000) : ValueRange.of(1, 999999999);
            default: return field.range();
        }
    }

    public int get(TemporalField field) { return ChronoLocalDate.super.get(field); }

    public long getLong(TemporalField field) {
        if (!(field instanceof ChronoField)) return field.getFrom(this);
        switch ((ChronoField) field) {
            case DAY_OF_WEEK: return Math.floorMod(toEpochDay() + 3, 7L) + 1;
            case ALIGNED_DAY_OF_WEEK_IN_MONTH: return (day - 1) % 7 + 1;
            case ALIGNED_DAY_OF_WEEK_IN_YEAR: return (getDayOfYear() - 1) % 7 + 1;
            case DAY_OF_MONTH: return day;
            case DAY_OF_YEAR: return getDayOfYear();
            case EPOCH_DAY: return toEpochDay();
            case ALIGNED_WEEK_OF_MONTH: return (day - 1) / 7 + 1;
            case ALIGNED_WEEK_OF_YEAR: return (getDayOfYear() - 1) / 7 + 1;
            case MONTH_OF_YEAR: return month;
            case PROLEPTIC_MONTH: return year * 12L + month - 1;
            case YEAR_OF_ERA: return year >= 1 ? year : 1 - year;
            case YEAR: return year;
            case ERA: return year >= 1 ? 1 : 0;
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public IsoChronology getChronology() { return IsoChronology.INSTANCE; }
    public IsoEra getEra() { return year >= 1 ? IsoEra.CE : IsoEra.BCE; }
    public int getYear() { return year; }
    public int getMonthValue() { return month; }
    public Month getMonth() { return Month.of(month); }
    public int getDayOfMonth() { return day; }
    public int getDayOfYear() { return getMonth().firstDayOfYear(isLeapYear()) + day - 1; }
    public DayOfWeek getDayOfWeek() { return DayOfWeek.of((int) Math.floorMod(toEpochDay() + 3, 7L) + 1); }
    public boolean isLeapYear() { return Year.isLeap(year); }
    public int lengthOfMonth() { return getMonth().length(isLeapYear()); }
    public int lengthOfYear() { return isLeapYear() ? 366 : 365; }
    public LocalDate with(TemporalAdjuster adjuster) { return adjuster instanceof LocalDate ? (LocalDate) adjuster : (LocalDate) adjuster.adjustInto(this); }

    public LocalDate with(TemporalField field, long value) {
        if (!(field instanceof ChronoField)) return field.adjustInto(this, value);
        ((ChronoField) field).checkValidValue(value);
        switch ((ChronoField) field) {
            case DAY_OF_WEEK: case ALIGNED_DAY_OF_WEEK_IN_MONTH: case ALIGNED_DAY_OF_WEEK_IN_YEAR: return plusDays(value - getLong(field));
            case DAY_OF_MONTH: return withDayOfMonth((int) value);
            case DAY_OF_YEAR: return withDayOfYear((int) value);
            case EPOCH_DAY: return ofEpochDay(value);
            case ALIGNED_WEEK_OF_MONTH: case ALIGNED_WEEK_OF_YEAR: return plusWeeks(value - getLong(field));
            case MONTH_OF_YEAR: return withMonth((int) value);
            case PROLEPTIC_MONTH: return plusMonths(value - getLong(field));
            case YEAR_OF_ERA: return withYear((int) (year >= 1 ? value : 1 - value));
            case YEAR: return withYear((int) value);
            case ERA: return getLong(ERA) == value ? this : withYear(1 - year);
            default: throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        }
    }

    public LocalDate withYear(int year) { return near(YEAR.checkValidIntValue(year), month, day); }
    public LocalDate withMonth(int month) { return near(year, MONTH_OF_YEAR.checkValidIntValue(month), day); }
    public LocalDate withDayOfMonth(int day) { return of(year, month, day); }
    public LocalDate withDayOfYear(int day) { return ofYearDay(year, day); }

    public LocalDate plus(TemporalAmount amount) {
        if (!(amount instanceof Period)) return (LocalDate) amount.addTo(this);
        return plusMonths(((Period) amount).toTotalMonths()).plusDays(((Period) amount).getDays());
    }

    public LocalDate minus(TemporalAmount amount) {
        if (!(amount instanceof Period)) return (LocalDate) amount.subtractFrom(this);
        return minusMonths(((Period) amount).toTotalMonths()).minusDays(((Period) amount).getDays());
    }

    public LocalDate plus(long count, TemporalUnit unit) {
        if (!(unit instanceof ChronoUnit)) return unit.addTo(this, count);
        switch ((ChronoUnit) unit) {
            case DAYS: return plusDays(count);
            case WEEKS: return plusWeeks(count);
            case MONTHS: return plusMonths(count);
            case YEARS: return plusYears(count);
            case DECADES: return plusYears(Math.multiplyExact(count, 10L));
            case CENTURIES: return plusYears(Math.multiplyExact(count, 100L));
            case MILLENNIA: return plusYears(Math.multiplyExact(count, 1000L));
            case ERAS: return with(ERA, Math.addExact(getLong(ERA), count));
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    public LocalDate minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
    public LocalDate plusYears(long count) { return count == 0 ? this : near(YEAR.checkValidIntValue(year + count), month, day); }

    public LocalDate plusMonths(long count) {
        if (count == 0) return this;
        long all = year * 12L + month - 1 + count;
        return near(YEAR.checkValidIntValue(Math.floorDiv(all, 12L)), (int) Math.floorMod(all, 12L) + 1, day);
    }

    public LocalDate plusWeeks(long count) { return plusDays(Math.multiplyExact(count, 7L)); }

    public LocalDate plusDays(long count) {
        if (count == 0) return this;
        long next = day + count;
        if (next > 0 && next <= 28) return new LocalDate(year, month, (int) next);
        return ofEpochDay(Math.addExact(toEpochDay(), count));
    }

    public LocalDate minusYears(long count) { return count == Long.MIN_VALUE ? plusYears(Long.MAX_VALUE).plusYears(1) : plusYears(-count); }
    public LocalDate minusMonths(long count) { return count == Long.MIN_VALUE ? plusMonths(Long.MAX_VALUE).plusMonths(1) : plusMonths(-count); }
    public LocalDate minusWeeks(long count) { return count == Long.MIN_VALUE ? plusWeeks(Long.MAX_VALUE).plusWeeks(1) : plusWeeks(-count); }
    public LocalDate minusDays(long count) { return count == Long.MIN_VALUE ? plusDays(Long.MAX_VALUE).plusDays(1) : plusDays(-count); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.localDate() ? (R) this : ChronoLocalDate.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return ChronoLocalDate.super.adjustInto(temporal); }

    /** Whole months to another day. */
    private long months(LocalDate end) { return ((end.year * 12L + end.month) * 32 + end.day - ((year * 12L + month) * 32 + day)) / 32; }

    public long until(Temporal other, TemporalUnit unit) {
        LocalDate end = from(other);
        if (!(unit instanceof ChronoUnit)) return unit.between(this, end);
        switch ((ChronoUnit) unit) {
            case DAYS: return end.toEpochDay() - toEpochDay();
            case WEEKS: return (end.toEpochDay() - toEpochDay()) / 7;
            case MONTHS: return months(end);
            case YEARS: return months(end) / 12;
            case DECADES: return months(end) / 120;
            case CENTURIES: return months(end) / 1200;
            case MILLENNIA: return months(end) / 12000;
            case ERAS: return end.getLong(ERA) - getLong(ERA);
            default: throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
        }
    }

    public Period until(ChronoLocalDate other) {
        LocalDate end = from(other);
        long months = end.year * 12L + end.month - (year * 12L + month);
        int days = end.day - day;
        if (months > 0 && days < 0) {
            months--;
            days = (int) (end.toEpochDay() - plusMonths(months).toEpochDay());
        } else if (months < 0 && days > 0) {
            months++;
            days -= end.lengthOfMonth();
        }
        return Period.of(Math.toIntExact(months / 12), (int) (months % 12), days);
    }

    public Stream<LocalDate> datesUntil(LocalDate end) {
        if (end.isBefore(this)) throw new IllegalArgumentException(end + " < " + this);
        return LongStream.range(toEpochDay(), end.toEpochDay()).mapToObj(LocalDate::ofEpochDay);
    }

    public Stream<LocalDate> datesUntil(LocalDate end, Period step) {
        if (step.isZero()) throw new IllegalArgumentException("step is zero");
        long months = step.toTotalMonths(), days = step.getDays();
        if (months < 0 && days > 0 || months > 0 && days < 0) throw new IllegalArgumentException("period months and days are of opposite sign");
        boolean back = months < 0 || days < 0;
        if (back ? end.isAfter(this) : end.isBefore(this)) throw new IllegalArgumentException(end + (back ? " > " : " < ") + this);
        java.util.ArrayList<LocalDate> all = new java.util.ArrayList<>();
        for (long n = 0;; n++) {
            LocalDate next = plusMonths(months * n).plusDays(days * n);
            if (back ? !next.isAfter(end) : !next.isBefore(end)) return all.stream();
            all.add(next);
        }
    }

    public String format(DateTimeFormatter formatter) { return formatter.format(this); }
    public LocalDateTime atTime(LocalTime time) { return LocalDateTime.of(this, time); }
    public LocalDateTime atTime(int hour, int minute) { return atTime(LocalTime.of(hour, minute)); }
    public LocalDateTime atTime(int hour, int minute, int second) { return atTime(LocalTime.of(hour, minute, second)); }
    public LocalDateTime atTime(int hour, int minute, int second, int nano) { return atTime(LocalTime.of(hour, minute, second, nano)); }
    public OffsetDateTime atTime(OffsetTime time) { return OffsetDateTime.of(LocalDateTime.of(this, time.toLocalTime()), time.getOffset()); }
    public LocalDateTime atStartOfDay() { return LocalDateTime.of(this, LocalTime.MIDNIGHT); }

    public ZonedDateTime atStartOfDay(ZoneId zone) {
        LocalDateTime start = atStartOfDay();
        if (!(zone instanceof ZoneOffset)) {
            java.time.zone.ZoneOffsetTransition change = zone.getRules().getTransition(start);
            if (change != null && change.isGap()) start = change.getDateTimeAfter();
        }
        return ZonedDateTime.of(start, zone);
    }

    public long toEpochDay() {
        int shifted = month > 2 ? month - 3 : month + 9;
        long from = month > 2 ? year : year - 1L, round = Math.floorDiv(from, 400L), in = from - round * 400;
        return round * AGAIN + in * 365 + in / 4 - in / 100 + (153 * shifted + 2) / 5 + day - 1 - TO_1970;
    }

    public long toEpochSecond(LocalTime time, ZoneOffset offset) { return time.toEpochSecond(this, offset); }

    private int compare(LocalDate other) {
        int by = year - other.year;
        if (by == 0) by = month - other.month;
        return by == 0 ? day - other.day : by;
    }

    public int compareTo(ChronoLocalDate other) { return other instanceof LocalDate ? compare((LocalDate) other) : ChronoLocalDate.super.compareTo(other); }
    public boolean isAfter(ChronoLocalDate other) { return other instanceof LocalDate ? compare((LocalDate) other) > 0 : ChronoLocalDate.super.isAfter(other); }
    public boolean isBefore(ChronoLocalDate other) { return other instanceof LocalDate ? compare((LocalDate) other) < 0 : ChronoLocalDate.super.isBefore(other); }
    public boolean isEqual(ChronoLocalDate other) { return other instanceof LocalDate ? compare((LocalDate) other) == 0 : ChronoLocalDate.super.isEqual(other); }
    public boolean equals(Object other) { return other instanceof LocalDate && compare((LocalDate) other) == 0; }
    public int hashCode() { return year & 0xfffff800 ^ (year << 11) + (month << 6) + day; }

    static StringBuilder year(StringBuilder out, int year, boolean plus) {
        int size = Math.abs(year);
        if (size >= 1000) return out.append(plus && year > 9999 ? "+" : "").append(year);
        return out.append(year < 0 ? "-" : "").append(Integer.toString(size + 10000), 1, 5);
    }

    public String toString() {
        StringBuilder out = year(new StringBuilder(10), year, true);
        return LocalTime.two(LocalTime.two(out.append('-'), month).append('-'), day).toString();
    }
}
