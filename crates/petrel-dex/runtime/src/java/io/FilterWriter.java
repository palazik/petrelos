// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class FilterWriter extends Writer {
    protected Writer out;

    protected FilterWriter(Writer out) {
        this.out = out;
    }

    public void write(int c) throws IOException { out.write(c); }
    public void write(char[] text, int start, int count) throws IOException { out.write(text, start, count); }
    public void write(String text, int start, int count) throws IOException { out.write(text, start, count); }
    public void flush() throws IOException { out.flush(); }
    public void close() throws IOException { out.close(); }
}
