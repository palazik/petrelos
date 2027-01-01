// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

public final class Duration implements Comparable<Duration>, java.io.Serializable {
    public static final Duration ZERO = new Duration(0, 0);

    private final long seconds;
    private final int nanos;

    private Duration(long seconds, long nanos) {
        this.seconds = seconds + Math.floorDiv(nanos, 1000000000L);
        this.nanos = (int) Math.floorMod(nanos, 1000000000L);
    }

    public static Duration ofSeconds(long seconds) { return new Duration(seconds, 0); }
    public static Duration ofSeconds(long seconds, long nanos) { return new Duration(seconds, nanos); }
    public static Duration ofMillis(long millis) { return new Duration(Math.floorDiv(millis, 1000L), Math.floorMod(millis, 1000L) * 1000000); }
    public static Duration ofNanos(long nanos) { return new Duration(0, nanos); }
    public static Duration ofMinutes(long minutes) { return new Duration(minutes * 60, 0); }
    public static Duration ofHours(long hours) { return new Duration(hours * 3600, 0); }
    public static Duration ofDays(long days) { return new Duration(days * 86400, 0); }
    public static Duration between(Instant a, Instant b) { return new Duration(b.getEpochSecond() - a.getEpochSecond(), b.getNano() - a.getNano()); }

    public long getSeconds() { return seconds; }
    public int getNano() { return nanos; }
    public long toMillis() { return seconds * 1000 + nanos / 1000000; }
    public long toNanos() { return seconds * 1000000000 + nanos; }
    public long toMinutes() { return seconds / 60; }
    public long toHours() { return seconds / 3600; }
    public long toDays() { return seconds / 86400; }
    public boolean isZero() { return seconds == 0 && nanos == 0; }
    public boolean isNegative() { return seconds < 0; }
    public Duration plus(Duration other) { return new Duration(seconds + other.seconds, (long) nanos + other.nanos); }
    public Duration minus(Duration other) { return new Duration(seconds - other.seconds, (long) nanos - other.nanos); }
    public int compareTo(Duration other) { return seconds != other.seconds ? Long.compare(seconds, other.seconds) : nanos - other.nanos; }
    public boolean equals(Object other) { return other instanceof Duration && compareTo((Duration) other) == 0; }
    public int hashCode() { return Long.hashCode(seconds) * 31 + nanos; }
    public String toString() { return "PT" + seconds + (nanos == 0 ? "" : "." + String.format("%09d", nanos)) + "S"; }
}
