// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoUnit.*;

import java.time.chrono.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Period implements ChronoPeriod, java.io.Serializable {
    public static final Period ZERO = new Period(0, 0, 0);
    private static final Pattern TEXT = Pattern.compile("([-+]?)P(?:([-+]?[0-9]+)Y)?(?:([-+]?[0-9]+)M)?(?:([-+]?[0-9]+)W)?(?:([-+]?[0-9]+)D)?", Pattern.CASE_INSENSITIVE);

    private final int years, months, days;

    private Period(int years, int months, int days) {
        this.years = years;
        this.months = months;
        this.days = days;
    }

    public static Period ofYears(int years) { return of(years, 0, 0); }
    public static Period ofMonths(int months) { return of(0, months, 0); }
    public static Period ofWeeks(int weeks) { return of(0, 0, Math.multiplyExact(weeks, 7)); }
    public static Period ofDays(int days) { return of(0, 0, days); }
    public static Period of(int years, int months, int days) { return (years | months | days) == 0 ? ZERO : new Period(years, months, days); }

    public static Period from(TemporalAmount amount) {
        if (amount instanceof Period) return (Period) amount;
        if (amount instanceof ChronoPeriod && !IsoChronology.INSTANCE.equals(((ChronoPeriod) amount).getChronology())) throw new DateTimeException("Period requires ISO chronology: " + amount);
        int years = 0, months = 0, days = 0;
        for (TemporalUnit unit : amount.getUnits()) {
            int count = Math.toIntExact(amount.get(unit));
            if (unit == YEARS) years = count;
            else if (unit == MONTHS) months = count;
            else if (unit == DAYS) days = count;
            else throw new DateTimeException("Unit must be Years, Months or Days, but was " + unit);
        }
        return of(years, months, days);
    }

    public static Period parse(CharSequence text) {
        Matcher found = TEXT.matcher(text);
        if (found.matches() && (found.group(2) != null || found.group(3) != null || found.group(4) != null || found.group(5) != null)) {
            int way = "-".equals(found.group(1)) ? -1 : 1;
            try {
                int[] parts = new int[4];
                for (int i = 0; i < 4; i++) parts[i] = found.group(i + 2) == null ? 0 : Math.multiplyExact(Integer.parseInt(found.group(i + 2)), way);
                return of(parts[0], parts[1], Math.addExact(parts[3], Math.multiplyExact(parts[2], 7)));
            } catch (NumberFormatException | ArithmeticException e) {
                throw new DateTimeParseException("Text cannot be parsed to a Period", text, 0, e);
            }
        }
        throw new DateTimeParseException("Text cannot be parsed to a Period", text, 0);
    }

    public static Period between(LocalDate from, LocalDate to) { return from.until(to); }

    public long get(TemporalUnit unit) {
        if (unit == YEARS) return years;
        if (unit == MONTHS) return months;
        if (unit == DAYS) return days;
        throw new UnsupportedTemporalTypeException("Unsupported unit: " + unit);
    }

    public List<TemporalUnit> getUnits() { return Collections.unmodifiableList(Arrays.<TemporalUnit>asList(YEARS, MONTHS, DAYS)); }
    public IsoChronology getChronology() { return IsoChronology.INSTANCE; }
    public boolean isZero() { return (years | months | days) == 0; }
    public boolean isNegative() { return years < 0 || months < 0 || days < 0; }
    public int getYears() { return years; }
    public int getMonths() { return months; }
    public int getDays() { return days; }
    public Period withYears(int years) { return of(years, months, days); }
    public Period withMonths(int months) { return of(years, months, days); }
    public Period withDays(int days) { return of(years, months, days); }

    public Period plus(TemporalAmount amount) {
        Period other = from(amount);
        return of(Math.addExact(years, other.years), Math.addExact(months, other.months), Math.addExact(days, other.days));
    }

    public Period minus(TemporalAmount amount) {
        Period other = from(amount);
        return of(Math.subtractExact(years, other.years), Math.subtractExact(months, other.months), Math.subtractExact(days, other.days));
    }

    public Period plusYears(long count) { return of(Math.toIntExact(Math.addExact((long) years, count)), months, days); }
    public Period plusMonths(long count) { return of(years, Math.toIntExact(Math.addExact((long) months, count)), days); }
    public Period plusDays(long count) { return of(years, months, Math.toIntExact(Math.addExact((long) days, count))); }
    public Period minusYears(long count) { return of(Math.toIntExact(Math.subtractExact((long) years, count)), months, days); }
    public Period minusMonths(long count) { return of(years, Math.toIntExact(Math.subtractExact((long) months, count)), days); }
    public Period minusDays(long count) { return of(years, months, Math.toIntExact(Math.subtractExact((long) days, count))); }
    public Period multipliedBy(int by) { return of(Math.multiplyExact(years, by), Math.multiplyExact(months, by), Math.multiplyExact(days, by)); }
    public Period negated() { return multipliedBy(-1); }

    public Period normalized() {
        long all = toTotalMonths();
        return of(Math.toIntExact(all / 12), (int) (all % 12), days);
    }

    public long toTotalMonths() { return years * 12L + months; }
    public Temporal addTo(Temporal temporal) { return change(temporal, 1); }
    public Temporal subtractFrom(Temporal temporal) { return change(temporal, -1); }

    private Temporal change(Temporal temporal, int way) {
        Chronology chrono = temporal.query(TemporalQueries.chronology());
        if (chrono != null && !IsoChronology.INSTANCE.equals(chrono)) throw new DateTimeException("Chronology mismatch, expected: ISO, actual: " + chrono.getId());
        if (months == 0) {
            if (years != 0) temporal = temporal.plus((long) years * way, YEARS);
        } else if (toTotalMonths() != 0) {
            temporal = temporal.plus(toTotalMonths() * way, MONTHS);
        }
        return days == 0 ? temporal : temporal.plus((long) days * way, DAYS);
    }

    public boolean equals(Object other) {
        return other instanceof Period && years == ((Period) other).years && months == ((Period) other).months && days == ((Period) other).days;
    }

    public int hashCode() { return years + Integer.rotateLeft(months, 8) + Integer.rotateLeft(days, 16); }
    public String toString() { return isZero() ? "P0D" : "P" + (years == 0 ? "" : years + "Y") + (months == 0 ? "" : months + "M") + (days == 0 ? "" : days + "D"); }
}
