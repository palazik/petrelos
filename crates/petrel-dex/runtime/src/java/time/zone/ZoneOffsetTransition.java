// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.zone;

import java.time.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A moment at which the clocks are changed. */
public final class ZoneOffsetTransition implements Comparable<ZoneOffsetTransition>, java.io.Serializable {
    private final long second;
    private final ZoneOffset before, after;

    ZoneOffsetTransition(long second, ZoneOffset before, ZoneOffset after) {
        this.second = second;
        this.before = before;
        this.after = after;
    }

    public static ZoneOffsetTransition of(LocalDateTime transition, ZoneOffset before, ZoneOffset after) {
        if (before.equals(after)) throw new IllegalArgumentException("Offsets must not be equal");
        if (transition.getNano() != 0) throw new IllegalArgumentException("Nano-of-second must be zero");
        return new ZoneOffsetTransition(transition.toEpochSecond(before), before, after);
    }

    public Instant getInstant() { return Instant.ofEpochSecond(second); }
    public long toEpochSecond() { return second; }
    public LocalDateTime getDateTimeBefore() { return LocalDateTime.ofEpochSecond(second, 0, before); }
    public LocalDateTime getDateTimeAfter() { return LocalDateTime.ofEpochSecond(second, 0, after); }
    public ZoneOffset getOffsetBefore() { return before; }
    public ZoneOffset getOffsetAfter() { return after; }
    public Duration getDuration() { return Duration.ofSeconds(after.getTotalSeconds() - before.getTotalSeconds()); }
    public boolean isGap() { return after.getTotalSeconds() > before.getTotalSeconds(); }
    public boolean isOverlap() { return after.getTotalSeconds() < before.getTotalSeconds(); }
    public boolean isValidOffset(ZoneOffset offset) { return !isGap() && (before.equals(offset) || after.equals(offset)); }
    List<ZoneOffset> valid() { return isGap() ? Collections.<ZoneOffset>emptyList() : Collections.unmodifiableList(Arrays.asList(before, after)); }
    public int compareTo(ZoneOffsetTransition other) { return Long.compare(second, other.second); }

    public boolean equals(Object other) {
        if (!(other instanceof ZoneOffsetTransition)) return false;
        ZoneOffsetTransition o = (ZoneOffsetTransition) other;
        return second == o.second && before.equals(o.before) && after.equals(o.after);
    }

    public int hashCode() { return getDateTimeBefore().hashCode() ^ before.hashCode() ^ Integer.rotateLeft(after.hashCode(), 16); }
    public String toString() { return "Transition[" + (isGap() ? "Gap" : "Overlap") + " at " + getDateTimeBefore() + before + " to " + after + "]"; }
}
