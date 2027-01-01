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

    public int compare(String a, String b) {
        int side = Normalizer.plain(a).compareToIgnoreCase(Normalizer.plain(b));
        if (side != 0 || strength == PRIMARY) return side;
        return strength == SECONDARY ? a.compareToIgnoreCase(b) : -a.compareTo(b);
    }
}
