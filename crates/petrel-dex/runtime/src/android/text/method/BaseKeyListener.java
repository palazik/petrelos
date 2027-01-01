// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Clusters;
import android.text.Editable;
import android.text.Layout;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

/** Deletes: a letter, a word with ctrl, and a line with alt. */
public abstract class BaseKeyListener extends MetaKeyKeyListener implements KeyListener {
    public boolean backspace(View view, Editable text, int keyCode, KeyEvent event) { return delete(view, text, event, false); }
    public boolean forwardDelete(View view, Editable text, int keyCode, KeyEvent event) { return delete(view, text, event, true); }

    private static boolean delete(View view, Editable text, KeyEvent event, boolean forward) {
        if (!KeyEvent.metaStateHasNoModifiers(event.getMetaState() & ~(KeyEvent.META_SHIFT_MASK | KeyEvent.META_ALT_MASK | KeyEvent.META_CTRL_MASK))) return false;
        int a = Selection.getSelectionStart(text), b = Selection.getSelectionEnd(text), from = Math.min(a, b), to = Math.max(a, b);
        if (from < 0) return false;
        if (from == to) {
            boolean ctrl = event.isCtrlPressed(), alt = getMetaState(text, META_ALT_ON, event) != 0;
            if (ctrl && alt) return false;
            if (ctrl) {
                WordIterator words = new WordIterator();
                words.setCharSequence(text, from, to);
                int edge = forward ? words.following(from) : words.preceding(from);
                if (edge < 0) edge = forward ? text.length() : 0;
                if (forward) to = edge;
                else from = edge;
            } else if (alt) {
                Layout layout = view instanceof TextView ? ((TextView) view).getLayout() : null;
                if (layout == null) return false;
                int line = layout.getLineForOffset(from);
                from = layout.getLineStart(line);
                to = layout.getLineEnd(line);
            } else if (forward) {
                to = from < text.length() ? Clusters.after(text, from) : from;
            } else {
                from = from > 0 ? Clusters.before(text, from) : 0;
            }
        }
        if (from != to) text.delete(from, to);
        return true;
    }

    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) {
        boolean handled = keyCode == KeyEvent.KEYCODE_DEL ? backspace(view, text, keyCode, event)
            : keyCode == KeyEvent.KEYCODE_FORWARD_DEL && forwardDelete(view, text, keyCode, event);
        if (handled) {
            adjustMetaAfterKeypress(text);
            return true;
        }
        return super.onKeyDown(view, text, keyCode, event);
    }

    /** Several letters at once. */
    public boolean onKeyOther(View view, Editable text, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_MULTIPLE || event.getKeyCode() != KeyEvent.KEYCODE_UNKNOWN) return false;
        String all = event.getCharacters();
        if (all == null) return false;
        put(text, all);
        return true;
    }

    /** In place of what is selected, with the cursor after it. */
    static void put(Editable text, CharSequence what) {
        int a = Selection.getSelectionStart(text), b = Selection.getSelectionEnd(text), from = Math.max(0, Math.min(a, b)), to = Math.max(0, Math.max(a, b));
        if (from != to) Selection.setSelection(text, to);
        text.replace(from, to, what);
    }
}
