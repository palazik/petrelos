// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** A text of which a part is replaced by other letters. */
public class AlteredCharSequence implements CharSequence, GetChars {
    private final CharSequence source;
    private char[] letters;
    private int start, end;

    private static final class Styled extends AlteredCharSequence implements Spanned {
        private final Spanned spans;

        Styled(CharSequence source, char[] letters, int start, int end) {
            super(source, letters, start, end);
            spans = (Spanned) source;
        }

        public <T> T[] getSpans(int start, int end, Class<T> type) { return spans.getSpans(start, end, type); }
        public int getSpanStart(Object tag) { return spans.getSpanStart(tag); }
        public int getSpanEnd(Object tag) { return spans.getSpanEnd(tag); }
        public int getSpanFlags(Object tag) { return spans.getSpanFlags(tag); }
        public int nextSpanTransition(int start, int limit, Class type) { return spans.nextSpanTransition(start, limit, type); }
    }

    private AlteredCharSequence(CharSequence source, char[] letters, int start, int end) {
        this.source = source;
        this.letters = letters;
        this.start = start;
        this.end = end;
    }

    public static AlteredCharSequence make(CharSequence source, char[] letters, int start, int end) {
        return source instanceof Spanned ? new Styled(source, letters, start, end) : new AlteredCharSequence(source, letters, start, end);
    }

    public char charAt(int at) { return at >= start && at < end ? letters[at - start] : source.charAt(at); }
    public int length() { return source.length(); }

    public CharSequence subSequence(int from, int to) { return make(source.subSequence(from, to), letters, start - from, end - from); }

    public void getChars(int from, int to, char[] out, int at) {
        TextUtils.getChars(source, from, to, out, at);
        int a = Math.max(start, from), b = Math.min(end, to);
        if (b > a) System.arraycopy(letters, a - start, out, a - from + at, b - a);
    }

    public String toString() {
        char[] out = new char[length()];
        getChars(0, out.length, out, 0);
        return new String(out);
    }
}
