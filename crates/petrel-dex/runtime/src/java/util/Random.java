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

    public java.util.stream.IntStream ints(long count, int start, int end) {
        int[] out = new int[(int) count];
        for (int i = 0; i < out.length; i++) out[i] = nextInt(start, end);
        return java.util.stream.IntStream.of(out);
    }
}
