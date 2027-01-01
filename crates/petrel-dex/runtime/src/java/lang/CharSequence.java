// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public interface CharSequence {
    int length();
    char charAt(int index);
    CharSequence subSequence(int start, int end);
    String toString();

    default boolean isEmpty() {
        return length() == 0;
    }

    default java.util.stream.IntStream chars() {
        int[] out = new int[length()];
        for (int i = 0; i < out.length; i++) out[i] = charAt(i);
        return java.util.stream.IntStream.of(out);
    }

    default java.util.stream.IntStream codePoints() {
        String text = toString();
        int[] out = new int[text.codePointCount(0, text.length())];
        for (int i = 0, at = 0; i < out.length; at += Character.charCount(out[i++])) out[i] = text.codePointAt(at);
        return java.util.stream.IntStream.of(out);
    }

    static int compare(CharSequence a, CharSequence b) {
        return a.toString().compareTo(b.toString());
    }
}
