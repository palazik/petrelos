// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

/** Takes letters apart from their accents, or puts them together. The tables are in `src/vm/letters.rs`. */
public final class Normalizer {
    public enum Form { NFD, NFC, NFKD, NFKC }

    private Normalizer() {}

    private static native String change(String text, int form);

    public static String normalize(CharSequence text, Form form) {
        String all = text.toString();
        // The first letters are the same in each form.
        for (int i = 0; i < all.length(); i++) if (all.charAt(i) >= (form == Form.NFC ? 0x300 : 0x80)) return change(all, form.ordinal());
        return all;
    }

    public static boolean isNormalized(CharSequence text, Form form) { return normalize(text, form).contentEquals(text); }

    /** Without accents. */
    static String plain(String text) {
        String all = normalize(text, Form.NFD);
        if (all == text) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < all.length(); i++) if (Character.getType(all.charAt(i)) != Character.NON_SPACING_MARK) out.append(all.charAt(i));
        return out.toString();
    }
}
