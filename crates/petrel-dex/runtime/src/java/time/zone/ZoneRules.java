// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.zone;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * How far clocks are ahead at a place, and when. The known changes since 1970 come from a table, and those of later years
 * from a rule, if the place has one.
 */
public final class ZoneRules implements java.io.Serializable {
    private static String[] names;

    /** When each of the changes comes, and what is true before the first one and after each. */
    private final long[] at;
    private final ZoneOffset[] offsets, standards;
    /** The first offset, the second one, and for each of their beginnings: month, week, day, second. */
    private final int[] rule;

    private ZoneRules(long[] at, ZoneOffset[] offsets, ZoneOffset[] standards, int[] rule) {
        this.at = at;
        this.offsets = offsets;
        this.standards = standards;
        this.rule = rule;
    }

    public static ZoneRules of(ZoneOffset offset) { return new ZoneRules(new long[0], new ZoneOffset[] {offset}, new ZoneOffset[] {offset}, null); }

    /** All places that the system knows. */
    public static synchronized String[] petrelNames() {
        if (names == null) names = petrel.Host.zones().split("\n");
        return names;
    }

    /** What is known about a place, or null. Changes are separated by spaces, and a rule comes after a bar. */
    public static ZoneRules petrelNamed(String name) {
        String text = petrel.Host.zone(name);
        if (text == null) return null;
        int bar = text.indexOf('|');
        int[] rule = null;
        if (bar >= 0) {
            String[] parts = text.substring(bar + 1).split(",");
            rule = new int[parts.length];
            for (int i = 0; i < rule.length; i++) rule[i] = Integer.parseInt(parts[i]);
            text = text.substring(0, bar);
        }
        String[] parts = text.split(" ");
        long[] at = new long[parts.length - 1];
        ZoneOffset[] offsets = new ZoneOffset[parts.length], standards = new ZoneOffset[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String[] words = parts[i].split(",");
            int next = 0;
            // Each moment is written as the time since the one before it.
            if (i > 0) at[i - 1] = (i > 1 ? at[i - 2] : 0) + Long.parseLong(words[next++]);
            offsets[i] = ZoneOffset.ofTotalSeconds(Integer.parseInt(words[next++]));
            standards[i] = next < words.length ? ZoneOffset.ofTotalSeconds(Integer.parseInt(words[next])) : offsets[i];
        }
        return new ZoneRules(at, offsets, standards, rule);
    }

    public boolean isFixedOffset() { return at.length == 0 && rule == null; }

    private int place(long second) {
        int found = Arrays.binarySearch(at, second);
        return found >= 0 ? found + 1 : -found - 1;
    }

    /** One of the two changes of a year by the rule. */
    private ZoneOffsetTransition change(int year, int which) {
        int from = 2 + which * 4;
        LocalDate first = LocalDate.of(year, rule[from], 1);
        DayOfWeek day = DayOfWeek.SUNDAY.plus(rule[from + 2]);
        int week = rule[from + 1];
        LocalDate date = first.with(week == 5 ? TemporalAdjusters.lastInMonth(day) : TemporalAdjusters.dayOfWeekInMonth(week, day));
        int before = rule[which], after = rule[1 - which];
        return new ZoneOffsetTransition(date.toEpochDay() * 86400 + rule[from + 3] - before, ZoneOffset.ofTotalSeconds(before), ZoneOffset.ofTotalSeconds(after));
    }

    /** The changes around a moment, in order, at least one on each side if there are any. */
    private TreeSet<ZoneOffsetTransition> around(long second) {
        TreeSet<ZoneOffsetTransition> out = new TreeSet<>();
        int place = place(second);
        for (int i = Math.max(0, place - 2); i < Math.min(at.length, place + 2); i++) {
            if (!offsets[i].equals(offsets[i + 1])) out.add(new ZoneOffsetTransition(at[i], offsets[i], offsets[i + 1]));
        }
        if (rule != null && place + 2 > at.length) {
            int year = LocalDate.ofEpochDay(Math.max(-999999998L * 365, Math.min(999999998L * 365, Math.floorDiv(second, 86400L)))).getYear();
            for (int y = year - 1; y <= year + 1; y++) {
                for (int which = 0; which < 2; which++) {
                    ZoneOffsetTransition next = change(y, which);
                    if (at.length == 0 || next.toEpochSecond() > at[at.length - 1]) out.add(next);
                }
            }
        }
        return out;
    }

