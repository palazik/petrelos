// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class StringWriter extends Writer {
    private final StringBuffer text = new StringBuffer();

    public StringWriter() {}

    public StringWriter(int size) {}

    public void write(int c) { text.append((char) c); }
    public void write(char[] part, int start, int count) { text.append(part, start, count); }
    public void write(String part) { text.append(part); }
    public void write(String part, int start, int count) { text.append(part, start, start + count); }
    public void flush() {}
    public void close() throws IOException {}
    public StringBuffer getBuffer() { return text; }
    public String toString() { return text.toString(); }

    public StringWriter append(CharSequence part) {
        write(String.valueOf(part));
        return this;
    }

    public StringWriter append(CharSequence part, int start, int end) { return append(part.subSequence(start, end)); }

    public StringWriter append(char c) {
        write(c);
        return this;
    }
}
