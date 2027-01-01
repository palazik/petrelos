// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import petrel.Peer;
import petrel.Zip;

public class Inflater {
    private final boolean bare;
    private final Adler32 sum = new Adler32();
    private final int[] state = new int[2];
    private Peer zip;
    private byte[] in = new byte[0];
    private int from, left;
    private long taken, given;
    private boolean done;

    public Inflater() { this(false); }

    public Inflater(boolean bare) {
        this.bare = bare;
        zip = Zip.opens(bare);
    }

    public void setInput(byte[] bytes) { setInput(bytes, 0, bytes.length); }

    public synchronized void setInput(byte[] bytes, int start, int count) {
        petrel.Files.check(bytes.length, start, count);
        in = bytes;
        from = start;
        left = count;
    }

    public void setDictionary(byte[] bytes) { throw new UnsupportedOperationException("Packed data with a dictionary is not supported"); }
    public void setDictionary(byte[] bytes, int start, int count) { setDictionary(bytes); }
    public boolean needsDictionary() { return false; }
    public synchronized boolean needsInput() { return left <= 0 && !done; }
    public synchronized boolean finished() { return done; }
    public synchronized int getRemaining() { return left; }
    public synchronized int getAdler() { return (int) sum.getValue(); }
    public int getTotalIn() { return (int) taken; }
    public int getTotalOut() { return (int) given; }
    public long getBytesRead() { return taken; }
    public long getBytesWritten() { return given; }
    public int inflate(byte[] bytes) throws DataFormatException { return inflate(bytes, 0, bytes.length); }

    public synchronized int inflate(byte[] bytes, int start, int count) throws DataFormatException {
        petrel.Files.check(bytes.length, start, count);
        if (zip == null) throw new NullPointerException("Inflater has been closed");
        if (done || count == 0) return 0;
        int out = Zip.work(zip, in, from, left, bytes, start, count, 0, state);
        from += state[0];
        left -= state[0];
        taken += state[0];
        given += out;
        if (!bare) sum.update(bytes, start, out);
        if (state[1] == 2) throw new DataFormatException("invalid compressed data");
        done = state[1] == 1;
        return out;
    }

    public synchronized void reset() {
        zip = Zip.opens(bare);
        from = left = 0;
        taken = given = 0;
        sum.reset();
        done = false;
    }

    public synchronized void end() { zip = null; }
}
