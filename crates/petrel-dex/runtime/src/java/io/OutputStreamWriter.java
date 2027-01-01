// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.nio.charset.Charset;

public class OutputStreamWriter extends Writer {
    private final OutputStream out;
    private final Charset charset;
    private final StringBuilder text = new StringBuilder();
    private boolean closed, started;

    public OutputStreamWriter(OutputStream out) {
        this(out, Charset.defaultCharset());
    }

    public OutputStreamWriter(OutputStream out, String charset) throws UnsupportedEncodingException {
        this(out, Charset.named(charset));
    }

    public OutputStreamWriter(OutputStream out, Charset charset) {
        this.out = java.util.Objects.requireNonNull(out);
        this.charset = charset;
    }

    public OutputStreamWriter(OutputStream out, java.nio.charset.CharsetEncoder encoder) {
        this(out, encoder.charset());
    }

    public String getEncoding() { return charset.name(); }

    private void empty() throws IOException {
        // Half of a letter waits for its other half.
        int size = text.length();
        if (size > 0 && Character.isHighSurrogate(text.charAt(size - 1))) size--;
        if (size == 0) return;
        byte[] bytes = text.substring(0, size).getBytes(charset);
        int mark = started && charset.name().equals("UTF-16") ? 2 : 0;
        out.write(bytes, mark, bytes.length - mark);
        started = true;
        text.delete(0, size);
    }

    private void added() throws IOException {
        if (closed) throw new IOException("Stream closed");
        if (text.length() >= 4096) empty();
    }

    public void write(char[] part, int start, int count) throws IOException {
        text.append(part, start, count);
        added();
    }

    public void write(String part, int start, int count) throws IOException {
        text.append(part, start, start + count);
        added();
    }

    public void write(int c) throws IOException {
        text.append((char) c);
        added();
    }

    public void flush() throws IOException {
        empty();
        out.flush();
    }

    public void close() throws IOException {
        if (closed) return;
        flush();
        closed = true;
        out.close();
    }
}
