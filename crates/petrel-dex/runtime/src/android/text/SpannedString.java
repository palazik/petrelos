// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public final class SpannedString extends SpannableStringInternal implements CharSequence, GetChars, Spanned {
    public SpannedString(CharSequence source) {
        this(source, false);
    }

    public SpannedString(CharSequence source, boolean ignoreNoCopySpan) {
        super(source, 0, source.length(), !ignoreNoCopySpan);
    }

    private SpannedString(CharSequence source, int start, int end) {
        super(source, start, end, true);
    }

    public static SpannedString valueOf(CharSequence source) { return source instanceof SpannedString ? (SpannedString) source : new SpannedString(source); }
    public CharSequence subSequence(int start, int end) { return new SpannedString(this, start, end); }
}
