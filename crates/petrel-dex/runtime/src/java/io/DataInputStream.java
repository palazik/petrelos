// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class DataInputStream extends FilterInputStream implements DataInput {
    public DataInputStream(InputStream in) {
        super(in);
    }

    public final int read(byte[] out) throws IOException { return in.read(out, 0, out.length); }
    public final int read(byte[] out, int start, int count) throws IOException { return in.read(out, start, count); }
    public final int skipBytes(int count) throws IOException { return (int) in.skip(count); }

    public final void readFully(byte[] out) throws IOException {
        readFully(out, 0, out.length);
    }

    public final void readFully(byte[] out, int start, int count) throws IOException {
        for (int done = 0; done < count; ) {
            int n = read(out, start + done, count - done);
            if (n < 0) throw new EOFException();
            done += n;
        }
    }

    public final int readUnsignedByte() throws IOException {
        int value = read();
        if (value < 0) throw new EOFException();
        return value;
    }

    public final boolean readBoolean() throws IOException { return readUnsignedByte() != 0; }
    public final byte readByte() throws IOException { return (byte) readUnsignedByte(); }
    public final int readUnsignedShort() throws IOException { return readUnsignedByte() << 8 | readUnsignedByte(); }
    public final short readShort() throws IOException { return (short) readUnsignedShort(); }
    public final char readChar() throws IOException { return (char) readUnsignedShort(); }
    public final int readInt() throws IOException { return readUnsignedShort() << 16 | readUnsignedShort(); }
    public final long readLong() throws IOException { return (long) readInt() << 32 | readInt() & 0xffffffffL; }
    public final float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
    public final double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }

    public final String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        int value = read();
        if (value < 0) return null;
        for (; value >= 0 && value != '\n'; value = read()) if (value != '\r') line.append((char) value);
        return line.toString();
    }

    public final String readUTF() throws IOException {
        byte[] bytes = new byte[readUnsignedShort()];
        readFully(bytes);
        return petrel.Files.fromJavaBytes(bytes);
    }
    public static final String readUTF(DataInput in) throws IOException { return in.readUTF(); }
}
