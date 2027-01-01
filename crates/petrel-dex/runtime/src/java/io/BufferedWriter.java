// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class BufferedWriter extends Writer {
    private final Writer out;
    private final StringBuilder text = new StringBuilder();
    private boolean closed;

    public BufferedWriter(Writer out) {
        this.out = java.util.Objects.requireNonNull(out);
    }

    public BufferedWriter(Writer out, int size) {
        this(out);
    }

    private void added() throws IOException {
        if (closed) throw new IOException("Stream closed");
        if (text.length() >= 8192) empty();
    }

    private void empty() throws IOException {
        if (text.length() > 0) out.write(text.toString());
        text.setLength(0);
    }

    public void write(int c) throws IOException {
        text.append((char) c);
        added();
    }

    public void write(char[] part, int start, int count) throws IOException {
        text.append(part, start, count);
        added();
    }

    public void write(String part, int start, int count) throws IOException {
        text.append(part, start, start + count);
        added();
    }

    public void newLine() throws IOException { write('\n'); }

    public void flush() throws IOException {
        empty();
        out.flush();
    }

    public void close() throws IOException {
        if (closed) return;
        empty();
        closed = true;
        out.close();
    }
}
