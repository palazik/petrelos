// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public interface Spannable extends Spanned {
    class Factory {
        private static final Factory ONE = new Factory();

        public static Factory getInstance() { return ONE; }
        public Spannable newSpannable(CharSequence source) { return new SpannableString(source); }
    }

    void setSpan(Object what, int start, int end, int flags);
    void removeSpan(Object what);
    default void removeSpan(Object what, int flags) { removeSpan(what); }
}
