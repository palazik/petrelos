// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

import static java.time.temporal.ChronoField.*;

import java.time.*;
import java.time.format.ResolverStyle;
import java.time.format.TextStyle;
import java.time.temporal.*;
import java.util.*;

/** Ways to count days. There is only the one of ISO 8601 here. */
public interface Chronology extends Comparable<Chronology> {
    static Chronology from(TemporalAccessor temporal) {
        Chronology own = temporal.query(TemporalQueries.chronology());
        return own == null ? IsoChronology.INSTANCE : own;
    }

    static Chronology ofLocale(Locale locale) { return IsoChronology.INSTANCE; }

    static Chronology of(String id) {
        if (id.equals("ISO") || id.equals("iso8601")) return IsoChronology.INSTANCE;
        throw new DateTimeException("Unknown chronology: " + id);
    }

    static Set<Chronology> getAvailableChronologies() { return new HashSet<>(Collections.singleton(IsoChronology.INSTANCE)); }

    String getId();
    String getCalendarType();
    ChronoLocalDate date(int year, int month, int day);
    ChronoLocalDate dateYearDay(int year, int day);
    ChronoLocalDate dateEpochDay(long day);
    ChronoLocalDate date(TemporalAccessor temporal);
    boolean isLeapYear(long year);
    int prolepticYear(Era era, int year);
    Era eraOf(int era);
    List<Era> eras();
    ValueRange range(ChronoField field);
    ChronoLocalDate resolveDate(Map<TemporalField, Long> fields, ResolverStyle style);
    default ChronoLocalDate date(Era era, int year, int month, int day) { return date(prolepticYear(era, year), month, day); }
    default ChronoLocalDate dateYearDay(Era era, int year, int day) { return dateYearDay(prolepticYear(era, year), day); }
    default ChronoLocalDate dateNow() { return dateNow(Clock.systemDefaultZone()); }
    default ChronoLocalDate dateNow(ZoneId zone) { return dateNow(Clock.system(zone)); }
    default ChronoLocalDate dateNow(Clock clock) { return date(LocalDate.now(clock)); }
    default ChronoLocalDateTime<? extends ChronoLocalDate> localDateTime(TemporalAccessor temporal) { return date(temporal).atTime(LocalTime.from(temporal)); }

    default ChronoZonedDateTime<? extends ChronoLocalDate> zonedDateTime(TemporalAccessor temporal) {
        ZoneId zone = ZoneId.from(temporal);
        return temporal.isSupported(INSTANT_SECONDS) ? zonedDateTime(Instant.from(temporal), zone) : localDateTime(temporal).atZone(zone);
    }

    default ChronoZonedDateTime<? extends ChronoLocalDate> zonedDateTime(Instant instant, ZoneId zone) { return ZonedDateTime.ofInstant(instant, zone); }
    default String getDisplayName(TextStyle style, Locale locale) { return getId(); }
    default ChronoPeriod period(int years, int months, int days) { return Period.of(years, months, days); }

    default long epochSecond(int year, int month, int day, int hour, int minute, int second, ZoneOffset offset) {
        return LocalTime.of(hour, minute, second).toSecondOfDay() + date(year, month, day).toEpochDay() * 86400 - offset.getTotalSeconds();
    }

    default long epochSecond(Era era, int year, int month, int day, int hour, int minute, int second, ZoneOffset offset) {
        return epochSecond(prolepticYear(era, year), month, day, hour, minute, second, offset);
    }

    int compareTo(Chronology other);
    boolean equals(Object other);
    int hashCode();
    String toString();
}
