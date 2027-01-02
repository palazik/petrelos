// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public final class StringCharacterIterator implements CharacterIterator {
    private String text;
    private int begin, end, at;

    public StringCharacterIterator(String text) { this(text, 0); }
    public StringCharacterIterator(String text, int at) { this(text, 0, text.length(), at); }

    public StringCharacterIterator(String text, int begin, int end, int at) {
        if (begin < 0 || begin > end || end > text.length()) throw new IllegalArgumentException("Invalid substring range");
        if (at < begin || at > end) throw new IllegalArgumentException("Invalid position");
        this.text = text;
        this.begin = begin;
        this.end = end;
        this.at = at;
    }

    public void setText(String text) {
        this.text = text;
        begin = at = 0;
        end = text.length();
    }

    public char first() { at = begin; return current(); }
    public char last() { at = Math.max(begin, end - 1); return current(); }
    public char current() { return at >= begin && at < end ? text.charAt(at) : DONE; }
    public char next() { at = Math.min(end, at + 1); return current(); }
    public char previous() { return at > begin ? text.charAt(--at) : DONE; }

    public char setIndex(int place) {
        if (place < begin || place > end) throw new IllegalArgumentException("Invalid index");
        at = place;
        return current();
    }

    public int getBeginIndex() { return begin; }
    public int getEndIndex() { return end; }
    public int getIndex() { return at; }
    public boolean equals(Object other) { return other instanceof StringCharacterIterator && ((StringCharacterIterator) other).text.equals(text) && ((StringCharacterIterator) other).at == at && ((StringCharacterIterator) other).begin == begin && ((StringCharacterIterator) other).end == end; }
    public int hashCode() { return text.hashCode() ^ at ^ begin ^ end; }

    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
