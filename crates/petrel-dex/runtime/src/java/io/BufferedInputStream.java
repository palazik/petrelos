// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class BufferedInputStream extends FilterInputStream {
    protected byte[] buf;
    protected int count, pos;
    protected int markpos = -1, marklimit;

    public BufferedInputStream(InputStream in) {
        this(in, 8192);
    }

    public BufferedInputStream(InputStream in, int size) {
        super(in);
        if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0");
        buf = new byte[size];
    }

    private InputStream open() throws IOException {
        if (in == null) throw new IOException("Stream closed");
        return in;
    }

    private boolean fill() throws IOException {
        open();
        if (markpos >= 0 && pos - markpos > marklimit) markpos = -1;
        int keep = markpos < 0 ? 0 : count - markpos;
        if (markpos < 0) {
            pos = count = 0;
        } else {
            System.arraycopy(buf, markpos, buf, 0, keep);
            pos -= markpos;
            markpos = 0;
            count = keep;
            if (count == buf.length) buf = java.util.Arrays.copyOf(buf, buf.length * 2);
        }
        int n = in.read(buf, count, buf.length - count);
        if (n > 0) count += n;
        return n > 0;
    }

    public int read() throws IOException {
        if (pos >= count && !fill()) return -1;
        return buf[pos++] & 255;
    }

    public int read(byte[] out, int start, int length) throws IOException {
        petrel.Files.check(out.length, start, length);
        if (length == 0) return 0;
        if (pos >= count) {
            if (length >= buf.length && markpos < 0) return open().read(out, start, length);
            if (!fill()) return -1;
        }
        int n = Math.min(length, count - pos);
        System.arraycopy(buf, pos, out, start, n);
        pos += n;
        return n;
    }

    public long skip(long length) throws IOException {
        if (pos >= count && markpos < 0) return open().skip(length);
        if (pos >= count && !fill()) return 0;
        int n = (int) Math.max(0, Math.min(length, count - pos));
        pos += n;
        return n;
    }

    public int available() throws IOException { return count - pos + open().available(); }
    public boolean markSupported() { return true; }

    public void mark(int limit) {
        marklimit = limit;
        markpos = pos;
    }

    public void reset() throws IOException {
        if (markpos < 0) throw new IOException("Resetting to invalid mark");
        pos = markpos;
    }

    public void close() throws IOException {
        if (in != null) in.close();
        in = null;
    }
}
