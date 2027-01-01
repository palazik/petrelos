// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class TextUtils {
    private TextUtils() {}

    public static boolean isEmpty(CharSequence text) { return text == null || text.length() == 0; }
    public static String substring(CharSequence text, int start, int end) { return text.subSequence(start, end).toString(); }

    public static boolean equals(CharSequence a, CharSequence b) {
        return a == b || a != null && b != null && a.toString().equals(b.toString());
    }
}
