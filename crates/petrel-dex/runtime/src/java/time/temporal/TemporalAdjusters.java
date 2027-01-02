// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoField.*;
import static java.time.temporal.ChronoUnit.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.function.UnaryOperator;

public final class TemporalAdjusters {
    private TemporalAdjusters() {}

    public static TemporalAdjuster ofDateAdjuster(UnaryOperator<LocalDate> change) { return t -> t.with(change.apply(LocalDate.from(t))); }
    public static TemporalAdjuster firstDayOfMonth() { return t -> t.with(DAY_OF_MONTH, 1); }
    public static TemporalAdjuster lastDayOfMonth() { return t -> t.with(DAY_OF_MONTH, t.range(DAY_OF_MONTH).getMaximum()); }
    public static TemporalAdjuster firstDayOfNextMonth() { return t -> t.with(DAY_OF_MONTH, 1).plus(1, MONTHS); }
    public static TemporalAdjuster firstDayOfYear() { return t -> t.with(DAY_OF_YEAR, 1); }
    public static TemporalAdjuster lastDayOfYear() { return t -> t.with(DAY_OF_YEAR, t.range(DAY_OF_YEAR).getMaximum()); }
    public static TemporalAdjuster firstDayOfNextYear() { return t -> t.with(DAY_OF_YEAR, 1).plus(1, YEARS); }
    public static TemporalAdjuster firstInMonth(DayOfWeek day) { return dayOfWeekInMonth(1, day); }
    public static TemporalAdjuster lastInMonth(DayOfWeek day) { return dayOfWeekInMonth(-1, day); }

    public static TemporalAdjuster dayOfWeekInMonth(int count, DayOfWeek day) {
        int wanted = day.getValue();
        if (count >= 0) {
            return t -> {
                Temporal first = t.with(DAY_OF_MONTH, 1);
                return first.plus(Math.floorMod(wanted - first.get(DAY_OF_WEEK), 7) + (count - 1) * 7L, DAYS);
            };
        }
        return t -> {
            Temporal last = t.with(DAY_OF_MONTH, t.range(DAY_OF_MONTH).getMaximum());
            return last.minus(Math.floorMod(last.get(DAY_OF_WEEK) - wanted, 7) + (-count - 1) * 7L, DAYS);
        };
    }

    private static int ahead(Temporal from, DayOfWeek day) { return Math.floorMod(day.getValue() - from.get(DAY_OF_WEEK), 7); }

    public static TemporalAdjuster next(DayOfWeek day) { return t -> t.plus(ahead(t, day) == 0 ? 7 : ahead(t, day), DAYS); }
    public static TemporalAdjuster nextOrSame(DayOfWeek day) { return t -> ahead(t, day) == 0 ? t : t.plus(ahead(t, day), DAYS); }
    public static TemporalAdjuster previous(DayOfWeek day) { return t -> t.minus(7 - ahead(t, day), DAYS); }
    public static TemporalAdjuster previousOrSame(DayOfWeek day) { return t -> ahead(t, day) == 0 ? t : t.minus(7 - ahead(t, day), DAYS); }
}
