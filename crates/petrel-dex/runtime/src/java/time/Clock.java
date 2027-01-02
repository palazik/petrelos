// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

public abstract class Clock {
    protected Clock() {}

    public static Clock systemUTC() { return new Plain(ZoneOffset.UTC, null, Duration.ZERO, 0); }
    public static Clock systemDefaultZone() { return new Plain(ZoneId.systemDefault(), null, Duration.ZERO, 0); }
    public static Clock system(ZoneId zone) { return new Plain(zone, null, Duration.ZERO, 0); }
    public static Clock tickMillis(ZoneId zone) { return tick(system(zone), Duration.ofMillis(1)); }
    public static Clock tickSeconds(ZoneId zone) { return tick(system(zone), Duration.ofSeconds(1)); }
    public static Clock tickMinutes(ZoneId zone) { return tick(system(zone), Duration.ofMinutes(1)); }
    public static Clock fixed(Instant instant, ZoneId zone) { return new Fixed(instant, zone); }
    public static Clock offset(Clock base, Duration ahead) { return ahead.isZero() ? base : new Plain(base.getZone(), base, ahead, 0); }

    public static Clock tick(Clock base, Duration step) {
        if (step.isNegative()) throw new IllegalArgumentException("Tick duration must not be negative");
        long nanos = step.toNanos();
        if (nanos % 1000000 != 0 && 1000000000 % nanos != 0) throw new IllegalArgumentException("Invalid tick duration");
        return nanos <= 1 ? base : new Plain(base.getZone(), base, Duration.ZERO, nanos);
    }

    public abstract ZoneId getZone();
    public abstract Clock withZone(ZoneId zone);
    public abstract Instant instant();
    public long millis() { return instant().toEpochMilli(); }

    private static final class Fixed extends Clock {
        private final Instant instant;
        private final ZoneId zone;

        Fixed(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        public ZoneId getZone() { return zone; }
        public Clock withZone(ZoneId zone) { return new Fixed(instant, zone); }
        public Instant instant() { return instant; }
        public boolean equals(Object other) { return other instanceof Fixed && instant.equals(((Fixed) other).instant) && zone.equals(((Fixed) other).zone); }
        public int hashCode() { return instant.hashCode() ^ zone.hashCode(); }
        public String toString() { return "FixedClock[" + instant + "," + zone + "]"; }
    }

    /** That of the system, or another one that is moved or goes in steps. */
    private static final class Plain extends Clock {
        private final ZoneId zone;
        private final Clock base;
        private final Duration ahead;
        private final long step;

        Plain(ZoneId zone, Clock base, Duration ahead, long step) {
            this.zone = zone;
            this.base = base;
            this.ahead = ahead;
            this.step = step;
        }

        public ZoneId getZone() { return zone; }
        public Clock withZone(ZoneId zone) { return new Plain(zone, base == null ? null : base.withZone(zone), ahead, step); }

        public Instant instant() {
            Instant now = base == null ? Instant.now() : base.instant().plus(ahead);
            if (step == 0) return now;
            if (step % 1000000 == 0) {
                long millis = now.toEpochMilli();
                return Instant.ofEpochMilli(millis - Math.floorMod(millis, step / 1000000));
            }
            return now.minusNanos(now.getNano() % step);
        }

        public boolean equals(Object other) {
            if (!(other instanceof Plain)) return false;
            Plain o = (Plain) other;
            return zone.equals(o.zone) && java.util.Objects.equals(base, o.base) && ahead.equals(o.ahead) && step == o.step;
        }

        public int hashCode() { return zone.hashCode() + ahead.hashCode() + (int) step + (base == null ? 1 : base.hashCode()); }
        public String toString() { return base == null ? "SystemClock[" + zone + "]" : step == 0 ? "OffsetClock[" + base + "," + ahead + "]" : "TickClock[" + base + "," + Duration.ofNanos(step) + "]"; }
    }
}
