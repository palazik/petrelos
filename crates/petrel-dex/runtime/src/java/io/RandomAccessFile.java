// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class RandomAccessFile implements DataOutput, DataInput, Closeable {
    private final File file;
    private final boolean writable;
    private long at;
    private boolean closed;

    public RandomAccessFile(String path, String mode) throws FileNotFoundException {
        this(new File(path), mode);
    }

    public RandomAccessFile(File file, String mode) throws FileNotFoundException {
        this.file = file;
        writable = mode.startsWith("rw");
        if (writable) petrel.Files.create(file.getPath(), true);
        else petrel.Files.open(file.getPath());
    }

    private String path() throws IOException {
        if (closed) throw new IOException("Stream Closed");
        return file.getPath();
    }

    public int read(byte[] out, int start, int count) throws IOException {
        int n = petrel.Files.read(path(), at, out, start, count);
        if (n > 0) at += n;
        return n;
    }

    public int read(byte[] out) throws IOException { return read(out, 0, out.length); }

    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    public void write(byte[] bytes, int start, int count) throws IOException {
        if (!writable) throw new IOException("write failed: EBADF (Bad file descriptor)");
        petrel.Files.write(path(), at, bytes, start, count);
        at += count;
    }

    public void write(byte[] bytes) throws IOException { write(bytes, 0, bytes.length); }
    public void write(int value) throws IOException { write(new byte[] {(byte) value}); }
    public long getFilePointer() { return at; }
    public void seek(long place) throws IOException { at = place; }
    public long length() throws IOException { return Math.max(0, petrel.Files.length(path())); }
    public void setLength(long length) throws IOException { petrel.Files.cut(path(), length); }
    public void close() { closed = true; }
    public final FileDescriptor getFD() { return new FileDescriptor(file.getPath(), false); }
    public java.nio.channels.FileChannel getChannel() { return petrel.Channel.of(file.getPath(), at, true, writable); }

    public int skipBytes(int count) throws IOException {
        long before = at;
        at = Math.max(at, Math.min(at + count, length()));
        return (int) (at - before);
    }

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

    public final void writeBoolean(boolean value) throws IOException { write(value ? 1 : 0); }
    public final void writeByte(int value) throws IOException { write(value); }

    public final void writeShort(int value) throws IOException {
        write(new byte[] {(byte) (value >> 8), (byte) value});
    }

    public final void writeChar(int value) throws IOException { writeShort(value); }

    public final void writeInt(int value) throws IOException {
        write(new byte[] {(byte) (value >> 24), (byte) (value >> 16), (byte) (value >> 8), (byte) value});
    }

    public final void writeLong(long value) throws IOException {
        writeInt((int) (value >> 32));
        writeInt((int) value);
    }

    public final void writeFloat(float value) throws IOException { writeInt(Float.floatToIntBits(value)); }
    public final void writeDouble(double value) throws IOException { writeLong(Double.doubleToLongBits(value)); }

    public final void writeBytes(String text) throws IOException {
        for (int i = 0; i < text.length(); i++) write(text.charAt(i));
    }

    public final void writeChars(String text) throws IOException {
        for (int i = 0; i < text.length(); i++) writeShort(text.charAt(i));
    }

    public final void writeUTF(String text) throws IOException {
        byte[] bytes = petrel.Files.toJavaBytes(text);
        if (bytes.length > 65535) throw new UTFDataFormatException("encoded string too long");
        writeShort(bytes.length);
        write(bytes);
    }
}
