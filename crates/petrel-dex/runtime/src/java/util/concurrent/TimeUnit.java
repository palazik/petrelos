// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public enum TimeUnit {
    NANOSECONDS(1), MICROSECONDS(1000), MILLISECONDS(1000000), SECONDS(1000000000L), MINUTES(60000000000L),
    HOURS(3600000000000L), DAYS(86400000000000L);

    private final long nanos;

    TimeUnit(long nanos) {
        this.nanos = nanos;
    }

    public long convert(long time, TimeUnit unit) {
        if (unit.nanos <= nanos) return time / (nanos / unit.nanos);
        long by = unit.nanos / nanos;
        if (time > Long.MAX_VALUE / by) return Long.MAX_VALUE;
        if (time < Long.MIN_VALUE / by) return Long.MIN_VALUE;
        return time * by;
    }

    public long toNanos(long time) { return NANOSECONDS.convert(time, this); }
    public long toMicros(long time) { return MICROSECONDS.convert(time, this); }
    public long toMillis(long time) { return MILLISECONDS.convert(time, this); }
    public long toSeconds(long time) { return SECONDS.convert(time, this); }
    public long toMinutes(long time) { return MINUTES.convert(time, this); }
    public long toHours(long time) { return HOURS.convert(time, this); }
    public long toDays(long time) { return DAYS.convert(time, this); }
    public void sleep(long time) throws InterruptedException { if (time > 0) Thread.sleep(toMillis(time)); }

    public void timedJoin(Thread thread, long time) throws InterruptedException { if (time > 0) thread.join(toMillis(time)); }
    public void timedWait(Object object, long time) throws InterruptedException { if (time > 0) object.wait(toMillis(time)); }

    /** When a time from now is over, for a wait in a loop. Long waits are a year. */
    long petrelEnd(long time) { return System.nanoTime() / 1000000 + Math.min(Math.max(0, toMillis(time)), 31536000000L); }
}
