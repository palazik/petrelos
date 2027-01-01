// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class DataOutputStream extends FilterOutputStream implements DataOutput {
    protected int written;

    public DataOutputStream(OutputStream out) {
        super(out);
    }

    public final int size() { return written; }

    public void write(int value) throws IOException {
        out.write(value);
        written++;
    }

    public void write(byte[] bytes, int start, int count) throws IOException {
        out.write(bytes, start, count);
        written += count;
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
