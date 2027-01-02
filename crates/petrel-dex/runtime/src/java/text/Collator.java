// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Comparator;
import java.util.Locale;

/** Puts words in order without looking at capitals first. */
public class Collator implements Comparator<Object>, Cloneable {
    public static final int PRIMARY = 0, SECONDARY = 1, TERTIARY = 2, IDENTICAL = 3;
    private int strength = TERTIARY;

    public static Collator getInstance() { return new Collator(); }
    public static Collator getInstance(Locale locale) { return new Collator(); }
    public void setStrength(int strength) { this.strength = strength; }
    public int getStrength() { return strength; }
    public int compare(Object a, Object b) { return compare((String) a, (String) b); }
    public boolean equals(String a, String b) { return compare(a, b) == 0; }

    /** Spaces come first, then marks, digits and letters. */
    private static int place(char c) {
        int kind = Character.getType(c);
        int first = kind <= 5 && kind > 0 ? 4 : kind >= 9 && kind <= 11 ? 3 : kind >= 12 && kind <= 15 ? 0 : kind >= 20 && kind <= 24 || kind >= 29 ? 1 : 2;
        return first << 16 | Character.toLowerCase(Character.toUpperCase(c));
    }

    private static int order(String a, String b) {
        for (int i = 0; i < a.length() && i < b.length(); i++) {
            int side = a.charAt(i) == b.charAt(i) ? 0 : place(a.charAt(i)) - place(b.charAt(i));
            if (side != 0) return side < 0 ? -1 : 1;
        }
        return Integer.compare(a.length(), b.length());
    }

    public int compare(String a, String b) {
        if (a.equals(b)) return 0;
        int side = order(Normalizer.plain(a), Normalizer.plain(b));
        if (side != 0 || strength == PRIMARY) return side;
        side = order(Normalizer.normalize(a, Normalizer.Form.NFD), Normalizer.normalize(b, Normalizer.Form.NFD));
        // Small letters come before the large ones.
        return side != 0 || strength == SECONDARY ? side : Integer.signum(-a.compareTo(b));
    }
    public static final int NO_DECOMPOSITION = 0, CANONICAL_DECOMPOSITION = 1, FULL_DECOMPOSITION = 2;
    private int decomposition = NO_DECOMPOSITION;

    public int getDecomposition() { return decomposition; }
    public void setDecomposition(int kind) { decomposition = kind; }
    public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }

    public CollationKey getCollationKey(String text) {
        if (text == null) return null;
        Collator order = this;
        return new CollationKey(text) {
            public int compareTo(CollationKey other) { return order.compare(text, other.getSourceString()); }
            public byte[] toByteArray() { return Normalizer.plain(text).toLowerCase(Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.UTF_16BE); }
            public boolean equals(Object other) { return other instanceof CollationKey && compareTo((CollationKey) other) == 0; }
            public int hashCode() { return Normalizer.plain(text).toLowerCase(Locale.ROOT).hashCode(); }
        };
    }

    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
