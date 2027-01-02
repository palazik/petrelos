// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import static java.time.temporal.ChronoField.OFFSET_SECONDS;

import java.time.temporal.*;
import java.time.zone.ZoneRules;

public final class ZoneOffset extends ZoneId implements TemporalAccessor, TemporalAdjuster, Comparable<ZoneOffset>, java.io.Serializable {
    public static final ZoneOffset UTC = new ZoneOffset(0), MIN = new ZoneOffset(-18 * 3600), MAX = new ZoneOffset(18 * 3600);

    private final int seconds;
    private final String id;
    private ZoneRules rules;

    private ZoneOffset(int seconds) {
        this.seconds = seconds;
        int size = Math.abs(seconds);
        StringBuilder out = LocalTime.two(LocalTime.two(new StringBuilder(seconds < 0 ? "-" : "+"), size / 3600).append(':'), size / 60 % 60);
        if (size % 60 != 0) LocalTime.two(out.append(':'), size % 60);
        id = seconds == 0 ? "Z" : out.toString();
    }

    private static int digits(String id, int at, boolean colon) {
        if (colon && id.charAt(at - 1) != ':') throw new DateTimeException("Invalid ID for ZoneOffset, colon not found when expected: " + id);
        char a = id.charAt(at), b = id.charAt(at + 1);
        if (a < '0' || a > '9' || b < '0' || b > '9') throw new DateTimeException("Invalid ID for ZoneOffset, non numeric characters found: " + id);
        return (a - '0') * 10 + b - '0';
    }

    public static ZoneOffset of(String id) {
        if (id.equals("Z")) return UTC;
        String all = id.length() == 2 ? id.charAt(0) + "0" + id.charAt(1) : id;
        int size = all.length(), minutes = 0, seconds = 0;
        if (size != 3 && size != 5 && size != 6 && size != 7 && size != 9) throw new DateTimeException("Invalid ID for ZoneOffset, invalid format: " + id);
        int hours = digits(all, 1, false);
        if (size == 5 || size == 7) minutes = digits(all, 3, false);
        if (size == 6 || size == 9) minutes = digits(all, 4, true);
        if (size == 7) seconds = digits(all, 5, false);
        if (size == 9) seconds = digits(all, 7, true);
        char sign = all.charAt(0);
        if (sign != '+' && sign != '-') throw new DateTimeException("Invalid ID for ZoneOffset, plus/minus not found when expected: " + id);
        return sign == '-' ? ofHoursMinutesSeconds(-hours, -minutes, -seconds) : ofHoursMinutesSeconds(hours, minutes, seconds);
    }

    public static ZoneOffset ofHours(int hours) { return ofHoursMinutesSeconds(hours, 0, 0); }
    public static ZoneOffset ofHoursMinutes(int hours, int minutes) { return ofHoursMinutesSeconds(hours, minutes, 0); }

    public static ZoneOffset ofHoursMinutesSeconds(int hours, int minutes, int seconds) {
        if (hours < -18 || hours > 18) throw new DateTimeException("Zone offset hours not in valid range: value " + hours + " is not in the range -18 to 18");
        if (hours > 0 && (minutes < 0 || seconds < 0)) throw new DateTimeException("Zone offset minutes and seconds must be positive because hours is positive");
        if (hours < 0 && (minutes > 0 || seconds > 0)) throw new DateTimeException("Zone offset minutes and seconds must be negative because hours is negative");
        if (minutes > 0 && seconds < 0 || minutes < 0 && seconds > 0) throw new DateTimeException("Zone offset minutes and seconds must have the same sign");
        if (minutes < -59 || minutes > 59) throw new DateTimeException("Zone offset minutes not in valid range: value " + minutes + " is not in the range -59 to 59");
        if (seconds < -59 || seconds > 59) throw new DateTimeException("Zone offset seconds not in valid range: value " + seconds + " is not in the range -59 to 59");
        if (Math.abs(hours) == 18 && (minutes | seconds) != 0) throw new DateTimeException("Zone offset not in valid range: -18:00 to +18:00");
        return ofTotalSeconds(hours * 3600 + minutes * 60 + seconds);
    }

    public static ZoneOffset ofTotalSeconds(int seconds) {
        if (seconds < -18 * 3600 || seconds > 18 * 3600) throw new DateTimeException("Zone offset not in valid range: -18:00 to +18:00");
        return seconds == 0 ? UTC : new ZoneOffset(seconds);
    }

    public static ZoneOffset from(TemporalAccessor temporal) {
        ZoneOffset offset = temporal.query(TemporalQueries.offset());
        if (offset == null) throw Month.cannot("ZoneOffset", temporal, null);
        return offset;
    }

    public int getTotalSeconds() { return seconds; }
    public String getId() { return id; }

    public ZoneRules getRules() {
        if (rules == null) rules = ZoneRules.of(this);
        return rules;
    }

    public ZoneId normalized() { return this; }
    public boolean isSupported(TemporalField field) { return field instanceof ChronoField ? field == OFFSET_SECONDS : field != null && field.isSupportedBy(this); }
    public ValueRange range(TemporalField field) { return TemporalAccessor.super.range(field); }

    public int get(TemporalField field) {
        if (field == OFFSET_SECONDS) return seconds;
        if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        return range(field).checkValidIntValue(getLong(field), field);
    }

    public long getLong(TemporalField field) {
        if (field == OFFSET_SECONDS) return seconds;
        if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
        return field.getFrom(this);
    }

    @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
        return query == TemporalQueries.offset() || query == TemporalQueries.zone() ? (R) this : TemporalAccessor.super.query(query);
    }

    public Temporal adjustInto(Temporal temporal) { return temporal.with(OFFSET_SECONDS, seconds); }
    public int compareTo(ZoneOffset other) { return other.seconds - seconds; }
    public boolean equals(Object other) { return other instanceof ZoneOffset && seconds == ((ZoneOffset) other).seconds; }
    public int hashCode() { return seconds; }
    public String toString() { return id; }
}
