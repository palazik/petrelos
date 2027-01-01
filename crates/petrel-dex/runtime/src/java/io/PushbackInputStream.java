// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PushbackInputStream extends FilterInputStream {
    protected byte[] buf;
    protected int pos;

    public PushbackInputStream(InputStream in) {
        this(in, 1);
    }

    public PushbackInputStream(InputStream in, int size) {
        super(in);
        buf = new byte[size];
        pos = size;
    }

    public int read() throws IOException { return pos < buf.length ? buf[pos++] & 255 : super.read(); }

    public int read(byte[] out, int start, int count) throws IOException {
        if (pos == buf.length) return super.read(out, start, count);
        int n = Math.min(count, buf.length - pos);
        System.arraycopy(buf, pos, out, start, n);
        pos += n;
        return n;
    }

    public void unread(int value) throws IOException {
        if (pos == 0) throw new IOException("Push back buffer is full");
        buf[--pos] = (byte) value;
    }

    public void unread(byte[] bytes, int start, int count) throws IOException {
        if (count > pos) throw new IOException("Push back buffer is full");
        pos -= count;
        System.arraycopy(bytes, start, buf, pos, count);
    }

    public void unread(byte[] bytes) throws IOException { unread(bytes, 0, bytes.length); }
    public int available() throws IOException { return buf.length - pos + super.available(); }
    public boolean markSupported() { return false; }
}
