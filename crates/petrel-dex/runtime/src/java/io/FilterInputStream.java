// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FilterInputStream extends InputStream {
    protected volatile InputStream in;

    protected FilterInputStream(InputStream in) {
        this.in = in;
    }

    public int read() throws IOException { return in.read(); }
    public int read(byte[] out) throws IOException { return read(out, 0, out.length); }
    public int read(byte[] out, int start, int count) throws IOException { return in.read(out, start, count); }
    public long skip(long count) throws IOException { return in.skip(count); }
    public int available() throws IOException { return in.available(); }
    public void close() throws IOException { in.close(); }
    public void mark(int limit) { in.mark(limit); }
    public void reset() throws IOException { in.reset(); }
    public boolean markSupported() { return in.markSupported(); }
}