    private ZoneOffset offset(long second) {
        if (rule == null || at.length > 0 && second < at[at.length - 1]) return offsets[place(second)];
        ZoneOffset now = offsets[at.length];
        for (ZoneOffsetTransition change : around(second)) {
            if (change.toEpochSecond() <= second) now = change.getOffsetAfter();
        }
        return now;
    }

    public ZoneOffset getOffset(Instant instant) { return isFixedOffset() ? offsets[0] : offset(instant.getEpochSecond()); }

    public ZoneOffset getOffset(LocalDateTime local) {
        if (isFixedOffset()) return offsets[0];
        long second = local.toEpochSecond(ZoneOffset.UTC);
        ZoneOffset now = offset(second - 2 * 86400);
        for (ZoneOffsetTransition change : around(second)) {
            if (change.toEpochSecond() <= second - 2 * 86400) continue;
            if (inside(change, second)) return change.getOffsetBefore();
            if (second >= change.toEpochSecond() + change.getOffsetAfter().getTotalSeconds()) now = change.getOffsetAfter();
        }
        return now;
    }

    /** Whether this time of the clock is left out by a change, or comes twice. */
    private static boolean inside(ZoneOffsetTransition change, long local) {
        long a = change.toEpochSecond() + change.getOffsetBefore().getTotalSeconds(), b = change.toEpochSecond() + change.getOffsetAfter().getTotalSeconds();
        return local >= Math.min(a, b) && local < Math.max(a, b);
    }

    public ZoneOffsetTransition getTransition(LocalDateTime local) {
        if (isFixedOffset()) return null;
        long second = local.toEpochSecond(ZoneOffset.UTC);
        for (ZoneOffsetTransition change : around(second)) {
            if (inside(change, second)) return change;
        }
        return null;
    }

    public List<ZoneOffset> getValidOffsets(LocalDateTime local) {
        ZoneOffsetTransition change = getTransition(local);
        return change == null ? Collections.singletonList(getOffset(local)) : change.valid();
    }

    public boolean isValidOffset(LocalDateTime local, ZoneOffset offset) { return getValidOffsets(local).contains(offset); }

    public ZoneOffset getStandardOffset(Instant instant) {
        long second = instant.getEpochSecond();
        if (rule == null || at.length > 0 && second < at[at.length - 1]) return standards[place(second)];
        return ZoneOffset.ofTotalSeconds(rule[0]);
    }

    public Duration getDaylightSavings(Instant instant) { return Duration.ofSeconds(getOffset(instant).getTotalSeconds() - getStandardOffset(instant).getTotalSeconds()); }
    public boolean isDaylightSavings(Instant instant) { return !getStandardOffset(instant).equals(getOffset(instant)); }

    public ZoneOffsetTransition nextTransition(Instant instant) {
        if (isFixedOffset()) return null;
        for (ZoneOffsetTransition change : around(instant.getEpochSecond())) {
            if (change.toEpochSecond() > instant.getEpochSecond()) return change;
        }
        return null;
    }

    public ZoneOffsetTransition previousTransition(Instant instant) {
        if (isFixedOffset()) return null;
        long second = instant.getNano() > 0 ? instant.getEpochSecond() + 1 : instant.getEpochSecond();
        ZoneOffsetTransition last = null;
        for (ZoneOffsetTransition change : around(second)) {
            if (change.toEpochSecond() < second) last = change;
        }
        return last;
    }

    public List<ZoneOffsetTransition> getTransitions() {
        List<ZoneOffsetTransition> all = new ArrayList<>();
        for (int i = 0; i < at.length; i++) {
            if (!offsets[i].equals(offsets[i + 1])) all.add(new ZoneOffsetTransition(at[i], offsets[i], offsets[i + 1]));
        }
        return Collections.unmodifiableList(all);
    }

    public boolean equals(Object other) {
        if (!(other instanceof ZoneRules)) return false;
        ZoneRules o = (ZoneRules) other;
        return Arrays.equals(at, o.at) && Arrays.equals(offsets, o.offsets) && Arrays.equals(standards, o.standards) && Arrays.equals(rule, o.rule);
    }

    public int hashCode() { return Arrays.hashCode(at) ^ Arrays.hashCode(offsets) ^ Arrays.hashCode(rule); }
    public String toString() { return "ZoneRules[currentStandardOffset=" + standards[at.length] + "]"; }
}
