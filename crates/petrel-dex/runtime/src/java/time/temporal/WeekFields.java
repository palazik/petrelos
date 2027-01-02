// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoField.*;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Map;

/** Weeks that begin on some day, and the first of which has at least so many days in its year or month. */
public final class WeekFields implements java.io.Serializable {
    public static final WeekFields ISO = new WeekFields(DayOfWeek.MONDAY, 4);
    public static final WeekFields SUNDAY_START = new WeekFields(DayOfWeek.SUNDAY, 1);
    public static final TemporalUnit WEEK_BASED_YEARS = IsoFields.WEEK_BASED_YEARS;
    private static final WeekFields[] KEPT = new WeekFields[50];
    private static final int DAY = 0, MONTH = 1, YEARLY = 2, BASED = 3, BASED_YEAR = 4;

    private final DayOfWeek first;
    private final int least;
    private final Field[] fields = new Field[5];

    private WeekFields(DayOfWeek first, int least) {
        if (least < 1 || least > 7) throw new IllegalArgumentException("Minimal number of days is invalid");
        this.first = first;
        this.least = least;
        for (int kind = 0; kind < 5; kind++) fields[kind] = new Field(this, kind);
    }

    public static WeekFields of(DayOfWeek first, int least) {
        if (first == DayOfWeek.MONDAY && least == 4) return ISO;
        if (first == DayOfWeek.SUNDAY && least == 1) return SUNDAY_START;
        // The same weeks have the same fields.
        int at = least < 1 || least > 7 ? 0 : first.ordinal() * 7 + least;
        if (KEPT[at] == null) KEPT[at] = new WeekFields(first, least);
        return KEPT[at];
    }

    public static WeekFields of(Locale locale) {
        java.util.Calendar calendar = java.util.Calendar.getInstance(locale);
        return of(DayOfWeek.SUNDAY.plus(calendar.getFirstDayOfWeek() - 1), calendar.getMinimalDaysInFirstWeek());
    }

    public DayOfWeek getFirstDayOfWeek() { return first; }
    public int getMinimalDaysInFirstWeek() { return least; }
    public TemporalField dayOfWeek() { return fields[DAY]; }
    public TemporalField weekOfMonth() { return fields[MONTH]; }
    public TemporalField weekOfYear() { return fields[YEARLY]; }
    public TemporalField weekOfWeekBasedYear() { return fields[BASED]; }
    public TemporalField weekBasedYear() { return fields[BASED_YEAR]; }
    public boolean equals(Object other) { return other instanceof WeekFields && hashCode() == other.hashCode(); }
    public int hashCode() { return first.ordinal() * 7 + least; }
    public String toString() { return "WeekFields[" + first + "," + least + "]"; }

    private int day(TemporalAccessor temporal) { return Math.floorMod(temporal.get(DAY_OF_WEEK) - first.getValue(), 7) + 1; }

    /** Which week a day is in, if `day` is its place in the month or the year, and `inWeek` that in its week. */
    private int week(int day, int inWeek) {
        // How far the first week begins after the first day, or before it.
        int start = Math.floorMod(day - inWeek, 7);
        return (7 + (start + 1 > least ? 7 - start : -start) + day - 1) / 7;
    }

    /** The first day of the first week of a year that consists of weeks. */
    private LocalDate start(int year) {
        LocalDate date = LocalDate.of(year, 1, 1);
        int day = day(date) - 1;
        return date.plusDays(7 - day >= least ? -day : 7 - day);
    }

    private int year(LocalDate date) {
        int year = date.getYear();
        if (date.isBefore(start(year))) return year - 1;
        return date.getDayOfYear() > 358 && !date.isBefore(start(year + 1)) ? year + 1 : year;
    }

    private static final class Field implements TemporalField {
        private static final String[] NAMES = {"DayOfWeek", "WeekOfMonth", "WeekOfYear", "WeekOfWeekBasedYear", "WeekBasedYear"};
        private final WeekFields own;
        private final int kind;

        Field(WeekFields own, int kind) {
            this.own = own;
            this.kind = kind;
        }

        public TemporalUnit getBaseUnit() { return kind == DAY ? ChronoUnit.DAYS : kind == BASED_YEAR ? IsoFields.WEEK_BASED_YEARS : ChronoUnit.WEEKS; }

        public TemporalUnit getRangeUnit() {
            switch (kind) {
                case DAY: return ChronoUnit.WEEKS;
                case MONTH: return ChronoUnit.MONTHS;
                case YEARLY: return ChronoUnit.YEARS;
                case BASED: return IsoFields.WEEK_BASED_YEARS;
                default: return ChronoUnit.FOREVER;
            }
        }

        public ValueRange range() {
            switch (kind) {
                case DAY: return ValueRange.of(1, 7);
                case MONTH: return ValueRange.of(0, 1, 4, 6);
                case YEARLY: return ValueRange.of(0, 1, 52, 54);
                case BASED: return ValueRange.of(1, 52, 53);
                default: return YEAR.range();
            }
        }

        public boolean isDateBased() { return true; }
        public boolean isTimeBased() { return false; }

        public boolean isSupportedBy(TemporalAccessor temporal) {
            if (!temporal.isSupported(DAY_OF_WEEK)) return false;
            return kind == DAY || temporal.isSupported(kind == MONTH ? DAY_OF_MONTH : kind == YEARLY ? DAY_OF_YEAR : EPOCH_DAY)
                    && (kind != BASED && kind != BASED_YEAR || temporal.isSupported(YEAR));
        }

