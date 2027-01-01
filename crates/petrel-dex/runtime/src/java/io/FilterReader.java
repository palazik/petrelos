// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class FilterReader extends Reader {
    protected Reader in;

    protected FilterReader(Reader in) {
        this.in = in;
    }

    public int read() throws IOException { return in.read(); }
    public int read(char[] out, int start, int count) throws IOException { return in.read(out, start, count); }
    public boolean ready() throws IOException { return in.ready(); }
    public void close() throws IOException { in.close(); }
}
