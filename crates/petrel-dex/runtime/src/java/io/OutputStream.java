// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class OutputStream implements Closeable, Flushable {
    public abstract void write(int value) throws IOException;

    public void write(byte[] bytes) throws IOException {
        write(bytes, 0, bytes.length);
    }

    public void write(byte[] bytes, int start, int count) throws IOException {
        petrel.Files.check(bytes.length, start, count);
        for (int i = 0; i < count; i++) write(bytes[start + i]);
    }

    public void flush() throws IOException {}
    public void close() throws IOException {}
    public static OutputStream nullOutputStream() { return new OutputStream() { public void write(int b) {} public void write(byte[] data, int at, int length) {} }; }
}
