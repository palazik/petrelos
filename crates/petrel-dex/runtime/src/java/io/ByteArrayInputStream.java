// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class ByteArrayInputStream extends InputStream {
    protected byte[] buf;
    protected int pos, mark, count;

    public ByteArrayInputStream(byte[] bytes) {
        this(bytes, 0, bytes.length);
    }

    public ByteArrayInputStream(byte[] bytes, int start, int length) {
        buf = bytes;
        pos = mark = start;
        count = Math.min(start + length, bytes.length);
    }

    public int read() { return pos < count ? buf[pos++] & 255 : -1; }

    public int read(byte[] out, int start, int length) {
        petrel.Files.check(out.length, start, length);
        if (pos >= count) return length == 0 ? 0 : -1;
        int n = Math.min(length, count - pos);
        System.arraycopy(buf, pos, out, start, n);
        pos += n;
        return n;
    }

    public long skip(long length) {
        int n = (int) Math.max(0, Math.min(length, count - pos));
        pos += n;
        return n;
    }

    public int available() { return count - pos; }
    public boolean markSupported() { return true; }
    public void mark(int limit) { mark = pos; }
    public void reset() { pos = mark; }
}
