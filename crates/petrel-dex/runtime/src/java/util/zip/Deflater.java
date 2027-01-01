// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import petrel.Peer;
import petrel.Zip;

public class Deflater {
    public static final int DEFLATED = 8, NO_COMPRESSION = 0, BEST_SPEED = 1, BEST_COMPRESSION = 9, DEFAULT_COMPRESSION = -1;
    public static final int FILTERED = 1, HUFFMAN_ONLY = 2, DEFAULT_STRATEGY = 0, NO_FLUSH = 0, SYNC_FLUSH = 2, FULL_FLUSH = 3;

    private final boolean bare;
    private final Adler32 sum = new Adler32();
    private final int[] state = new int[2];
    private Peer zip;
    private int level;
    private byte[] in = new byte[0];
    private int from, left;
    private long taken, given;
    private boolean ends, done;

    public Deflater() { this(DEFAULT_COMPRESSION, false); }
    public Deflater(int level) { this(level, false); }

    public Deflater(int level, boolean bare) {
        this.level = level;
        this.bare = bare;
    }

    public void setInput(byte[] bytes) { setInput(bytes, 0, bytes.length); }

    public synchronized void setInput(byte[] bytes, int start, int count) {
        petrel.Files.check(bytes.length, start, count);
        in = bytes;
        from = start;
        left = count;
    }

    public void setDictionary(byte[] bytes) { throw new UnsupportedOperationException("Packing with a dictionary is not supported"); }
    public void setDictionary(byte[] bytes, int start, int count) { setDictionary(bytes); }
    public void setStrategy(int strategy) {}

    /** Counts from the next time on that nothing was packed yet. */
    public synchronized void setLevel(int level) {
        if (level < -1 || level > 9) throw new IllegalArgumentException("invalid compression level");
        this.level = level;
    }

    public synchronized boolean needsInput() { return left <= 0; }
    public synchronized void finish() { ends = true; }
    public synchronized boolean finished() { return done; }
    public synchronized int getAdler() { return (int) sum.getValue(); }
    public int getTotalIn() { return (int) taken; }
    public int getTotalOut() { return (int) given; }
    public long getBytesRead() { return taken; }
    public long getBytesWritten() { return given; }
    public int deflate(byte[] bytes) { return deflate(bytes, 0, bytes.length, NO_FLUSH); }
    public int deflate(byte[] bytes, int start, int count) { return deflate(bytes, start, count, NO_FLUSH); }

    public synchronized int deflate(byte[] bytes, int start, int count, int flush) {
        petrel.Files.check(bytes.length, start, count);
        if (zip == null) zip = Zip.packs(bare, level);
        if (done || count == 0 || left == 0 && !ends && flush == NO_FLUSH) return 0;
        int out = Zip.work(zip, in, from, left, bytes, start, count, ends ? 2 : flush == NO_FLUSH ? 0 : 1, state);
        if (!bare) sum.update(in, from, state[0]);
        from += state[0];
        left -= state[0];
        taken += state[0];
        given += out;
        done = state[1] == 1;
        return out;
    }

    public synchronized void reset() {
        zip = null;
        from = left = 0;
        taken = given = 0;
        sum.reset();
        ends = done = false;
    }

    public synchronized void end() { zip = null; }
}
