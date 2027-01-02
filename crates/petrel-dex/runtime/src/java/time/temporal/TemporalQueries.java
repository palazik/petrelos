// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import static java.time.temporal.ChronoField.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.chrono.Chronology;

public final class TemporalQueries {
    /** Most kinds of times know the answers to the first three themselves. */
    private static final TemporalQuery<ZoneId> ZONE_ID = new TemporalQuery<ZoneId>() {
        public ZoneId queryFrom(TemporalAccessor from) { return from.query(this); }
        public String toString() { return "ZoneId"; }
    };
    private static final TemporalQuery<Chronology> CHRONOLOGY = new TemporalQuery<Chronology>() {
        public Chronology queryFrom(TemporalAccessor from) { return from.query(this); }
        public String toString() { return "Chronology"; }
    };
    private static final TemporalQuery<TemporalUnit> PRECISION = new TemporalQuery<TemporalUnit>() {
        public TemporalUnit queryFrom(TemporalAccessor from) { return from.query(this); }
        public String toString() { return "Precision"; }
    };
    private static final TemporalQuery<ZoneOffset> OFFSET = from -> from.isSupported(OFFSET_SECONDS) ? ZoneOffset.ofTotalSeconds(from.get(OFFSET_SECONDS)) : null;
    private static final TemporalQuery<ZoneId> ZONE = from -> {
        ZoneId zone = from.query(ZONE_ID);
        return zone != null ? zone : from.query(OFFSET);
    };
    private static final TemporalQuery<LocalDate> DATE = from -> from.isSupported(EPOCH_DAY) ? LocalDate.ofEpochDay(from.getLong(EPOCH_DAY)) : null;
    private static final TemporalQuery<LocalTime> TIME = from -> from.isSupported(NANO_OF_DAY) ? LocalTime.ofNanoOfDay(from.getLong(NANO_OF_DAY)) : null;

    private TemporalQueries() {}

    public static TemporalQuery<ZoneId> zoneId() { return ZONE_ID; }
    public static TemporalQuery<Chronology> chronology() { return CHRONOLOGY; }
    public static TemporalQuery<TemporalUnit> precision() { return PRECISION; }
    public static TemporalQuery<ZoneId> zone() { return ZONE; }
    public static TemporalQuery<ZoneOffset> offset() { return OFFSET; }
    public static TemporalQuery<LocalDate> localDate() { return DATE; }
    public static TemporalQuery<LocalTime> localTime() { return TIME; }
}
