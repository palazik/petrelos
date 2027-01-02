// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.random.RandomGenerator;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/** SplitMix64: a counter with a step of its own, whose bits are mixed for each number. */
public final class SplittableRandom implements RandomGenerator {
    private static final long STEP = 0x9e3779b97f4a7c15L;
    private final long step;
    private long seed;

    private SplittableRandom(long seed, long step) {
        this.seed = seed;
        this.step = step;
    }

    public SplittableRandom(long seed) { this(seed, STEP); }

    public SplittableRandom() {
        Random other = new Random();
        seed = other.nextLong();
        step = odd(other.nextLong());
    }

    private static long mixed(long z) {
        z = (z ^ z >>> 30) * 0xbf58476d1ce4e5b9L;
        z = (z ^ z >>> 27) * 0x94d049bb133111ebL;
        return z ^ z >>> 31;
    }

    /** A good step is odd, and its bits change often enough. */
    private static long odd(long z) {
        z = (z ^ z >>> 33) * 0xff51afd7ed558ccdL;
        z = (z ^ z >>> 33) * 0xc4ceb9fe1a85ec53L;
        z = z ^ z >>> 33 | 1;
        return Long.bitCount(z ^ z >>> 1) < 24 ? z ^ 0xaaaaaaaaaaaaaaaaL : z;
    }

    private long next() { return seed += step; }
    public SplittableRandom split() { return new SplittableRandom(nextLong(), odd(next())); }
    public long nextLong() { return mixed(next()); }

    public int nextInt() {
        long z = next();
        z = (z ^ z >>> 33) * 0x62a9d9ed799705f5L;
        return (int) ((z ^ z >>> 28) * 0xcb24d0a5c88c35b3L >>> 32);
    }

    public void nextBytes(byte[] out) { RandomGenerator.super.nextBytes(out); }
    public IntStream ints() { return RandomGenerator.super.ints(); }
    public IntStream ints(long count) { return RandomGenerator.super.ints(count); }
    public IntStream ints(int start, int end) { return RandomGenerator.super.ints(start, end); }
    public IntStream ints(long count, int start, int end) { return RandomGenerator.super.ints(count, start, end); }
    public LongStream longs() { return RandomGenerator.super.longs(); }
    public LongStream longs(long count) { return RandomGenerator.super.longs(count); }
    public LongStream longs(long start, long end) { return RandomGenerator.super.longs(start, end); }
    public LongStream longs(long count, long start, long end) { return RandomGenerator.super.longs(count, start, end); }
    public DoubleStream doubles() { return RandomGenerator.super.doubles(); }
    public DoubleStream doubles(long count) { return RandomGenerator.super.doubles(count); }
    public DoubleStream doubles(double start, double end) { return RandomGenerator.super.doubles(start, end); }
    public DoubleStream doubles(long count, double start, double end) { return RandomGenerator.super.doubles(count, start, end); }
}
