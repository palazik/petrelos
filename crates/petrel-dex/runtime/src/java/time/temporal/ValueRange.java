// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import java.time.DateTimeException;

public final class ValueRange implements java.io.Serializable {
    private final long least, mostLeast, leastMost, most;

    private ValueRange(long least, long mostLeast, long leastMost, long most) {
        this.least = least;
        this.mostLeast = mostLeast;
        this.leastMost = leastMost;
        this.most = most;
    }

    public static ValueRange of(long min, long max) {
        if (min > max) throw new IllegalArgumentException("Minimum value must be less than maximum value");
        return new ValueRange(min, min, max, max);
    }

    public static ValueRange of(long min, long leastMax, long max) { return of(min, min, leastMax, max); }

    public static ValueRange of(long min, long mostMin, long leastMax, long max) {
        if (min > mostMin) throw new IllegalArgumentException("Smallest minimum value must be less than largest minimum value");
        if (leastMax > max) throw new IllegalArgumentException("Smallest maximum value must be less than largest maximum value");
        if (mostMin > max) throw new IllegalArgumentException("Largest minimum value must be less than largest maximum value");
        return new ValueRange(min, mostMin, leastMax, max);
    }

    public boolean isFixed() { return least == mostLeast && leastMost == most; }
    public long getMinimum() { return least; }
    public long getLargestMinimum() { return mostLeast; }
    public long getSmallestMaximum() { return leastMost; }
    public long getMaximum() { return most; }
    public boolean isIntValue() { return least >= Integer.MIN_VALUE && most <= Integer.MAX_VALUE; }
    public boolean isValidValue(long value) { return value >= least && value <= most; }
    public boolean isValidIntValue(long value) { return isIntValue() && isValidValue(value); }

    public long checkValidValue(long value, TemporalField field) {
        if (isValidValue(value)) return value;
        throw new DateTimeException("Invalid value" + (field == null ? "" : " for " + field) + " (valid values " + this + "): " + value);
    }

    public int checkValidIntValue(long value, TemporalField field) {
        if (isValidIntValue(value)) return (int) value;
        throw new DateTimeException("Invalid value" + (field == null ? "" : " for " + field) + " (valid values " + this + "): " + value);
    }

    public boolean equals(Object other) {
        if (!(other instanceof ValueRange)) return false;
        ValueRange o = (ValueRange) other;
        return least == o.least && mostLeast == o.mostLeast && leastMost == o.leastMost && most == o.most;
    }

    public int hashCode() { return Long.hashCode(least + mostLeast * 31 + leastMost * 961 + most * 29791); }

    public String toString() {
        return least + (least == mostLeast ? "" : "/" + mostLeast) + " - " + leastMost + (leastMost == most ? "" : "/" + most);
    }
}
