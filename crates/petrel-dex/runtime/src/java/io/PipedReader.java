// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PipedReader extends Reader {
    private final PipedInputStream bytes;

    public PipedReader() { this(1024); }
    public PipedReader(int size) { bytes = new PipedInputStream(size * 2); }
    public PipedReader(PipedWriter other) throws IOException { this(other, 1024); }

    public PipedReader(PipedWriter other, int size) throws IOException {
        this(size);
        connect(other);
    }

    PipedInputStream bytes() { return bytes; }
    public void connect(PipedWriter other) throws IOException { other.connect(this); }

    public synchronized int read() throws IOException {
        int high = bytes.read();
        return high < 0 ? -1 : high << 8 | bytes.read();
    }

    public synchronized int read(char[] out, int at, int length) throws IOException {
        java.util.Objects.checkFromIndexSize(at, length, out.length);
        if (length == 0) return 0;
        int c = read(), done = 0;
        if (c < 0) return -1;
        out[at] = (char) c;
        while (++done < length && bytes.available() > 1) out[at + done] = (char) read();
        return done;
    }

    public synchronized boolean ready() { return bytes.available() > 1; }
    public void close() { bytes.close(); }
}
