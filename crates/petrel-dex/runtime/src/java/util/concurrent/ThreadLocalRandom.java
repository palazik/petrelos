// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/** All threads share one, as they take turns anyway. */
public final class ThreadLocalRandom extends java.util.Random {
    private static final ThreadLocalRandom ONE = new ThreadLocalRandom();
    private boolean ready;

    private ThreadLocalRandom() { ready = true; }

    public static ThreadLocalRandom current() { return ONE; }
    /** Only its own constructor may. */
    public void setSeed(long seed) { if (ready) throw new UnsupportedOperationException(); super.setSeed(seed); }
    protected synchronized int next(int bits) { return super.next(bits); }
    public int nextInt(int end) { return super.nextInt(end); }
    public int nextInt(int start, int end) { return super.nextInt(start, end); }
    public long nextLong(long end) { return super.nextLong(end); }
    public long nextLong(long start, long end) { return super.nextLong(start, end); }
    public float nextFloat(float end) { return super.nextFloat(end); }
    public float nextFloat(float start, float end) { return super.nextFloat(start, end); }
    public double nextDouble(double end) { return super.nextDouble(end); }
    public double nextDouble(double start, double end) { return super.nextDouble(start, end); }
}
