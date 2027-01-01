// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

/** Takes accents off Latin letters, or leaves the text as it is. */
public final class Normalizer {
    public enum Form { NFD, NFC, NFKD, NFKC }

    private static final String FROM = "ÀÁÂÃÄÅÇÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜÝàáâãäåçèéêëìíîïñòóôõöùúûüýÿ";
    private static final String BASE = "AAAAAACEEEEIIIINOOOOOUUUUYaaaaaaceeeeiiiinooooouuuuyy";
    private static final String MARK = "\u0300\u0301\u0302\u0303\u0308\u030a\u0327\u0300\u0301\u0302\u0308\u0300\u0301"
        + "\u0302\u0308\u0303\u0300\u0301\u0302\u0303\u0308\u0300\u0301\u0302\u0308\u0301\u0300\u0301\u0302\u0303\u0308"
        + "\u030a\u0327\u0300\u0301\u0302\u0308\u0300\u0301\u0302\u0308\u0303\u0300\u0301\u0302\u0303\u0308\u0300\u0301"
        + "\u0302\u0308\u0301\u0308";

    private Normalizer() {}

    static String plain(String text) {
        return apart(text, false);
    }

    private static String apart(CharSequence text, boolean marks) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            int known = text.charAt(i) < 0x80 ? -1 : FROM.indexOf(text.charAt(i));
            out.append(known < 0 ? text.charAt(i) : BASE.charAt(known));
            if (known >= 0 && marks) out.append(MARK.charAt(known));
        }
        return out.toString();
    }

    public static String normalize(CharSequence text, Form form) {
        if (form == Form.NFD || form == Form.NFKD) return apart(text, true);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int last = out.length() - 1;
            if (c >= 0x300 && c < 0x370 && last >= 0) {
                int found = -1;
                for (int k = 0; k < FROM.length(); k++) {
                    if (BASE.charAt(k) == out.charAt(last) && MARK.charAt(k) == c) found = k;
                }
                if (found >= 0) {
                    out.setCharAt(last, FROM.charAt(found));
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    public static boolean isNormalized(CharSequence text, Form form) {
        return normalize(text, form).contentEquals(text);
    }
}
