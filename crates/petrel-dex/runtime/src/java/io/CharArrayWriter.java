// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.util.Arrays;

public class CharArrayWriter extends Writer {
    protected char[] buf;
    protected int count;

    public CharArrayWriter() { this(32); }

    public CharArrayWriter(int size) {
        if (size < 0) throw new IllegalArgumentException("Negative initial size: " + size);
        buf = new char[size];
    }

    private void room(int more) { if (count + more > buf.length) buf = Arrays.copyOf(buf, Math.max(buf.length * 2, count + more)); }

    public void write(int c) {
        room(1);
        buf[count++] = (char) c;
    }

    public void write(char[] from, int at, int length) {
        java.util.Objects.checkFromIndexSize(at, length, from.length);
        room(length);
        System.arraycopy(from, at, buf, count, length);
        count += length;
    }

    public void write(String text, int at, int length) {
        room(length);
        text.getChars(at, at + length, buf, count);
        count += length;
    }

    public void writeTo(Writer out) throws IOException { out.write(buf, 0, count); }
    public CharArrayWriter append(CharSequence text) { String s = String.valueOf(text); write(s, 0, s.length()); return this; }
    public CharArrayWriter append(CharSequence text, int from, int to) { return append((text == null ? "null" : text).subSequence(from, to)); }
    public CharArrayWriter append(char c) { write(c); return this; }
    public void reset() { count = 0; }
    public char[] toCharArray() { return Arrays.copyOf(buf, count); }
    public int size() { return count; }
    public String toString() { return new String(buf, 0, count); }
    public void flush() {}
    public void close() {}
}
