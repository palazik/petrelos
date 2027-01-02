// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class StringJoiner {
    private final String mark, before, after;
    private StringBuilder text;
    private String empty;

    public StringJoiner(CharSequence mark) {
        this(mark, "", "");
    }

    public StringJoiner(CharSequence mark, CharSequence before, CharSequence after) {
        this.mark = mark.toString();
        this.before = before.toString();
        this.after = after.toString();
        empty = this.before + this.after;
    }

    public StringJoiner setEmptyValue(CharSequence text) {
        empty = text.toString();
        return this;
    }

    public StringJoiner add(CharSequence part) {
        if (text == null) text = new StringBuilder(before);
        else text.append(mark);
        text.append(part);
        return this;
    }

    public int length() {
        return toString().length();
    }

    public String toString() {
        return text == null ? empty : text + after;
    }
    public StringJoiner merge(StringJoiner other) {
        if (other.petrelEmpty()) return this;
        String all = other.toString();
        return add(all.substring(other.petrelBefore(), all.length() - other.petrelAfter()));
    }
    private boolean petrelEmpty() { return text == null; }
    private int petrelBefore() { return before.length(); }
    private int petrelAfter() { return after.length(); }
}
