// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Editable;
import android.text.InputType;
import android.text.NoCopySpan;
import android.text.Selection;
import android.text.SpanWatcher;
import android.text.Spannable;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;

public class TextKeyListener extends BaseKeyListener implements SpanWatcher {
    public enum Capitalize { NONE, SENTENCES, WORDS, CHARACTERS }

    static final Object ACTIVE = new NoCopySpan.Concrete(), CAPPED = new NoCopySpan.Concrete(), INHIBIT_REPLACEMENT = new NoCopySpan.Concrete(),
        LAST_TYPED = new NoCopySpan.Concrete();
    private static final TextKeyListener[] ALL = new TextKeyListener[8];

    private final Capitalize caps;
    private final boolean autoText;

    public TextKeyListener(Capitalize cap, boolean autotext) {
        caps = cap;
        autoText = autotext;
    }

    public static TextKeyListener getInstance(boolean autotext, Capitalize cap) {
        int at = cap.ordinal() * 2 + (autotext ? 1 : 0);
        if (ALL[at] == null) ALL[at] = new TextKeyListener(cap, autotext);
        return ALL[at];
    }

    public static TextKeyListener getInstance() { return getInstance(false, Capitalize.NONE); }

    public static boolean shouldCap(Capitalize cap, CharSequence text, int at) {
        if (cap == Capitalize.NONE) return false;
        if (cap == Capitalize.CHARACTERS) return true;
        return TextUtils.getCapsMode(text, at, cap == Capitalize.WORDS ? TextUtils.CAP_MODE_WORDS : TextUtils.CAP_MODE_SENTENCES) != 0;
    }

    static int type(Capitalize caps, boolean autoText) {
        int out = InputType.TYPE_CLASS_TEXT;
        if (caps == Capitalize.CHARACTERS) out |= InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS;
        else if (caps == Capitalize.WORDS) out |= InputType.TYPE_TEXT_FLAG_CAP_WORDS;
        else if (caps == Capitalize.SENTENCES) out |= InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        return autoText ? out | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT : out;
    }

    public int getInputType() { return type(caps, autoText); }
    private KeyListener real() { return QwertyKeyListener.getInstance(autoText, caps); }
    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) { return real().onKeyDown(view, text, keyCode, event); }
    public boolean onKeyUp(View view, Editable text, int keyCode, KeyEvent event) { return real().onKeyUp(view, text, keyCode, event); }
    public boolean onKeyOther(View view, Editable text, KeyEvent event) { return real().onKeyOther(view, text, event); }

    public static void clear(Editable text) {
        text.clear();
        for (Object one : new Object[] {ACTIVE, CAPPED, INHIBIT_REPLACEMENT, LAST_TYPED}) text.removeSpan(one);
        for (QwertyKeyListener.Replaced one : text.getSpans(0, text.length(), QwertyKeyListener.Replaced.class)) text.removeSpan(one);
    }

    public void onSpanAdded(Spannable text, Object what, int start, int end) {}
    public void onSpanRemoved(Spannable text, Object what, int start, int end) {}
    public void onSpanChanged(Spannable text, Object what, int start, int end, int st, int en) { if (what == Selection.SELECTION_END) text.removeSpan(ACTIVE); }
    public void release() {}
}
