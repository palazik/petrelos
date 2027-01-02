// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.random.RandomGenerator;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/** The numbers that Java promises for each seed. */
public class Random implements RandomGenerator, java.io.Serializable {
    private static long count = 8682522807148012L;

    private long seed;
    private double spare;
    private boolean hasSpare;

    public Random() {
        this((count *= 1181783497276652981L) ^ System.nanoTime() ^ System.currentTimeMillis() << 20);
    }

    public Random(long seed) {
        setSeed(seed);
    }

    public void setSeed(long seed) {
        this.seed = (seed ^ 0x5deece66dL) & (1L << 48) - 1;
        hasSpare = false;
    }

    protected int next(int bits) {
        seed = seed * 0x5deece66dL + 0xbL & (1L << 48) - 1;
        return (int) (seed >>> 48 - bits);
    }

    public int nextInt() {
        return next(32);
    }

    public int nextInt(int end) {
        if (end <= 0) throw new IllegalArgumentException("bound must be positive");
        int bits = next(31);
        if ((end & -end) == end) return (int) (end * (long) bits >> 31);
        int value = bits % end;
        while (bits - value + (end - 1) < 0) {
            bits = next(31);
            value = bits % end;
        }
        return value;
    }

    public long nextLong() {
        return ((long) next(32) << 32) + next(32);
    }

    public boolean nextBoolean() {
        return next(1) != 0;
    }

    public float nextFloat() {
        return next(24) / (float) (1 << 24);
    }

    public double nextDouble() {
        return (((long) next(26) << 27) + next(27)) * 0x1.0p-53;
    }

    public void nextBytes(byte[] out) {
        for (int i = 0; i < out.length; ) {
            int value = nextInt();
            for (int k = 0; k < 4 && i < out.length; k++, value >>= 8) out[i++] = (byte) value;
        }
    }

    public double nextGaussian() {
        if (hasSpare) {
            hasSpare = false;
            return spare;
        }
        double a, b, size;
        do {
            a = 2 * nextDouble() - 1;
            b = 2 * nextDouble() - 1;
            size = a * a + b * b;
        } while (size >= 1 || size == 0);
        double scale = Math.sqrt(-2 * Math.log(size) / size);
        spare = b * scale;
        hasSpare = true;
        return a * scale;
    }

    /** The same numbers as `from` gives, for whoever needs this class. */
    public static Random from(RandomGenerator from) {
        if (from instanceof Random) return (Random) from;
        Objects.requireNonNull(from);
        return new Random(0) {
            private boolean ready = true;
            public void setSeed(long seed) { if (ready) throw new UnsupportedOperationException(); }
            protected int next(int bits) { return from.nextInt() >>> 32 - bits; }
            public long nextLong() { return from.nextLong(); }
            public int nextInt() { return from.nextInt(); }
            public int nextInt(int end) { return from.nextInt(end); }
            public boolean nextBoolean() { return from.nextBoolean(); }
            public float nextFloat() { return from.nextFloat(); }
            public double nextDouble() { return from.nextDouble(); }
            public double nextGaussian() { return from.nextGaussian(); }
            public void nextBytes(byte[] out) { from.nextBytes(out); }
        };
    }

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
