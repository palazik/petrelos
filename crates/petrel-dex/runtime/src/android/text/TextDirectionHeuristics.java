// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** Ways to find out whether a text is read from right to left. */
public class TextDirectionHeuristics {
    private static final int FIXED = 0, FIRST = 1, ANY = 2, OWN = 3;
    public static final TextDirectionHeuristic LTR = new Way(FIXED, false), RTL = new Way(FIXED, true), FIRSTSTRONG_LTR = new Way(FIRST, false),
        FIRSTSTRONG_RTL = new Way(FIRST, true), ANYRTL_LTR = new Way(ANY, false), LOCALE = new Way(OWN, false);

    private static final class Way implements TextDirectionHeuristic {
        private final int kind;
        private final boolean or;

        Way(int kind, boolean or) {
            this.kind = kind;
            this.or = or;
        }

        public boolean isRtl(char[] text, int start, int count) {
            if (start < 0 || count < 0 || text.length - count < start) throw new IllegalArgumentException();
            for (int i = start; kind != OWN && kind != FIXED && i < start + count; i++) {
                int strong = strong(text[i]);
                if (strong > 0 || strong < 0 && kind == FIRST) return strong > 0;
            }
            return otherwise();
        }

        public boolean isRtl(CharSequence text, int start, int count) {
            if (kind == FIXED) return or;
            if (text == null || start < 0 || count < 0 || text.length() - count < start) throw new IllegalArgumentException();
            for (int i = start; kind != OWN && i < start + count; i++) {
                int strong = strong(text.charAt(i));
                if (strong > 0 || strong < 0 && kind == FIRST) return strong > 0;
            }
            return otherwise();
        }

        private boolean otherwise() { return kind == OWN ? TextUtils.getLayoutDirectionFromLocale(java.util.Locale.getDefault()) == 1 : or; }
    }

    /** 1 for letters from right to left, -1 for the others, 0 for what goes along with its neighbours. */
    static int strong(char c) {
        if (c < 0x590) return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= 0xaa && Character.isLetter(c) || c == 0x200e ? -1 : 0;
        if (c < 0x900 || c >= 0xfb1d && c < 0xfe00 || c >= 0xfe70 && c < 0xff00 || c == 0x200f) return 1;
        return Character.isLetter(c) || c == 0x200e ? -1 : 0;
    }
}
