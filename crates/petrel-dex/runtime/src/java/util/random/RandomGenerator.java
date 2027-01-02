// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.random;

import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import petrel.Chances;

/** Anything that gives numbers by chance. All of them come from `nextLong`, if a class has nothing better. */
public interface RandomGenerator {
    static RandomGenerator getDefault() { return new java.util.SplittableRandom(); }

    static RandomGenerator of(String name) {
        switch (java.util.Objects.requireNonNull(name)) {
            case "Random": return new java.util.Random();
            case "SecureRandom": return new java.security.SecureRandom();
            case "SplittableRandom": return new java.util.SplittableRandom();
            default: throw new IllegalArgumentException("No implementation of the random number generator algorithm \"" + name + "\" is available");
        }
    }

    long nextLong();
    default boolean isDeprecated() { return false; }
    default int nextInt() { return (int) (nextLong() >>> 32); }
    default boolean nextBoolean() { return nextInt() < 0; }
    default float nextFloat() { return (nextInt() >>> 8) * 0x1.0p-24f; }
    default double nextDouble() { return (nextLong() >>> 11) * 0x1.0p-53; }

    default void nextBytes(byte[] out) {
        for (int i = 0; i < out.length; ) {
            long value = nextLong();
            for (int k = 0; k < 8 && i < out.length; k++, value >>>= 8) out[i++] = (byte) value;
        }
    }

    default int nextInt(int end) { Chances.limit(end > 0); return Chances.between(this, 0, end); }
    default int nextInt(int start, int end) { Chances.order(start < end); return Chances.between(this, start, end); }
    default long nextLong(long end) { Chances.limit(end > 0); return Chances.between(this, 0, end); }
    default long nextLong(long start, long end) { Chances.order(start < end); return Chances.between(this, start, end); }
    default float nextFloat(float end) { Chances.finite(end > 0 && end < Float.POSITIVE_INFINITY); return Chances.between(this, 0, end); }
    default float nextFloat(float start, float end) { Chances.order(start < end && end - start < Float.POSITIVE_INFINITY); return Chances.between(this, start, end); }
    default double nextDouble(double end) { Chances.finite(end > 0 && end < Double.POSITIVE_INFINITY); return Chances.between(this, 0, end); }
    default double nextDouble(double start, double end) { Chances.order(start < end && end - start < Double.POSITIVE_INFINITY); return Chances.between(this, start, end); }

    default double nextGaussian() {
        while (true) {
            double a = 2 * nextDouble() - 1, b = 2 * nextDouble() - 1, size = a * a + b * b;
            if (size < 1 && size != 0) return a * Math.sqrt(-2 * Math.log(size) / size);
        }
    }

    default double nextGaussian(double mean, double spread) {
        if (spread < 0) throw new IllegalArgumentException("standard deviation must be non-negative");
        return mean + spread * nextGaussian();
    }

    default double nextExponential() { return -Math.log(1 - nextDouble()); }
    default IntStream ints() { return Chances.ints(this, Long.MAX_VALUE); }
    default IntStream ints(long count) { return Chances.ints(this, count); }
    default IntStream ints(int start, int end) { return Chances.ints(this, Long.MAX_VALUE, start, end); }
    default IntStream ints(long count, int start, int end) { return Chances.ints(this, count, start, end); }
    default LongStream longs() { return Chances.longs(this, Long.MAX_VALUE); }
    default LongStream longs(long count) { return Chances.longs(this, count); }
    default LongStream longs(long start, long end) { return Chances.longs(this, Long.MAX_VALUE, start, end); }
    default LongStream longs(long count, long start, long end) { return Chances.longs(this, count, start, end); }
    default DoubleStream doubles() { return Chances.doubles(this, Long.MAX_VALUE); }
    default DoubleStream doubles(long count) { return Chances.doubles(this, count); }
    default DoubleStream doubles(double start, double end) { return Chances.doubles(this, Long.MAX_VALUE, start, end); }
    default DoubleStream doubles(long count, double start, double end) { return Chances.doubles(this, count, start, end); }
}
