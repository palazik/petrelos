// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.util.Objects;

public final class Range<T extends Comparable<? super T>> {
    private final T low, high;

    public Range(T low, T high) {
        this.low = Objects.requireNonNull(low, "lower must not be null");
        this.high = Objects.requireNonNull(high, "upper must not be null");
        if (low.compareTo(high) > 0) throw new IllegalArgumentException("lower must be less than or equal to upper");
    }

    private static <U extends Comparable<? super U>> U less(U a, U b) { return a.compareTo(b) <= 0 ? a : b; }
    private static <U extends Comparable<? super U>> U more(U a, U b) { return a.compareTo(b) >= 0 ? a : b; }
    public static <U extends Comparable<? super U>> Range<U> create(U low, U high) { return new Range<>(low, high); }
    public T getLower() { return low; }
    public T getUpper() { return high; }
    public boolean contains(T value) { return value.compareTo(low) >= 0 && value.compareTo(high) <= 0; }
    public boolean contains(Range<T> range) { return contains(range.low) && contains(range.high); }
    public T clamp(T value) { return value.compareTo(low) < 0 ? low : value.compareTo(high) > 0 ? high : value; }
    public Range<T> intersect(Range<T> other) { return intersect(other.low, other.high); }
    public Range<T> intersect(T from, T to) { return new Range<>(more(low, from), less(high, to)); }
    public Range<T> extend(Range<T> other) { return extend(other.low, other.high); }
    public Range<T> extend(T from, T to) { return new Range<>(less(low, from), more(high, to)); }
    public Range<T> extend(T value) { return extend(value, value); }
    public boolean equals(Object other) { return other instanceof Range && low.equals(((Range<?>) other).low) && high.equals(((Range<?>) other).high); }
    public int hashCode() { return Objects.hash(low, high); }
    public String toString() { return "[" + low + ", " + high + "]"; }
}
