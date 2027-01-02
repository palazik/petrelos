// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

/** Reads what another thread writes into its other end. */
public class PipedInputStream extends InputStream {
    protected static final int PIPE_SIZE = 1024;
    private final byte[] ring;
    private int from, count;
    private boolean joined, ended, closed;

    public PipedInputStream() { this(PIPE_SIZE); }

    public PipedInputStream(int size) {
        if (size <= 0) throw new IllegalArgumentException("Pipe Size <= 0");
        ring = new byte[size];
    }

    public PipedInputStream(PipedOutputStream other) throws IOException { this(other, PIPE_SIZE); }

    public PipedInputStream(PipedOutputStream other, int size) throws IOException {
        this(size);
        connect(other);
    }

    public void connect(PipedOutputStream other) throws IOException { other.connect(this); }

    synchronized void join() throws IOException {
        if (joined) throw new IOException("Already connected");
        joined = true;
    }

    private void pause() throws IOException {
        try {
            wait(1000);
        } catch (InterruptedException e) {
            throw new InterruptedIOException();
        }
    }

    synchronized void put(byte[] data, int at, int length) throws IOException {
        while (length > 0) {
            if (closed || ended) throw new IOException("Pipe closed");
            if (count == ring.length) {
                pause();
                continue;
            }
            int to = (from + count) % ring.length, part = Math.min(length, Math.min(ring.length - count, ring.length - to));
            System.arraycopy(data, at, ring, to, part);
            at += part;
            length -= part;
            count += part;
            notifyAll();
        }
    }

    synchronized void end() {
        ended = true;
        notifyAll();
    }

    private boolean ready() throws IOException {
        if (!joined) throw new IOException("Pipe not connected");
        if (closed) throw new IOException("Pipe closed");
        while (count == 0) {
            if (ended) return false;
            pause();
            if (closed) throw new IOException("Pipe closed");
        }
        return true;
    }

    public synchronized int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    public synchronized int read(byte[] out, int at, int length) throws IOException {
        java.util.Objects.checkFromIndexSize(at, length, out.length);
        if (length == 0) return 0;
        if (!ready()) return -1;
        int done = 0;
        while (count > 0 && done < length) {
            int part = Math.min(length - done, Math.min(count, ring.length - from));
            System.arraycopy(ring, from, out, at + done, part);
            from = (from + part) % ring.length;
            count -= part;
            done += part;
        }
        notifyAll();
        return done;
    }

    public synchronized int available() { return count; }

    public synchronized void close() {
        closed = true;
        count = 0;
        notifyAll();
    }
}
