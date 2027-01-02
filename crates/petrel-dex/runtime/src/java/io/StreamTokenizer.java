// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.util.Objects;

/** Cuts a text into words, numbers, texts in quotes and single signs. */
public class StreamTokenizer {
    public static final int TT_EOF = -1, TT_EOL = '\n', TT_NUMBER = -2, TT_WORD = -3;
    private static final int NOTHING = -4;
    private static final int SPACE = 1, DIGIT = 2, LETTER = 4, QUOTE = 8, REMARK = 16;

    public int ttype = NOTHING;
    public String sval;
    public double nval;

    private final byte[] kinds = new byte[256];
    private final Reader in;
    private int line = 1, ahead = NOTHING;
    private boolean back, lineEnds, small, slashes, stars;

    public StreamTokenizer(Reader in) {
        this.in = Objects.requireNonNull(in);
        wordChars('a', 'z');
        wordChars('A', 'Z');
        wordChars(160, 255);
        whitespaceChars(0, ' ');
        commentChar('/');
        quoteChar('"');
        quoteChar('\'');
        parseNumbers();
    }

    @Deprecated public StreamTokenizer(InputStream in) { this(new InputStreamReader(in, java.nio.charset.StandardCharsets.ISO_8859_1)); }

    private void set(int from, int to, int kind) { for (int i = Math.max(0, from); i <= Math.min(255, to); i++) kinds[i] = (byte) kind; }
    public void resetSyntax() { set(0, 255, 0); }
    public void wordChars(int from, int to) { for (int i = Math.max(0, from); i <= Math.min(255, to); i++) kinds[i] |= LETTER; }
    public void whitespaceChars(int from, int to) { set(from, to, SPACE); }
    public void ordinaryChars(int from, int to) { set(from, to, 0); }
    public void ordinaryChar(int c) { set(c, c, 0); }
    public void commentChar(int c) { set(c, c, REMARK); }
    public void quoteChar(int c) { set(c, c, QUOTE); }
    public void eolIsSignificant(boolean is) { lineEnds = is; }
    public void slashStarComments(boolean are) { stars = are; }
    public void slashSlashComments(boolean are) { slashes = are; }
    public void lowerCaseMode(boolean on) { small = on; }
    public void pushBack() { if (ttype != NOTHING) back = true; }
    public int lineno() { return line; }

    public void parseNumbers() {
        for (int i = '0'; i <= '9'; i++) kinds[i] |= DIGIT;
        kinds['.'] |= DIGIT;
        kinds['-'] |= DIGIT;
    }

    private int kind(int c) { return c < 0 ? 0 : c < 256 ? kinds[c] : LETTER; }

    private int read() throws IOException {
        int c = ahead == NOTHING ? in.read() : ahead;
        ahead = NOTHING;
        return c;
    }

    /** Counts a line that has just ended, and says whether that is a word of its own. */
    private boolean ended(int c) throws IOException {
        line++;
        if (c == '\r') {
            int next = read();
            if (next != '\n') ahead = next;
        }
        return lineEnds;
    }

    public int nextToken() throws IOException {
        if (back) {
            back = false;
            return ttype;
        }
        sval = null;
        for (;;) {
            int c = read();
            if (c < 0) return ttype = TT_EOF;
            int kind = kind(c);
            if ((kind & SPACE) != 0) {
                if ((c == '\n' || c == '\r') && ended(c)) return ttype = TT_EOL;
            } else if ((kind & DIGIT) != 0) {
                return number(c);
            } else if ((kind & LETTER) != 0) {
                StringBuilder word = new StringBuilder();
                for (; (kind(c) & (LETTER | DIGIT)) != 0; c = read()) word.append((char) c);
                ahead = c;
                sval = small ? word.toString().toLowerCase() : word.toString();
                return ttype = TT_WORD;
            } else if ((kind & QUOTE) != 0) {
                return quoted(c);
            } else if (c == '/' && (slashes || stars)) {
                int next = read();
                if (next == '*' && stars) {
                    remark();
                } else if (next == '/' && slashes) {
                    toLineEnd();
                } else {
                    ahead = next;
                    if ((kind & REMARK) == 0) return ttype = '/';
                    toLineEnd();
                }
            } else if ((kind & REMARK) != 0) {
                toLineEnd();
            } else {
                return ttype = c;
            }
        }
    }

    private void toLineEnd() throws IOException {
        int c = read();
        while (c >= 0 && c != '\n' && c != '\r') c = read();
        ahead = c;
    }

    private void remark() throws IOException {
        for (int last = 0, c = read(); c >= 0; last = c, c = read()) {
            if (last == '*' && c == '/') return;
            if (c == '\n' || c == '\r') ended(c);
        }
    }

    private int number(int c) throws IOException {
        boolean below = c == '-';
        if (below) {
            c = read();
            if (c != '.' && (c < '0' || c > '9')) {
                ahead = c;
                return ttype = '-';
            }
        }
        double value = 0, part = 1;
        boolean point = false;
        for (;; c = read()) {
            if (c == '.' && !point) {
                point = true;
            } else if (c >= '0' && c <= '9') {
                value = value * 10 + c - '0';
                if (point) part *= 10;
            } else {
                break;
            }
        }
        ahead = c;
        value /= part;
        nval = below ? -value : value;
        return ttype = TT_NUMBER;
    }

    private int quoted(int quote) throws IOException {
        StringBuilder text = new StringBuilder();
        int c = read();
        while (c >= 0 && c != quote && c != '\n' && c != '\r') {
            int next = -2;
            if (c == '\\') {
                c = read();
                if (c >= '0' && c <= '7') {
                    int value = 0, most = c <= '3' ? 3 : 2;
                    for (int i = 0; i < most && c >= '0' && c <= '7'; i++, c = read()) value = value * 8 + c - '0';
                    next = c;
                    c = value;
                } else {
                    int at = "abfnrtv".indexOf(c);
                    if (at >= 0) c = "\7\b\f\n\r\t\13".charAt(at);
                }
            }
            text.append((char) c);
            c = next == -2 ? read() : next;
        }
        if (c != quote) ahead = c;
        sval = text.toString();
        return ttype = quote;
    }

    public String toString() {
        String word;
        if (ttype == TT_EOF) word = "EOF";
        else if (ttype == TT_EOL) word = "EOL";
        else if (ttype == TT_WORD) word = sval;
        else if (ttype == TT_NUMBER) word = "n=" + nval;
        else if (ttype == NOTHING) word = "NOTHING";
        else word = (kind(ttype) & QUOTE) != 0 ? sval : "'" + (char) ttype + "'";
        return "Token[" + word + "], line " + line;
    }
}
