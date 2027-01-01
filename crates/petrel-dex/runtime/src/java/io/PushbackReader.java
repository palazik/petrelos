// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PushbackReader extends FilterReader {
    private final StringBuilder back = new StringBuilder();

    public PushbackReader(Reader in) {
        super(in);
    }

    public PushbackReader(Reader in, int size) {
        super(in);
    }

    public int read() throws IOException {
        int last = back.length() - 1;
        if (last < 0) return super.read();
        char c = back.charAt(last);
        back.setLength(last);
        return c;
    }

    public int read(char[] out, int start, int count) throws IOException {
        if (back.length() == 0) return super.read(out, start, count);
        if (count == 0) return 0;
        out[start] = (char) read();
        return 1;
    }

    public void unread(int c) { back.append((char) c); }
    public void unread(char[] text, int start, int count) { for (int i = count - 1; i >= 0; i--) unread(text[start + i]); }
    public void unread(char[] text) { unread(text, 0, text.length); }
}
