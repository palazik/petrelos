// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** The numbers that Java promises for each seed. */
public class Random implements java.io.Serializable {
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

    public int nextInt(int start, int end) {
        return start + nextInt(end - start);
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

    private <T> java.util.Iterator<T> petrelMany(long count, java.util.function.Supplier<T> make) {
        if (count < 0) throw new IllegalArgumentException("size must be non-negative");
        return new java.util.Iterator<T>() {
            private long left = count;
            public boolean hasNext() { return left > 0; }
            public T next() { left--; return make.get(); }
        };
    }

    private static void petrelRange(boolean fine) { if (!fine) throw new IllegalArgumentException("bound must be greater than origin"); }

    private int petrelBetween(int start, int end) {
        int r = nextInt(), n = end - start, m = n - 1;
        if ((n & m) == 0) return (r & m) + start;
        if (n > 0) {
            for (int u = r >>> 1; u + m - (r = u % n) < 0; u = nextInt() >>> 1) { }
            return r + start;
        }
        while (r < start || r >= end) r = nextInt();
        return r;
    }

    private long petrelBetween(long start, long end) {
        long r = nextLong(), n = end - start, m = n - 1;
        if ((n & m) == 0) return (r & m) + start;
        if (n > 0) {
            for (long u = r >>> 1; u + m - (r = u % n) < 0; u = nextLong() >>> 1) { }
            return r + start;
        }
        while (r < start || r >= end) r = nextLong();
        return r;
    }

    private double petrelBetween(double start, double end) {
        double r = nextDouble() * (end - start) + start;
        return r >= end ? Math.nextDown(end) : r;
    }

    public java.util.stream.IntStream ints(long count) { return java.util.stream.IntStream.petrelOf(petrelMany(count, () -> nextInt())); }
    public java.util.stream.IntStream ints() { return ints(Long.MAX_VALUE); }
    public java.util.stream.IntStream ints(long count, int start, int end) { petrelRange(start < end); return java.util.stream.IntStream.petrelOf(petrelMany(count, () -> petrelBetween(start, end))); }
    public java.util.stream.IntStream ints(int start, int end) { return ints(Long.MAX_VALUE, start, end); }
    public java.util.stream.LongStream longs(long count) { return java.util.stream.LongStream.petrelOf(petrelMany(count, () -> nextLong())); }
    public java.util.stream.LongStream longs() { return longs(Long.MAX_VALUE); }
    public java.util.stream.LongStream longs(long count, long start, long end) { petrelRange(start < end); return java.util.stream.LongStream.petrelOf(petrelMany(count, () -> petrelBetween(start, end))); }
    public java.util.stream.LongStream longs(long start, long end) { return longs(Long.MAX_VALUE, start, end); }
    public java.util.stream.DoubleStream doubles(long count) { return java.util.stream.DoubleStream.petrelOf(petrelMany(count, () -> nextDouble())); }
    public java.util.stream.DoubleStream doubles() { return doubles(Long.MAX_VALUE); }
    public java.util.stream.DoubleStream doubles(long count, double start, double end) { petrelRange(start < end); return java.util.stream.DoubleStream.petrelOf(petrelMany(count, () -> petrelBetween(start, end))); }
    public java.util.stream.DoubleStream doubles(double start, double end) { return doubles(Long.MAX_VALUE, start, end); }
}
