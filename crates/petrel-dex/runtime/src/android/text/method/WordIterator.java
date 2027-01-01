// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Selection;
import java.util.Locale;

/** Where words begin and end. Chinese and Japanese letters are words by themselves. */
public class WordIterator implements Selection.PositionIterator {
    private CharSequence text = "";

    public WordIterator() {}
    public WordIterator(Locale locale) {}
    public void setCharSequence(CharSequence text, int start, int end) { this.text = text; }

    private static boolean letter(int c) { return Character.isLetterOrDigit(c) || c == '_' || c >= 0 && Character.getType(c) == Character.NON_SPACING_MARK; }
    private static boolean alone(int c) { return c >= 0x3040 && c <= 0x30ff || c >= 0x3400 && c <= 0x9fff || c >= 0xf900 && c <= 0xfaff || c >= 0x20000 && c <= 0x3ffff; }
    private int on(int at) { return at >= 0 && at < text.length() ? Character.codePointAt(text, at) : -1; }
    private int before(int at) { return at > 0 && at <= text.length() ? Character.codePointBefore(text, at) : -1; }

    private void check(int at) {
        if (at < 0 || at > text.length()) throw new IllegalArgumentException("Invalid offset: " + at + ". Valid range is [0, " + text.length() + "]");
    }

    public boolean isBoundary(int at) {
        check(at);
        if (at == 0 || at == text.length()) return true;
        if (Character.isLowSurrogate(text.charAt(at)) && Character.isHighSurrogate(text.charAt(at - 1))) return false;
        int a = before(at), b = on(at);
        if (Character.isWhitespace(a) && Character.isWhitespace(b)) return a == '\n' || b == '\n';
        if (letter(a) && letter(b)) return alone(a) || alone(b);
        // An apostrophe or a point between two letters belongs to the word.
        if (letter(a) && joins(b) && letter(on(at + 1)) && !alone(a)) return false;
        return !(joins(a) && letter(b) && at > 1 && letter(before(at - 1)) && !alone(b));
    }

    private static boolean joins(int c) { return c == '\'' || c == '\u2019' || c == '.' || c == '\u00b7'; }

    public int nextBoundary(int at) {
        check(at);
        for (int i = at + 1; i <= text.length(); i++) if (isBoundary(i)) return i;
        return DONE;
    }

    public int prevBoundary(int at) {
        check(at);
        for (int i = at - 1; i >= 0; i--) if (isBoundary(i)) return i;
        return DONE;
    }

    public int preceding(int at) {
        do at = prevBoundary(at);
        while (at != DONE && !letter(on(at)));
        return at;
    }

    public int following(int at) {
        do at = nextBoundary(at);
        while (at != DONE && !letter(before(at)));
        return at;
    }

    private int beginning(int at, boolean first) {
        check(at);
        if (letter(on(at))) return isBoundary(at) && (!first || !letter(before(at))) ? at : preceding(at);
        return letter(before(at)) ? preceding(at) : DONE;
    }

    private int end(int at, boolean last) {
        check(at);
        if (letter(before(at))) return isBoundary(at) && (!last || !letter(on(at))) ? at : following(at);
        return letter(on(at)) ? following(at) : DONE;
    }

    public int getBeginning(int at) { return beginning(at, false); }
    public int getEnd(int at) { return end(at, false); }
    public int getPrevWordBeginningOnTwoWordsBoundary(int at) { return beginning(at, true); }
    public int getNextWordEndOnTwoWordBoundary(int at) { return end(at, true); }

    public int getPunctuationBeginning(int at) {
        while (at != DONE && !(isOnPunctuation(at) && !isAfterPunctuation(at))) at = prevBoundary(at);
        return at;
    }

    public int getPunctuationEnd(int at) {
        while (at != DONE && !(!isOnPunctuation(at) && isAfterPunctuation(at))) at = nextBoundary(at);
        return at;
    }

    private static boolean sign(int c) {
        if (c < 0x80) return c > ' ' && c < 0x7f && !letter(c) && "$+<=>^`|~".indexOf(c) < 0;
        return "\u00a1\u00a7\u00ab\u00b6\u00b7\u00bb\u00bf".indexOf(c) >= 0 || c >= 0x2010 && c <= 0x2027 || c >= 0x2030 && c <= 0x205e
            || c >= 0x3001 && c <= 0x3003 || c >= 0x3008 && c <= 0x3011 || c >= 0xff01 && c <= 0xff0f || c >= 0xff1a && c <= 0xff20;
    }

    public boolean isAfterPunctuation(int at) { return sign(before(at)); }
    public boolean isOnPunctuation(int at) { return sign(on(at)); }
    public static boolean isMidWordPunctuation(Locale locale, int c) { return joins(c); }
}
