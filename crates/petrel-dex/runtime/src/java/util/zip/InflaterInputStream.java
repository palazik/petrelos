// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

public class InflaterInputStream extends FilterInputStream {
    protected Inflater inf;
    protected byte[] buf;
    protected int len;
    private boolean ended;

    public InflaterInputStream(InputStream in) { this(in, new Inflater(), 512); }
    public InflaterInputStream(InputStream in, Inflater inflater) { this(in, inflater, 512); }

    public InflaterInputStream(InputStream in, Inflater inflater, int size) {
        super(in);
        if (size <= 0) throw new IllegalArgumentException("buffer size <= 0");
        inf = inflater;
        buf = new byte[Math.max(size, 8192)];
    }

    protected void fill() throws IOException {
        len = in.read(buf, 0, buf.length);
        if (len < 0) throw new java.io.EOFException("Unexpected end of ZLIB input stream");
        inf.setInput(buf, 0, len);
    }

    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    public int read(byte[] out, int start, int count) throws IOException {
        if (count == 0) return 0;
        if (ended) return -1;
        try {
            while (true) {
                int n = inf.inflate(out, start, count);
                if (n > 0) return n;
                if (inf.finished()) {
                    ended = true;
                    return -1;
                }
                if (inf.needsInput()) fill();
            }
        } catch (DataFormatException e) {
            throw new ZipException(e.getMessage());
        }
    }

    public long skip(long count) throws IOException {
        byte[] some = new byte[(int) Math.min(4096, Math.max(0, count))];
        long done = 0;
        while (done < count) {
            int n = read(some, 0, (int) Math.min(some.length, count - done));
            if (n < 0) break;
            done += n;
        }
        return done;
    }

    public boolean markSupported() { return false; }
    public int available() { return ended ? 0 : 1; }
}
