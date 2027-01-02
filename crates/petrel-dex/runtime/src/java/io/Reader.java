// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class Reader implements Readable, Closeable {
    protected Object lock;

    protected Reader() {
        lock = this;
    }

    protected Reader(Object lock) {
        this.lock = lock;
    }

    public abstract int read(char[] out, int start, int count) throws IOException;
    public abstract void close() throws IOException;

    public int read() throws IOException {
        char[] one = new char[1];
        return read(one, 0, 1) < 0 ? -1 : one[0];
    }

    public int read(char[] out) throws IOException { return read(out, 0, out.length); }

    public int read(java.nio.CharBuffer out) throws IOException {
        char[] part = new char[out.remaining()];
        int n = read(part, 0, part.length);
        if (n > 0) out.put(part, 0, n);
        return n;
    }

    public long skip(long count) throws IOException {
        long done = 0;
        while (done < count && read() >= 0) done++;
        return done;
    }

    public boolean ready() throws IOException { return false; }
    public boolean markSupported() { return false; }
    public void mark(int limit) throws IOException { throw new IOException("mark() not supported"); }
    public void reset() throws IOException { throw new IOException("reset() not supported"); }

    public long transferTo(Writer out) throws IOException {
        char[] part = new char[4096];
        long sum = 0;
        for (int n; (n = read(part)) >= 0; sum += n) out.write(part, 0, n);
        return sum;
    }
    public static Reader nullReader() { return new StringReader(""); }
}
