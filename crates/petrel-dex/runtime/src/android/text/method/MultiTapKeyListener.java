// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.Selection;
import android.text.SpanWatcher;
import android.text.Spannable;
import android.view.KeyEvent;
import android.view.View;

/** Writes with the twelve keys of a phone: each tap in short time goes to the next letter of the key. */
public class MultiTapKeyListener extends BaseKeyListener implements SpanWatcher {
    private static final String[] KEYS = {"0+", ".,?!'\"1-()@/:", "abc2", "def3", "ghi4", "jkl5", "mno6", "pqrs7", "tuv8", "wxyz9"};
    private static final int WAIT = 2000;
    private static final MultiTapKeyListener[] ALL = new MultiTapKeyListener[8];

    private final TextKeyListener.Capitalize caps;
    private final boolean autoText;
    private final Handler handler = new Handler(Looper.getMainLooper());

    public MultiTapKeyListener(TextKeyListener.Capitalize cap, boolean autotext) {
        caps = cap;
        autoText = autotext;
    }

    public static MultiTapKeyListener getInstance(boolean autotext, TextKeyListener.Capitalize cap) {
        int at = cap.ordinal() * 2 + (autotext ? 1 : 0);
        if (ALL[at] == null) ALL[at] = new MultiTapKeyListener(cap, autotext);
        return ALL[at];
    }

    public int getInputType() { return TextKeyListener.type(caps, autoText); }

    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) {
        boolean space = keyCode == KeyEvent.KEYCODE_POUND;
        int key = keyCode - KeyEvent.KEYCODE_0;
        if (!space && (key < 0 || key > 9)) return super.onKeyDown(view, text, keyCode, event);
        int a = Math.min(Selection.getSelectionStart(text), Selection.getSelectionEnd(text)), b = Math.max(Selection.getSelectionStart(text), Selection.getSelectionEnd(text));
        if (a < 0) Selection.setSelection(text, a = b = 0);
        int start = text.getSpanStart(TextKeyListener.ACTIVE), end = text.getSpanEnd(TextKeyListener.ACTIVE);
        if (!space && start == a && end == b && end == start + 1) {
            char now = text.charAt(start);
            int at = KEYS[key].indexOf(Character.toLowerCase(now));
            if (at >= 0) {
                char next = KEYS[key].charAt((at + 1) % KEYS[key].length());
                text.replace(start, end, String.valueOf(Character.isUpperCase(now) ? Character.toUpperCase(next) : next));
                mark(text, start);
                return true;
            }
        }
        if (start == a && end == b && start >= 0) Selection.setSelection(text, a = b);
        char first = space ? ' ' : KEYS[key].charAt(0);
        if (TextKeyListener.shouldCap(caps, text, a)) first = Character.toUpperCase(first);
        text.replace(a, b, String.valueOf(first));
        if (space) Selection.setSelection(text, a + 1);
        else mark(text, a);
        return true;
    }

    private void mark(Editable text, int at) {
        Selection.setSelection(text, at, at + 1);
        text.setSpan(TextKeyListener.ACTIVE, at, at + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        handler.removeCallbacksAndMessages(text);
        handler.postAtTime(() -> {
            int start = text.getSpanStart(TextKeyListener.ACTIVE), end = text.getSpanEnd(TextKeyListener.ACTIVE);
            text.removeSpan(TextKeyListener.ACTIVE);
            if (start >= 0 && Selection.getSelectionStart(text) == start && Selection.getSelectionEnd(text) == end) Selection.setSelection(text, end);
        }, text, SystemClock.uptimeMillis() + WAIT);
    }

    public void onSpanChanged(Spannable text, Object what, int s, int e, int start, int stop) { if (what == Selection.SELECTION_END) text.removeSpan(TextKeyListener.ACTIVE); }
    public void onSpanAdded(Spannable text, Object what, int s, int e) {}
    public void onSpanRemoved(Spannable text, Object what, int s, int e) {}
}
