// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class BufferedOutputStream extends FilterOutputStream {
    protected byte[] buf;
    protected int count;

    public BufferedOutputStream(OutputStream out) {
        this(out, 8192);
    }

    public BufferedOutputStream(OutputStream out, int size) {
        super(out);
        if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0");
        buf = new byte[size];
    }

    private void empty() throws IOException {
        if (count > 0) out.write(buf, 0, count);
        count = 0;
    }

    public void write(int value) throws IOException {
        if (count == buf.length) empty();
        buf[count++] = (byte) value;
    }

    public void write(byte[] bytes, int start, int length) throws IOException {
        if (length > buf.length - count) empty();
        if (length >= buf.length) {
            out.write(bytes, start, length);
        } else {
            System.arraycopy(bytes, start, buf, count, length);
            count += length;
        }
    }

    public void flush() throws IOException {
        empty();
        out.flush();
    }
}
