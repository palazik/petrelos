// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.util.Iterator;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/** Numbers within limits, and streams of them, from any source of chance. */
public final class Chances {
    private Chances() {}

    private static void fine(boolean fine, String why) { if (!fine) throw new IllegalArgumentException(why); }

    public static void limit(boolean fine) { fine(fine, "bound must be positive"); }
    public static void finite(boolean fine) { fine(fine, "bound must be finite and positive"); }
    public static void order(boolean fine) { fine(fine, "bound must be greater than origin"); }

    public static int between(RandomGenerator from, int start, int end) {
        int r = from.nextInt(), n = end - start, m = n - 1;
        if ((n & m) == 0) return (r & m) + start;
        if (n > 0) {
            for (int u = r >>> 1; u + m - (r = u % n) < 0; u = from.nextInt() >>> 1) { }
            return r + start;
        }
        while (r < start || r >= end) r = from.nextInt();
        return r;
    }

    public static long between(RandomGenerator from, long start, long end) {
        long r = from.nextLong(), n = end - start, m = n - 1;
        if ((n & m) == 0) return (r & m) + start;
        if (n > 0) {
            for (long u = r >>> 1; u + m - (r = u % n) < 0; u = from.nextLong() >>> 1) { }
            return r + start;
        }
        while (r < start || r >= end) r = from.nextLong();
        return r;
    }

    public static double between(RandomGenerator from, double start, double end) {
        double r = from.nextDouble(), size = end - start;
        r = size < Double.POSITIVE_INFINITY ? r * size + start : (r * (end / 2 - start / 2) + start / 2) * 2;
        return r >= end ? Math.nextDown(end) : r;
    }

    public static float between(RandomGenerator from, float start, float end) {
        float r = from.nextFloat(), size = end - start;
        r = size < Float.POSITIVE_INFINITY ? r * size + start : (r * (end / 2 - start / 2) + start / 2) * 2;
        return r >= end ? Math.nextDown(end) : r;
    }

    private static <T> Iterator<T> many(long count, Supplier<T> make) {
        fine(count >= 0, "size must be non-negative");
        return new Iterator<T>() {
            private long left = count;
            public boolean hasNext() { return left > 0; }
            public T next() { if (left < Long.MAX_VALUE) left--; return make.get(); }
        };
    }

    public static IntStream ints(RandomGenerator from, long count) { return IntStream.petrelOf(many(count, from::nextInt)); }
    public static LongStream longs(RandomGenerator from, long count) { return LongStream.petrelOf(many(count, from::nextLong)); }
    public static DoubleStream doubles(RandomGenerator from, long count) { return DoubleStream.petrelOf(many(count, from::nextDouble)); }

    public static IntStream ints(RandomGenerator from, long count, int start, int end) {
        Iterator<Integer> all = many(count, () -> between(from, start, end));
        order(start < end);
        return IntStream.petrelOf(all);
    }

    public static LongStream longs(RandomGenerator from, long count, long start, long end) {
        Iterator<Long> all = many(count, () -> between(from, start, end));
        order(start < end);
        return LongStream.petrelOf(all);
    }

    public static DoubleStream doubles(RandomGenerator from, long count, double start, double end) {
        Iterator<Double> all = many(count, () -> between(from, start, end));
        order(start < end && end - start < Double.POSITIVE_INFINITY);
        return DoubleStream.petrelOf(all);
    }
}
