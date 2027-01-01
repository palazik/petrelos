// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.graphics.Rect;
import android.text.Editable;
import android.text.GetChars;
import android.text.Spannable;
import android.text.Spanned;
import android.text.TextUtils;
import android.view.View;

/** Shows some letters as others. */
public abstract class ReplacementTransformationMethod implements TransformationMethod {
    protected abstract char[] getOriginal();
    protected abstract char[] getReplacement();

    public CharSequence getTransformation(CharSequence source, View view) {
        char[] original = getOriginal(), replacement = getReplacement();
        if (!(source instanceof Editable)) {
            boolean any = false;
            for (char c : original) any |= TextUtils.indexOf(source, c) >= 0;
            if (!any) return source;
            if (!(source instanceof Spannable)) {
                // It will not change any more, so this can be done once.
                Shown shown = new Shown(source, original, replacement);
                return source instanceof Spanned ? new android.text.SpannedString(new SpannedShown((Spanned) source, original, replacement)) : shown.toString();
            }
        }
        return source instanceof Spanned ? new SpannedShown((Spanned) source, original, replacement) : new Shown(source, original, replacement);
    }

    public void onFocusChanged(View view, CharSequence source, boolean focused, int direction, Rect before) {}

    private static class Shown implements CharSequence, GetChars, petrel.Changing {
        final CharSequence source;
        private final char[] original, replacement;

        Shown(CharSequence source, char[] original, char[] replacement) {
            this.source = source;
            this.original = original;
            this.replacement = replacement;
        }

        public int length() { return source.length(); }

        public char charAt(int at) {
            char c = source.charAt(at);
            for (int i = 0; i < original.length; i++) if (c == original[i]) return replacement[i];
            return c;
        }

        public CharSequence subSequence(int start, int end) { return new String(chars(start, end)); }

        private char[] chars(int start, int end) {
            char[] out = new char[end - start];
            getChars(start, end, out, 0);
            return out;
        }

        public String toString() { return new String(chars(0, length())); }

        public void getChars(int start, int end, char[] out, int at) {
            TextUtils.getChars(source, start, end, out, at);
            for (int i = at, last = at + end - start; i < last; i++) {
                char c = out[i];
                for (int k = 0; k < original.length; k++) if (c == original[k]) out[i] = replacement[k];
            }
        }

        public int petrelEdition() { return source instanceof petrel.Changing ? ((petrel.Changing) source).petrelEdition() : 0; }
    }

    private static final class SpannedShown extends Shown implements Spanned {
        private final Spanned spanned;

        SpannedShown(Spanned source, char[] original, char[] replacement) {
            super(source, original, replacement);
            spanned = source;
        }

        public CharSequence subSequence(int start, int end) { return new android.text.SpannedString(this).subSequence(start, end); }
        public <T> T[] getSpans(int start, int end, Class<T> type) { return spanned.getSpans(start, end, type); }
        public int getSpanStart(Object tag) { return spanned.getSpanStart(tag); }
        public int getSpanEnd(Object tag) { return spanned.getSpanEnd(tag); }
        public int getSpanFlags(Object tag) { return spanned.getSpanFlags(tag); }
        public int nextSpanTransition(int start, int end, Class type) { return spanned.nextSpanTransition(start, end, type); }
    }
}
