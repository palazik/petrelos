// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import java.time.Duration;

public interface TemporalUnit {
    Duration getDuration();
    boolean isDurationEstimated();
    boolean isDateBased();
    boolean isTimeBased();
    <R extends Temporal> R addTo(R temporal, long count);
    long between(Temporal from, Temporal to);
    String toString();

    default boolean isSupportedBy(Temporal temporal) {
        if (temporal instanceof java.time.LocalTime) return isTimeBased();
        if (temporal instanceof java.time.chrono.ChronoLocalDate) return isDateBased();
        if (temporal instanceof java.time.chrono.ChronoLocalDateTime || temporal instanceof java.time.chrono.ChronoZonedDateTime) return true;
        try {
            temporal.plus(1, this);
            return true;
        } catch (UnsupportedTemporalTypeException e) {
            return false;
        } catch (RuntimeException e) {
            try {
                temporal.plus(-1, this);
                return true;
            } catch (RuntimeException again) {
                return false;
            }
        }
    }
}
