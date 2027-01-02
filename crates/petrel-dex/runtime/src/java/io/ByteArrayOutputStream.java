// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class ByteArrayOutputStream extends OutputStream {
    protected byte[] buf;
    protected int count;

    public ByteArrayOutputStream() {
        this(64);
    }

    public ByteArrayOutputStream(int size) {
        buf = new byte[size];
    }

    private void room(int more) {
        if (count + more > buf.length) buf = java.util.Arrays.copyOf(buf, Math.max(buf.length * 2, count + more));
    }

    public void write(int value) {
        room(1);
        buf[count++] = (byte) value;
    }

    public void write(byte[] bytes, int start, int length) {
        petrel.Files.check(bytes.length, start, length);
        room(length);
        System.arraycopy(bytes, start, buf, count, length);
        count += length;
    }

    public void writeTo(OutputStream out) throws IOException { out.write(buf, 0, count); }
    public void reset() { count = 0; }
    public int size() { return count; }
    public byte[] toByteArray() { return java.util.Arrays.copyOf(buf, count); }
    public String toString() { return new String(buf, 0, count); }
    public String toString(String charset) throws UnsupportedEncodingException { return new String(buf, 0, count, charset); }
    public void writeBytes(byte[] data) { write(data, 0, data.length); }
    public String toString(java.nio.charset.Charset charset) { return new String(toByteArray(), charset); }
}
