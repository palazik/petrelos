// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import java.util.Locale;

public interface InputFilter {
    /** What is written instead of a part of `source`, or null to take it as it is. */
    CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend);

    class AllCaps implements InputFilter {
        private final Locale locale;

        public AllCaps() {
            this(Locale.getDefault());
        }

        public AllCaps(Locale locale) {
            if (locale == null) throw new NullPointerException();
            this.locale = locale;
        }

        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            boolean small = false;
            for (int i = start; i < end && !small; i++) small = Character.isLowerCase(source.charAt(i));
            if (!small) return null;
            CharSequence part = source.subSequence(start, end);
            CharSequence upper = TextUtils.toUpperCase(locale, part, source instanceof Spanned);
            return upper == part ? null : upper;
        }
    }

    class LengthFilter implements InputFilter {
        private final int max;

        public LengthFilter(int max) {
            this.max = max;
        }

        public int getMax() { return max; }

        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            int room = max - (dest.length() - (dend - dstart));
            if (room <= 0) return "";
            if (room >= end - start) return null;
            int until = start + room;
            if (Character.isHighSurrogate(source.charAt(until - 1)) && --until == start) return "";
            return source.subSequence(start, until);
        }
    }
}
