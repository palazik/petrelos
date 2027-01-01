// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

public final class Instant implements Comparable<Instant>, java.io.Serializable {
    public static final Instant EPOCH = new Instant(0, 0);

    private final long seconds;
    private final int nanos;

    private Instant(long seconds, long nanos) {
        this.seconds = seconds + Math.floorDiv(nanos, 1000000000L);
        this.nanos = (int) Math.floorMod(nanos, 1000000000L);
    }

    public static Instant now() { return ofEpochMilli(System.currentTimeMillis()); }
    public static Instant ofEpochMilli(long millis) { return new Instant(Math.floorDiv(millis, 1000L), Math.floorMod(millis, 1000L) * 1000000); }
    public static Instant ofEpochSecond(long seconds) { return new Instant(seconds, 0); }
    public static Instant ofEpochSecond(long seconds, long nanos) { return new Instant(seconds, nanos); }

    public long getEpochSecond() { return seconds; }
    public int getNano() { return nanos; }
    public long toEpochMilli() { return seconds * 1000 + nanos / 1000000; }
    public Instant plus(Duration time) { return new Instant(seconds + time.getSeconds(), (long) nanos + time.getNano()); }
    public Instant minus(Duration time) { return new Instant(seconds - time.getSeconds(), (long) nanos - time.getNano()); }
    public Instant plusMillis(long millis) { return plus(Duration.ofMillis(millis)); }
    public Instant plusSeconds(long count) { return new Instant(seconds + count, nanos); }
    public boolean isBefore(Instant other) { return compareTo(other) < 0; }
    public boolean isAfter(Instant other) { return compareTo(other) > 0; }
    public int compareTo(Instant other) { return seconds != other.seconds ? Long.compare(seconds, other.seconds) : nanos - other.nanos; }
    public boolean equals(Object other) { return other instanceof Instant && compareTo((Instant) other) == 0; }
    public int hashCode() { return Long.hashCode(seconds) * 31 + nanos; }

    public String toString() {
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        String rest = nanos == 0 ? "" : String.format(".%09d", nanos).replaceAll("(000)+$", "");
        return format.format(new java.util.Date(seconds * 1000)) + rest + "Z";
    }
}
