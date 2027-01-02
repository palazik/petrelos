// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PipedOutputStream extends OutputStream {
    private PipedInputStream to;

    public PipedOutputStream() {}
    public PipedOutputStream(PipedInputStream to) throws IOException { connect(to); }

    public synchronized void connect(PipedInputStream to) throws IOException {
        if (to == null) throw new NullPointerException();
        if (this.to != null) throw new IOException("Already connected");
        to.join();
        this.to = to;
    }

    private PipedInputStream to() throws IOException {
        if (to == null) throw new IOException("Pipe not connected");
        return to;
    }

    public void write(int b) throws IOException { to().put(new byte[] {(byte) b}, 0, 1); }

    public void write(byte[] data, int at, int length) throws IOException {
        java.util.Objects.checkFromIndexSize(at, length, data.length);
        to().put(data, at, length);
    }

    public void flush() {}
    public void close() { if (to != null) to.end(); }
}
