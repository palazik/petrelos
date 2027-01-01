// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.graphics.Rect;
import android.os.Handler;
import android.os.SystemClock;
import android.text.Editable;
import android.text.GetChars;
import android.text.NoCopySpan;
import android.text.Spannable;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.UpdateLayout;
import android.view.View;
import java.lang.ref.WeakReference;

/** Shows dots, and the letter that was typed last for a short time. */
public class PasswordTransformationMethod implements TransformationMethod, TextWatcher {
    private static final char DOT = '\u2022';
    private static final int SEEN = 1200;
    private static PasswordTransformationMethod one;

    /** In the text of a view that shows it. */
    private static final class Shown extends WeakReference<View> implements NoCopySpan {
        Shown(View view) {
            super(view);
        }
    }

    private static final class Visible extends Handler implements UpdateLayout, Runnable {
        private final Spannable text;

        Visible(Spannable text) {
            this.text = text;
            postAtTime(this, SystemClock.uptimeMillis() + SEEN);
        }

        public void run() { text.removeSpan(this); }
    }

    private static final class Dots implements CharSequence, GetChars, petrel.Changing {
        private final CharSequence source;

        Dots(CharSequence source) {
            this.source = source;
        }

        public int length() { return source.length(); }

        private boolean seen(int at) {
            if (!(source instanceof Spanned)) return false;
            for (Visible one : ((Spanned) source).getSpans(at, at + 1, Visible.class)) {
                if (at >= ((Spanned) source).getSpanStart(one) && at < ((Spanned) source).getSpanEnd(one)) return true;
            }
            return false;
        }

        public char charAt(int at) { return seen(at) ? source.charAt(at) : DOT; }

        public void getChars(int start, int end, char[] out, int at) {
            boolean any = source instanceof Spanned && ((Spanned) source).getSpans(start, end, Visible.class).length > 0;
            for (int i = start; i < end; i++) out[at + i - start] = any && seen(i) ? source.charAt(i) : DOT;
        }

        public CharSequence subSequence(int start, int end) {
            char[] out = new char[end - start];
            getChars(start, end, out, 0);
            return new String(out);
        }

        public String toString() { return subSequence(0, length()).toString(); }
        public int petrelEdition() { return source instanceof petrel.Changing ? ((petrel.Changing) source).petrelEdition() : 0; }
    }

    public CharSequence getTransformation(CharSequence source, View view) {
        if (source instanceof Spannable) {
            Spannable text = (Spannable) source;
            for (Shown old : text.getSpans(0, text.length(), Shown.class)) text.removeSpan(old);
            hide(text);
            text.setSpan(new Shown(view), 0, 0, Spannable.SPAN_POINT_POINT);
        }
        return new Dots(source);
    }

    public static PasswordTransformationMethod getInstance() {
        if (one == null) one = new PasswordTransformationMethod();
        return one;
    }

    private static void hide(Spannable text) { for (Visible old : text.getSpans(0, text.length(), Visible.class)) text.removeSpan(old); }

    public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

    public void onTextChanged(CharSequence source, int start, int before, int count) {
        if (!(source instanceof Spannable)) return;
        Spannable text = (Spannable) source;
        if (text.getSpans(0, text.length(), Shown.class).length == 0 || count <= 0) return;
        hide(text);
        // Only what was typed, and not what was put in as a whole.
        if (count == 1 || count == 2 && Character.isHighSurrogate(text.charAt(start))) text.setSpan(new Visible(text), start, start + count, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    public void afterTextChanged(Editable text) {}
    public void onFocusChanged(View view, CharSequence source, boolean focused, int direction, Rect before) { if (!focused && source instanceof Spannable) hide((Spannable) source); }
}
