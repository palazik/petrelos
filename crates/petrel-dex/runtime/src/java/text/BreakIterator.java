// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Locale;

/** Finds places where a text can be taken apart: letters, words, lines or sentences. */
public class BreakIterator implements Cloneable {
    public static final int DONE = -1;

    private final int kind;
    private String text = "";
    private int at;

    private BreakIterator(int kind) {
        this.kind = kind;
    }

    public static BreakIterator getCharacterInstance() { return new BreakIterator(0); }
    public static BreakIterator getCharacterInstance(Locale locale) { return new BreakIterator(0); }
    public static BreakIterator getWordInstance() { return new BreakIterator(1); }
    public static BreakIterator getWordInstance(Locale locale) { return new BreakIterator(1); }
    public static BreakIterator getLineInstance() { return new BreakIterator(2); }
    public static BreakIterator getLineInstance(Locale locale) { return new BreakIterator(2); }
    public static BreakIterator getSentenceInstance() { return new BreakIterator(3); }
    public static BreakIterator getSentenceInstance(Locale locale) { return new BreakIterator(3); }

    public void setText(String text) {
        this.text = text;
        at = 0;
    }

    public void setText(CharacterIterator text) {
        StringBuilder out = new StringBuilder();
        for (char c = text.first(); c != CharacterIterator.DONE; c = text.next()) out.append(c);
        setText(out.toString());
    }

    public boolean isBoundary(int place) {
        if (place <= 0 || place >= text.length()) return true;
        char before = text.charAt(place - 1), after = text.charAt(place);
        if (Character.isLowSurrogate(after) || Character.getType(after) == Character.NON_SPACING_MARK) return false;
        if (kind == 0) return true;
        if (kind == 1) return !(Character.isLetterOrDigit(before) && Character.isLetterOrDigit(after));
        if (kind == 2) return Character.isWhitespace(before) && !Character.isWhitespace(after);
        int end = place;
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) end--;
        return end < place && end > 0 && ".!?\n".indexOf(text.charAt(end - 1)) >= 0 && !Character.isWhitespace(after);
    }

    public int first() { return at = 0; }
    public int last() { return at = text.length(); }
    public int current() { return at; }

    public int next() {
        if (at >= text.length()) return DONE;
        do at++; while (!isBoundary(at));
        return at;
    }

    public int previous() {
        if (at <= 0) return DONE;
        do at--; while (!isBoundary(at));
        return at;
    }

    public int next(int count) {
        int place = at;
        for (; count > 0 && place != DONE; count--) place = next();
        for (; count < 0 && place != DONE; count++) place = previous();
        return place;
    }

    public int following(int place) {
        at = place;
        return next();
    }

    public int preceding(int place) {
        at = place;
        return previous();
    }

    public Object clone() {
        BreakIterator copy = new BreakIterator(kind);
        copy.text = text;
        copy.at = at;
        return copy;
    }
}
