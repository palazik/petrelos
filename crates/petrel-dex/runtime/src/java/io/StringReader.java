// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class StringReader extends Reader {
    private String text;
    private int at, mark;

    public StringReader(String text) {
        this.text = java.util.Objects.requireNonNull(text);
    }

    private void check() throws IOException {
        if (text == null) throw new IOException("Stream closed");
    }

    public int read() throws IOException {
        check();
        return at < text.length() ? text.charAt(at++) : -1;
    }

    public int read(char[] out, int start, int count) throws IOException {
        check();
        petrel.Files.check(out.length, start, count);
        if (count == 0) return 0;
        if (at >= text.length()) return -1;
        int n = Math.min(count, text.length() - at);
        text.getChars(at, at + n, out, start);
        at += n;
        return n;
    }

    public boolean ready() { return true; }
    public boolean markSupported() { return true; }
    public void mark(int limit) { mark = at; }
    public void reset() { at = mark; }
    public void close() { text = null; }
}
