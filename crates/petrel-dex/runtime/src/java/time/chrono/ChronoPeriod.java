// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import java.time.temporal.*;

public interface ChronoPeriod extends TemporalAmount {
    static ChronoPeriod between(ChronoLocalDate from, ChronoLocalDate to) { return from.until(to); }
    Chronology getChronology();
    ChronoPeriod plus(TemporalAmount amount);
    ChronoPeriod minus(TemporalAmount amount);
    ChronoPeriod multipliedBy(int by);
    ChronoPeriod normalized();
    default ChronoPeriod negated() { return multipliedBy(-1); }

    default boolean isZero() {
        for (TemporalUnit unit : getUnits()) {
            if (get(unit) != 0) return false;
        }
        return true;
    }

    default boolean isNegative() {
        for (TemporalUnit unit : getUnits()) {
            if (get(unit) < 0) return true;
        }
        return false;
    }
}
