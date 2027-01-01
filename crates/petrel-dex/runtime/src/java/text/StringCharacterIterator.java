// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public final class StringCharacterIterator implements CharacterIterator {
    private final String text;
    private int at;

    public StringCharacterIterator(String text) {
        this(text, 0);
    }

    public StringCharacterIterator(String text, int at) {
        this.text = text;
        this.at = at;
    }

    public char first() { return setIndex(0); }
    public char last() { return setIndex(Math.max(0, text.length() - 1)); }
    public char current() { return at < text.length() ? text.charAt(at) : DONE; }
    public char next() { return setIndex(Math.min(at + 1, text.length())); }
    public char previous() { return at == 0 ? DONE : setIndex(at - 1); }
    public int getBeginIndex() { return 0; }
    public int getEndIndex() { return text.length(); }
    public int getIndex() { return at; }
    public Object clone() { return new StringCharacterIterator(text, at); }

    public char setIndex(int place) {
        if (place < 0 || place > text.length()) throw new IllegalArgumentException("Invalid index");
        at = place;
        return current();
    }
}
