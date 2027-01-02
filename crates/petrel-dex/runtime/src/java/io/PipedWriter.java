// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PipedWriter extends Writer {
    private final PipedOutputStream bytes = new PipedOutputStream();

    public PipedWriter() {}
    public PipedWriter(PipedReader to) throws IOException { connect(to); }
    public synchronized void connect(PipedReader to) throws IOException { bytes.connect(to.bytes()); }

    public void write(char[] text, int at, int length) throws IOException {
        java.util.Objects.checkFromIndexSize(at, length, text.length);
        byte[] out = new byte[length * 2];
        for (int i = 0; i < length; i++) {
            out[i * 2] = (byte) (text[at + i] >> 8);
            out[i * 2 + 1] = (byte) text[at + i];
        }
        bytes.write(out, 0, out.length);
    }

    public void flush() {}
    public void close() { bytes.close(); }
}
