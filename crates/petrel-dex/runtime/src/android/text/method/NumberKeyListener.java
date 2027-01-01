// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Editable;
import android.text.InputFilter;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.view.KeyEvent;
import android.view.View;

/** Takes only certain letters. */
public abstract class NumberKeyListener extends BaseKeyListener implements InputFilter {
    protected abstract char[] getAcceptedChars();
    protected int lookup(KeyEvent event, Spannable text) { return event.getMatch(getAcceptedChars(), event.getMetaState() | getMetaState(text) & 7); }

    public CharSequence filter(CharSequence source, int start, int end, Spanned into, int from, int to) {
        char[] fine = getAcceptedChars();
        int i = start;
        while (i < end && ok(fine, source.charAt(i))) i++;
        if (i == end) return null;
        if (end - start == 1) return "";
        SpannableStringBuilder out = new SpannableStringBuilder(source, start, end);
        for (int k = end - 1; k >= i; k--) if (!ok(fine, source.charAt(k))) out.delete(k - start, k - start + 1);
        return out;
    }

    protected static boolean ok(char[] fine, char c) {
        for (int i = fine.length - 1; i >= 0; i--) if (fine[i] == c) return true;
        return false;
    }

    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) {
        if (Selection.getSelectionStart(text) < 0) Selection.setSelection(text, 0);
        int c = event.hasModifiers(KeyEvent.META_CTRL_ON) ? 0 : lookup(event, text);
        if (c == 0) return super.onKeyDown(view, text, keyCode, event);
        put(text, String.valueOf((char) c));
        adjustMetaAfterKeypress(text);
        return true;
    }
}
