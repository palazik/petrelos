// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.DAY_OF_WEEK;

import java.time.format.DateTimeFormatterBuilder;
import java.time.format.TextStyle;
import java.time.temporal.*;
import java.util.Locale;

public enum DayOfWeek implements TemporalAccessor, TemporalAdjuster {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;

    private static final DayOfWeek[] ALL = values();

    public static DayOfWeek of(int day) {
        if (day < 1 || day > 7) throw new DateTimeException("Invalid value for DayOfWeek: " + day);
        return ALL[day - 1];
    }

    public static DayOfWeek from(TemporalAccessor temporal) {
        if (temporal instanceof DayOfWeek) return (DayOfWeek) temporal;
        try {
            return of(temporal.get(DAY_OF_WEEK));
        } catch (DateTimeException e) {
            throw Month.cannot("DayOfWeek", temporal, e);
        }
    }

    public int getValue() { return ordinal() + 1; }

    public String getDisplayName(TextStyle style, Locale locale) {
        return new DateTimeFormatterBuilder().appendText(DAY_OF_WEEK, style).toFormatter(locale).format(this);
    }

    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field == DAY_OF_WEEK : field != null && field.isSupportedBy(this); }
    public ValueRange range(TemporalField field) { return field == DAY_OF_WEEK ? field.range() : TemporalAccessor.super.range(field); }
    public int get(TemporalField field) { return field == DAY_OF_WEEK ? getValue() : TemporalAccessor.super.get(field); }

    public long getLong(TemporalField field) {
        if (field == DAY_OF_WEEK) return getValue();
        if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        return field.getFrom(this);
    }

    public DayOfWeek plus(long days) { return ALL[(int) Math.floorMod(ordinal() + days % 7, 7L)]; }
    public DayOfWeek minus(long days) { return plus(-(days % 7)); }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.precision() ? (R) ChronoUnit.DAYS : TemporalAccessor.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(DAY_OF_WEEK, getValue()); }
}
