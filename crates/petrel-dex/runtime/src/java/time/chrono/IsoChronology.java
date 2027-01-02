// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import static java.time.temporal.ChronoField.*;

import java.time.*;
import java.time.format.ResolverStyle;
import java.time.temporal.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class IsoChronology extends AbstractChronology implements java.io.Serializable {
    public static final IsoChronology INSTANCE = new IsoChronology();

    private IsoChronology() {}

    public String getId() { return "ISO"; }
    public String getCalendarType() { return "iso8601"; }
    public LocalDate date(Era era, int year, int month, int day) { return date(prolepticYear(era, year), month, day); }
    public LocalDate date(int year, int month, int day) { return LocalDate.of(year, month, day); }
    public LocalDate dateYearDay(Era era, int year, int day) { return dateYearDay(prolepticYear(era, year), day); }
    public LocalDate dateYearDay(int year, int day) { return LocalDate.ofYearDay(year, day); }
    public LocalDate dateEpochDay(long day) { return LocalDate.ofEpochDay(day); }
    public LocalDate date(TemporalAccessor temporal) { return LocalDate.from(temporal); }
    public LocalDateTime localDateTime(TemporalAccessor temporal) { return LocalDateTime.from(temporal); }
    public ZonedDateTime zonedDateTime(TemporalAccessor temporal) { return ZonedDateTime.from(temporal); }
    public ZonedDateTime zonedDateTime(Instant instant, ZoneId zone) { return ZonedDateTime.ofInstant(instant, zone); }
    public LocalDate dateNow() { return LocalDate.now(); }
    public LocalDate dateNow(ZoneId zone) { return LocalDate.now(zone); }
    public LocalDate dateNow(Clock clock) { return LocalDate.now(clock); }
    public boolean isLeapYear(long year) { return Year.isLeap(year); }

    public int prolepticYear(Era era, int year) {
        if (!(era instanceof IsoEra)) throw new ClassCastException("Era must be IsoEra");
        return era == IsoEra.CE ? year : 1 - year;
    }

    public IsoEra eraOf(int era) { return IsoEra.of(era); }
    public List<Era> eras() { return Arrays.<Era>asList(IsoEra.values()); }
    public Period period(int years, int months, int days) { return Period.of(years, months, days); }
    public ValueRange range(ChronoField field) { return field.range(); }

    private static void put(Map<TemporalField, Long> fields, ChronoField field, long value) {
        Long old = fields.put(field, value);
        if (old != null && old != value) throw new DateTimeException("Conflict found: " + field + " " + old + " differs from " + field + " " + value);
    }

    public LocalDate resolveDate(Map<TemporalField, Long> fields, ResolverStyle style) {
        boolean lenient = style == ResolverStyle.LENIENT;
        if (fields.containsKey(EPOCH_DAY)) return LocalDate.ofEpochDay(fields.remove(EPOCH_DAY));
        Long all = fields.remove(PROLEPTIC_MONTH);
        if (all != null) {
            if (!lenient) PROLEPTIC_MONTH.checkValidValue(all);
            put(fields, MONTH_OF_YEAR, Math.floorMod(all, 12L) + 1);
            put(fields, YEAR, Math.floorDiv(all, 12L));
        }
        Long ofEra = fields.remove(YEAR_OF_ERA);
        if (ofEra != null) {
            if (!lenient) YEAR_OF_ERA.checkValidValue(ofEra);
            Long era = fields.remove(ERA), year = fields.get(YEAR);
            if (era == null) {
                // Only strict answers ask for the era.
                if (style == ResolverStyle.STRICT && year == null) fields.put(YEAR_OF_ERA, ofEra);
                else put(fields, YEAR, year == null || year > 0 ? ofEra : Math.subtractExact(1L, ofEra));
            } else if (era == 1 || era == 0) {
                put(fields, YEAR, era == 1 ? ofEra : Math.subtractExact(1L, ofEra));
            } else {
                throw new DateTimeException("Invalid value for era: " + era);
            }
        } else if (fields.containsKey(ERA)) {
            ERA.checkValidValue(fields.get(ERA));
        }
        if (!fields.containsKey(YEAR)) return null;
        if (fields.containsKey(MONTH_OF_YEAR)) {
            if (fields.containsKey(DAY_OF_MONTH)) {
                int year = YEAR.checkValidIntValue(fields.remove(YEAR));
                long month = fields.remove(MONTH_OF_YEAR), day = fields.remove(DAY_OF_MONTH);
                if (lenient) return LocalDate.of(year, 1, 1).plusMonths(Math.subtractExact(month, 1L)).plusDays(Math.subtractExact(day, 1L));
                MONTH_OF_YEAR.checkValidValue(month);
                DAY_OF_MONTH.checkValidValue(day);
                if (style == ResolverStyle.SMART) day = Math.min(day, Month.of((int) month).length(month == 2 ? Year.isLeap(year) : true));
                return LocalDate.of(year, (int) month, (int) day);
            }
            return aligned(fields, style, MONTH_OF_YEAR, ALIGNED_WEEK_OF_MONTH, ALIGNED_DAY_OF_WEEK_IN_MONTH);
        }
        if (fields.containsKey(DAY_OF_YEAR)) {
            int year = YEAR.checkValidIntValue(fields.remove(YEAR));
            long day = fields.remove(DAY_OF_YEAR);
            return lenient ? LocalDate.ofYearDay(year, 1).plusDays(Math.subtractExact(day, 1L)) : LocalDate.ofYearDay(year, DAY_OF_YEAR.checkValidIntValue(day));
        }
        return aligned(fields, style, null, ALIGNED_WEEK_OF_YEAR, ALIGNED_DAY_OF_WEEK_IN_YEAR);
    }

    /** A date from a week that is counted from the first day of a month or a year. */
    private static LocalDate aligned(Map<TemporalField, Long> fields, ResolverStyle style, ChronoField in, ChronoField week, ChronoField day) {
        boolean lenient = style == ResolverStyle.LENIENT, named = !fields.containsKey(day);
        if (!fields.containsKey(week) || named && !fields.containsKey(DAY_OF_WEEK)) return null;
        int year = YEAR.checkValidIntValue(fields.remove(YEAR));
        long month = in == null ? 1 : fields.remove(in), weeks = fields.remove(week), days = fields.remove(named ? DAY_OF_WEEK : day);
        if (!lenient) {
            MONTH_OF_YEAR.checkValidValue(month);
            week.checkValidValue(weeks);
            (named ? DAY_OF_WEEK : day).checkValidValue(days);
        }
        LocalDate first = LocalDate.of(year, 1, 1).plusMonths(Math.subtractExact(month, 1L));
        LocalDate date = first.plusWeeks(Math.subtractExact(weeks, 1L));
        if (!named) date = date.plusDays(Math.subtractExact(days, 1L));
        else if (lenient) date = date.plusWeeks(Math.floorDiv(days - 1, 7L)).with(TemporalAdjusters.nextOrSame(DayOfWeek.of((int) Math.floorMod(days - 1, 7L) + 1)));
        else date = date.with(TemporalAdjusters.nextOrSame(DayOfWeek.of((int) days)));
        if (style == ResolverStyle.STRICT && (date.getYear() != first.getYear() || in != null && date.getMonth() != first.getMonth())) {
            throw new DateTimeException("Strict mode rejected resolved date as it is in a different " + (in == null ? "year" : "month"));
        }
        return date;
    }
}
