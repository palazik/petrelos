// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Numbers as text. */
public final class Digits {
    private Digits() {}

    public static native String fixed(double value, int places, boolean halfEven);
    /** With a power of ten, like 1.50e+03. */
    public static native String power(double value, int places);

    /** Puts a mark between groups of three digits before the point. */
    public static String grouped(String text, String mark) {
        int end = text.indexOf('.');
        if (end < 0) end = text.length();
        int start = text.startsWith("-") ? 1 : 0;
        if (end - start <= 3) return text;
        StringBuilder out = new StringBuilder(text);
        for (int i = end - 3; i > start; i -= 3) out.insert(i, mark);
        return out.toString();
    }
}
