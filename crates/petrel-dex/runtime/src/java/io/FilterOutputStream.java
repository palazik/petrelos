// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FilterOutputStream extends OutputStream {
    protected OutputStream out;

    public FilterOutputStream(OutputStream out) {
        this.out = out;
    }

    public void write(int value) throws IOException { out.write(value); }
    public void write(byte[] bytes) throws IOException { write(bytes, 0, bytes.length); }
    public void flush() throws IOException { out.flush(); }

    public void close() throws IOException {
        flush();
        out.close();
    }
}
