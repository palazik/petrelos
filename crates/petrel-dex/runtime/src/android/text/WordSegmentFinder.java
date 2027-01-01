// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class WordSegmentFinder extends SegmentFinder {
    private final CharSequence text;

    public WordSegmentFinder(CharSequence text, android.text.method.WordIterator words) {
        this.text = text;
    }

    public WordSegmentFinder(CharSequence text, java.util.Locale locale) {
        this.text = text;
    }

    private boolean letter(int at) { return at >= 0 && at < text.length() && Character.isLetterOrDigit(text.charAt(at)); }

    public int previousStartBoundary(int offset) {
        for (int i = offset - 1; i >= 0; i--) if (letter(i) && !letter(i - 1)) return i;
        return DONE;
    }

    public int previousEndBoundary(int offset) {
        for (int i = offset - 1; i > 0; i--) if (!letter(i) && letter(i - 1)) return i;
        return DONE;
    }

    public int nextStartBoundary(int offset) {
        for (int i = offset + 1; i < text.length(); i++) if (letter(i) && !letter(i - 1)) return i;
        return DONE;
    }

    public int nextEndBoundary(int offset) {
        for (int i = offset + 1; i <= text.length(); i++) if (!letter(i) && letter(i - 1)) return i;
        return DONE;
    }
}