        public long getFrom(TemporalAccessor temporal) {
            own.day(temporal);
            switch (kind) {
                case DAY: return own.day(temporal);
                case MONTH: return own.week(temporal.get(DAY_OF_MONTH), own.day(temporal));
                case YEARLY: return own.week(temporal.get(DAY_OF_YEAR), own.day(temporal));
            }
            LocalDate date = LocalDate.from(temporal);
            int year = own.year(date);
            return kind == BASED_YEAR ? year : (date.toEpochDay() - own.start(year).toEpochDay()) / 7 + 1;
        }

        public ValueRange rangeRefinedBy(TemporalAccessor temporal) {
            if (kind == DAY || kind == BASED_YEAR) return range();
            own.day(temporal);
            if (kind == BASED) {
                int year = own.year(LocalDate.from(temporal));
                return ValueRange.of(1, (own.start(year + 1).toEpochDay() - own.start(year).toEpochDay()) / 7);
            }
            TemporalField field = kind == MONTH ? DAY_OF_MONTH : DAY_OF_YEAR;
            int day = temporal.get(field), inWeek = own.day(temporal);
            ValueRange days = temporal.range(field);
            int from = (int) days.getMinimum(), to = (int) days.getMaximum();
            return ValueRange.of(own.week(from, Math.floorMod(inWeek - 1 + from - day, 7) + 1), own.week(to, Math.floorMod(inWeek - 1 + to - day, 7) + 1));
        }

        @SuppressWarnings("unchecked") public <R extends Temporal> R adjustInto(R temporal, long value) {
            int next = range().checkValidIntValue(value, this), now = temporal.get(this);
            if (now == next) return temporal;
            if (kind != BASED_YEAR) return (R) temporal.plus(next - now, kind == DAY ? ChronoUnit.DAYS : ChronoUnit.WEEKS);
            int week = temporal.get(own.fields[BASED]);
            LocalDate start = own.start(next);
            long weeks = (own.start(next + 1).toEpochDay() - start.toEpochDay()) / 7;
            return (R) temporal.with(start.plusDays((Math.min(week, weeks) - 1) * 7 + own.day(temporal) - 1));
        }

        /** The day of the week that is asked for, in our order. */
        private Integer wanted(Map<TemporalField, Long> all, ResolverStyle style) {
            Long day = all.get(DAY_OF_WEEK);
            return day == null ? null : (int) Math.floorMod(DAY_OF_WEEK.checkValidIntValue(day) - own.first.getValue(), 7) + 1;
        }

        public TemporalAccessor resolve(Map<TemporalField, Long> all, TemporalAccessor partial, ResolverStyle style) {
            long value = all.get(this);
            boolean lenient = style == ResolverStyle.LENIENT;
            if (kind == DAY) {
                int day = range().checkValidIntValue(value, this);
                all.remove(this);
                all.put(DAY_OF_WEEK, (long) Math.floorMod(own.first.getValue() - 1 + day - 1, 7) + 1);
                return null;
            }
            Integer day = wanted(all, style);
            if (day == null) return null;
            if (kind == MONTH || kind == YEARLY) {
                Long year = all.get(YEAR), month = all.get(MONTH_OF_YEAR);
                if (year == null || kind == MONTH && month == null) return null;
                LocalDate date = LocalDate.of(YEAR.checkValidIntValue(year), 1, 1);
                if (kind == MONTH) date = lenient ? date.plusMonths(Math.subtractExact(month, 1L)) : date.withMonth(MONTH_OF_YEAR.checkValidIntValue(month));
                if (!lenient) range().checkValidValue(value, this);
                LocalDate first = date;
                date = date.plusDays(Math.addExact(Math.multiplyExact(Math.subtractExact(value, getFrom(date)), 7L), (long) (day - own.day(date))));
                if (style == ResolverStyle.STRICT && (date.getYear() != first.getYear() || kind == MONTH && date.getMonth() != first.getMonth())) {
                    throw new DateTimeException("Strict mode rejected resolved date as it is in a different " + (kind == MONTH ? "month" : "year"));
                }
                all.remove(this);
                all.remove(YEAR);
                if (kind == MONTH) all.remove(MONTH_OF_YEAR);
                all.remove(DAY_OF_WEEK);
                return date;
            }
            Long year = all.get(own.fields[BASED_YEAR]), week = all.get(own.fields[BASED]);
            if (year == null || week == null) return null;
            int y = YEAR.range().checkValidIntValue(year, own.fields[BASED_YEAR]);
            if (!lenient) own.fields[BASED].range().checkValidValue(week, own.fields[BASED]);
            LocalDate date = own.start(y).plusDays(Math.addExact(Math.multiplyExact(Math.subtractExact(week, 1L), 7L), day - 1L));
            if (style == ResolverStyle.STRICT && own.year(date) != y) {
                throw new DateTimeException("Strict mode rejected resolved date as it is in a different week-based-year");
            }
            for (TemporalField used : new TemporalField[] {own.fields[BASED_YEAR], own.fields[BASED], DAY_OF_WEEK}) all.remove(used);
            return date;
        }

        public String getDisplayName(Locale locale) { return kind == YEARLY ? "week" : toString(); }
        public String toString() { return NAMES[kind] + "[" + own + "]"; }
    }
}
