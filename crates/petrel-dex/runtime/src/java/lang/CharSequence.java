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

    static int compare(CharSequence a, CharSequence b) {
        return a.toString().compareTo(b.toString());
    }
}
