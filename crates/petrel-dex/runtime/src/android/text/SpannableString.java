// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class SpannableString extends SpannableStringInternal implements CharSequence, GetChars, Spannable {
    public SpannableString(CharSequence source) {
        this(source, false);
    }

    public SpannableString(CharSequence source, boolean ignoreNoCopySpan) {
        super(source, 0, source.length(), !ignoreNoCopySpan);
    }

    private SpannableString(CharSequence source, int start, int end) {
        super(source, start, end, true);
    }

    public static SpannableString valueOf(CharSequence source) { return source instanceof SpannableString ? (SpannableString) source : new SpannableString(source); }
    public void setSpan(Object what, int start, int end, int flags) { super.setSpan(what, start, end, flags); }
    public void removeSpan(Object what) { super.removeSpan(what); }
    public final CharSequence subSequence(int start, int end) { return new SpannableString(this, start, end); }
}
