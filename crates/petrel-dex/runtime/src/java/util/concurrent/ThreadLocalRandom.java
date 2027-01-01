// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ThreadLocalRandom extends java.util.Random {
    private static final ThreadLocalRandom ONE = new ThreadLocalRandom();

    private ThreadLocalRandom() {}

    public static ThreadLocalRandom current() { return ONE; }
    public double nextDouble(double end) { return nextDouble() * end; }
    public double nextDouble(double start, double end) { return start + nextDouble() * (end - start); }
    public long nextLong(long end) { return nextLong(0, end); }

    public long nextLong(long start, long end) {
        if (start >= end) throw new IllegalArgumentException("bound must be greater than origin");
        long size = end - start;
        if (size > 0) return start + Long.remainderUnsigned(nextLong(), size);
        for (;;) {
            long value = nextLong();
            if (value >= start && value < end) return value;
        }
    }
}
