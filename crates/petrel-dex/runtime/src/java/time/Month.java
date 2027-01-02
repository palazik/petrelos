// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.MONTH_OF_YEAR;

import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.TextStyle;
import java.time.temporal.*;
import java.util.Locale;

public enum Month implements TemporalAccessor, TemporalAdjuster {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;

    private static final Month[] ALL = values();

    static DateTimeException cannot(String wanted, TemporalAccessor from, DateTimeException why) {
        return new DateTimeException("Unable to obtain " + wanted + " from TemporalAccessor: " + from + " of type " + from.getClass().getName(), why);
    }

    public static Month of(int month) {
        if (month < 1 || month > 12) throw new DateTimeException("Invalid value for MonthOfYear: " + month);
        return ALL[month - 1];
    }

    public static Month from(TemporalAccessor temporal) {
        if (temporal instanceof Month) return (Month) temporal;
        try {
            return of(temporal.get(MONTH_OF_YEAR));
        } catch (DateTimeException e) {
            throw cannot("Month", temporal, e);
        }
    }

    public int getValue() { return ordinal() + 1; }

    public String getDisplayName(TextStyle style, Locale locale) {
        return new DateTimeFormatterBuilder().appendText(MONTH_OF_YEAR, style).toFormatter(locale).format(this);
    }

    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field == MONTH_OF_YEAR : field != null && field.isSupportedBy(this); }
    public ValueRange range(TemporalField field) { return field == MONTH_OF_YEAR ? field.range() : TemporalAccessor.super.range(field); }
    public int get(TemporalField field) { return field == MONTH_OF_YEAR ? getValue() : TemporalAccessor.super.get(field); }

    public long getLong(TemporalField field) {
        if (field == MONTH_OF_YEAR) return getValue();
        if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        return field.getFrom(this);
    }

    public Month plus(long months) { return ALL[(int) Math.floorMod(ordinal() + months % 12, 12L)]; }
    public Month minus(long months) { return plus(-(months % 12)); }
    public int length(boolean leap) { return this == FEBRUARY ? leap ? 29 : 28 : maxLength(); }
    public int minLength() { return length(false); }

    public int maxLength() {
        if (this == FEBRUARY) return 29;
        return this == APRIL || this == JUNE || this == SEPTEMBER || this == NOVEMBER ? 30 : 31;
    }

    public int firstDayOfYear(boolean leap) {
        int day = 1;
        for (int i = 0; i < ordinal(); i++) day += ALL[i].length(leap);
        return day;
    }

    public Month firstMonthOfQuarter() { return ALL[ordinal() / 3 * 3]; }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        if (query == TemporalQueries.chronology()) return (R) IsoChronology.INSTANCE;
        return query == TemporalQueries.precision() ? (R) ChronoUnit.MONTHS : TemporalAccessor.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(MONTH_OF_YEAR, getValue()); }
}
