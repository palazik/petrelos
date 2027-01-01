// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Editable;
import android.text.NoCopySpan;
import android.text.Selection;
import android.text.Spannable;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.View;

/** Writes what the keys of a keyboard say. */
public class QwertyKeyListener extends BaseKeyListener {
    /** What stood here before something else was put there for it. */
    static final class Replaced implements NoCopySpan {
        final char[] before;

        Replaced(char[] before) {
            this.before = before;
        }
    }

    private static final QwertyKeyListener[] ALL = new QwertyKeyListener[8];
    private static QwertyKeyListener full;

    private final TextKeyListener.Capitalize caps;
    private final boolean autoText;

    public QwertyKeyListener(TextKeyListener.Capitalize cap, boolean autoText) {
        caps = cap;
        this.autoText = autoText;
    }

    public static QwertyKeyListener getInstance(boolean autoText, TextKeyListener.Capitalize cap) {
        int at = cap.ordinal() * 2 + (autoText ? 1 : 0);
        if (ALL[at] == null) ALL[at] = new QwertyKeyListener(cap, autoText);
        return ALL[at];
    }

    public static QwertyKeyListener getInstanceForFullKeyboard() {
        if (full == null) full = new QwertyKeyListener(TextKeyListener.Capitalize.NONE, false);
        return full;
    }

    public int getInputType() { return TextKeyListener.type(caps, autoText); }

    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) {
        int meta = event.getMetaState() | getMetaState(text) & 7, a = Selection.getSelectionStart(text), b = Selection.getSelectionEnd(text);
        if (a < 0 || b < 0) Selection.setSelection(text, a = b = 0);
        int c = keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ? '\n' : event.getUnicodeChar(meta);
        if (keyCode == KeyEvent.KEYCODE_DEL && a == b && event.hasNoModifiers() && undo(text, a)) return true;
        boolean held = (event.getMetaState() & (KeyEvent.META_CTRL_ON | KeyEvent.META_META_ON)) != 0;
        if (c == 0 || held) return super.onKeyDown(view, text, keyCode, event);
        int at = Math.min(a, b);
        if ((c & KeyCharacterMap.COMBINING_ACCENT) != 0) {
            // An accent waits under the cursor for its letter.
            c &= KeyCharacterMap.COMBINING_ACCENT_MASK;
            put(text, String.valueOf((char) c));
            Selection.setSelection(text, at, at + 1);
            text.setSpan(TextKeyListener.ACTIVE, at, at + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            adjustMetaAfterKeypress(text);
            return true;
        }
        if (Math.abs(a - b) == 1 && text.getSpanStart(TextKeyListener.ACTIVE) == at && text.getSpanEnd(TextKeyListener.ACTIVE) == at + 1) {
            int both = joined(text.charAt(at), c);
            if (both != 0) c = both;
            else Selection.setSelection(text, at + 1);
        }
        text.removeSpan(TextKeyListener.ACTIVE);
        if ((meta & KeyEvent.META_SHIFT_ON) == 0 && Character.isLowerCase(c) && TextKeyListener.shouldCap(caps, text, at)) c = Character.toUpperCase(c);
        put(text, new String(Character.toChars(c)));
        adjustMetaAfterKeypress(text);
        return true;
    }

    /** The letter with the accent, or 0 if there is none. */
    private static int joined(char accent, int letter) {
        int at = "`\u00b4^~\u00a8\u02da\u00b8'\"".indexOf(accent);
        if (at < 0) return 0;
        String out = java.text.Normalizer.normalize(new String(Character.toChars(letter)) + "\u0300\u0301\u0302\u0303\u0308\u030a\u0327\u0301\u0308".charAt(at), java.text.Normalizer.Form.NFC);
        return out.codePointCount(0, out.length()) == 1 ? out.codePointAt(0) : 0;
    }

    /** Brings back what was there before it was replaced. */
    private static boolean undo(Editable text, int at) {
        for (Replaced one : text.getSpans(at, at, Replaced.class)) {
            int start = text.getSpanStart(one), end = text.getSpanEnd(one);
            text.removeSpan(one);
            if (at < end) continue;
            text.replace(start, at, new String(one.before));
            return true;
        }
        return false;
    }

    public static void markAsReplaced(Spannable text, int start, int end, String original) {
        for (Replaced old : text.getSpans(0, text.length(), Replaced.class)) text.removeSpan(old);
        text.setSpan(new Replaced(original.toCharArray()), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
