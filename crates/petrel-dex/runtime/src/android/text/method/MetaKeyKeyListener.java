// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Editable;
import android.text.NoCopySpan;
import android.text.Spannable;
import android.text.Spanned;
import android.view.KeyEvent;
import android.view.View;

/**
 * Remembers in the text itself whether shift, alt and the like are held, were tapped for the next key, or are locked by
 * two taps.
 */
public abstract class MetaKeyKeyListener {
    public static final int META_SHIFT_ON = 1, META_ALT_ON = 2, META_SYM_ON = 4, META_CAP_LOCKED = 0x100, META_ALT_LOCKED = 0x200,
        META_SYM_LOCKED = 0x400, META_SELECTING = 0x800;

    private static final Object CAP = new NoCopySpan.Concrete(), ALT = new NoCopySpan.Concrete(), SYM = new NoCopySpan.Concrete(),
        SELECTING = new NoCopySpan.Concrete();
    private static final Object[] KEYS = {CAP, ALT, SYM};
    private static final int MARK = Spannable.SPAN_MARK_MARK, PRESSED = MARK | 1 << Spanned.SPAN_USER_SHIFT, RELEASED = MARK | 2 << Spanned.SPAN_USER_SHIFT,
        USED = MARK | 3 << Spanned.SPAN_USER_SHIFT, LOCKED = MARK | 4 << Spanned.SPAN_USER_SHIFT;

    public static void resetMetaState(Spannable text) {
        for (Object key : KEYS) text.removeSpan(key);
        text.removeSpan(SELECTING);
    }

    private static int flags(CharSequence text, Object key) { return text instanceof Spanned ? ((Spanned) text).getSpanFlags(key) : 0; }

    private static int active(CharSequence text, Object key, int on, int locked) {
        int flags = flags(text, key);
        return flags == LOCKED ? locked : flags != 0 ? on : 0;
    }

    public static final int getMetaState(CharSequence text) {
        return active(text, CAP, META_SHIFT_ON, META_CAP_LOCKED) | active(text, ALT, META_ALT_ON, META_ALT_LOCKED) | active(text, SYM, META_SYM_ON, META_SYM_LOCKED)
            | active(text, SELECTING, META_SELECTING, META_SELECTING);
    }

    public static final int getMetaState(CharSequence text, KeyEvent event) { return event.getMetaState() | getMetaState(text); }

    /** 0 if it is not there, 1 if it is, and 2 if it is locked. */
    public static final int getMetaState(CharSequence text, int meta) {
        switch (meta) {
            case META_SHIFT_ON: return active(text, CAP, 1, 2);
            case META_ALT_ON: return active(text, ALT, 1, 2);
            case META_SYM_ON: return active(text, SYM, 1, 2);
            case META_SELECTING: return active(text, SELECTING, 1, 2);
            default: return 0;
        }
    }

    public static final int getMetaState(CharSequence text, int meta, KeyEvent event) {
        int out = getMetaState(text, meta), held = event.getMetaState();
        boolean now = meta == META_SHIFT_ON && (held & KeyEvent.META_SHIFT_ON) != 0 || meta == META_ALT_ON && (held & KeyEvent.META_ALT_ON) != 0
            || meta == META_SYM_ON && (held & KeyEvent.META_SYM_ON) != 0;
        return now ? Math.max(1, out) : out;
    }

    public static void adjustMetaAfterKeypress(Spannable text) {
        for (Object key : KEYS) {
            int flags = text.getSpanFlags(key);
            if (flags == PRESSED) text.setSpan(key, 0, 0, USED);
            else if (flags == RELEASED) text.removeSpan(key);
        }
    }

    public static boolean isMetaTracker(CharSequence text, Object what) { return what == CAP || what == ALT || what == SYM || what == SELECTING; }
    public static boolean isSelectingMetaTracker(CharSequence text, Object what) { return what == SELECTING; }
    protected static void resetLockedMeta(Spannable text) { for (Object key : KEYS) if (text.getSpanFlags(key) == LOCKED) text.removeSpan(key); }

    private static Object key(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_SHIFT_LEFT: case KeyEvent.KEYCODE_SHIFT_RIGHT: return CAP;
            case KeyEvent.KEYCODE_ALT_LEFT: case KeyEvent.KEYCODE_ALT_RIGHT: case KeyEvent.KEYCODE_NUM: return ALT;
            case KeyEvent.KEYCODE_SYM: return SYM;
            default: return null;
        }
    }

    public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) {
        Object key = key(keyCode);
        if (key == null) return false;
        int state = text.getSpanFlags(key);
        if (state == RELEASED) text.setSpan(key, 0, 0, LOCKED);
        else if (state == LOCKED) text.removeSpan(key);
        else if (state != PRESSED && state != USED) text.setSpan(key, 0, 0, PRESSED);
        return true;
    }

    public static void startSelecting(View view, Spannable text) { text.setSpan(SELECTING, 0, 0, PRESSED); }
    public static void stopSelecting(View view, Spannable text) { text.removeSpan(SELECTING); }

    public boolean onKeyUp(View view, Editable text, int keyCode, KeyEvent event) {
        Object key = key(keyCode);
        if (key == null) return false;
        int state = text.getSpanFlags(key);
        if (state == USED) text.removeSpan(key);
        else if (state == PRESSED) text.setSpan(key, 0, 0, RELEASED);
        return true;
    }

    public void clearMetaKeyState(View view, Editable text, int states) { clearMetaKeyState(text, states); }

    public static void clearMetaKeyState(Editable text, int states) {
        if ((states & META_SHIFT_ON) != 0) text.removeSpan(CAP);
        if ((states & META_ALT_ON) != 0) text.removeSpan(ALT);
        if ((states & META_SYM_ON) != 0) text.removeSpan(SYM);
        if ((states & META_SELECTING) != 0) text.removeSpan(SELECTING);
    }

    // The same with all of it in one number: who is on and locked where the constants say it, and above that how it came.
    private static final int USED_AT = 32, PRESSED_AT = 40, RELEASED_AT = 48;

    public static long resetLockedMeta(long state) { return state & ~(long) (META_CAP_LOCKED | META_ALT_LOCKED | META_SYM_LOCKED); }
    public static final int getMetaState(long state) { return (int) state & 0xf07; }

    public static final int getMetaState(long state, int meta) {
        if (meta != META_SHIFT_ON && meta != META_ALT_ON && meta != META_SYM_ON) return 0;
        return (state & (long) meta << 8) != 0 ? 2 : (state & meta) != 0 ? 1 : 0;
    }

    public static long adjustMetaAfterKeypress(long state) {
        for (long bit = 1; bit <= 4; bit <<= 1) {
            if ((state & bit << PRESSED_AT) != 0) state = state & ~(bit << PRESSED_AT) | bit << USED_AT;
            else if ((state & bit << RELEASED_AT) != 0) state &= ~(bit | bit << RELEASED_AT);
        }
        return state;
    }

    private static long bit(int code) { Object key = key(code); return key == CAP ? 1 : key == ALT ? 2 : key == SYM ? 4 : 0; }

    public static long handleKeyDown(long state, int keyCode, KeyEvent event) {
        long bit = bit(keyCode);
        if (bit == 0) return state;
        if ((state & bit << RELEASED_AT) != 0) return state & ~(bit | bit << RELEASED_AT) | bit << 8;
        if ((state & bit << 8) != 0) return state & ~(bit << 8);
        return (state & (bit << PRESSED_AT | bit << USED_AT)) != 0 ? state : state | bit | bit << PRESSED_AT;
    }

    public static long handleKeyUp(long state, int keyCode, KeyEvent event) {
        long bit = bit(keyCode);
        if ((state & bit << USED_AT) != 0) return state & ~(bit | bit << USED_AT);
        return (state & bit << PRESSED_AT) != 0 ? state & ~(bit << PRESSED_AT) | bit << RELEASED_AT : state;
    }

    public long clearMetaKeyState(long state, int which) {
        for (long bit = 1; bit <= 4; bit <<= 1) {
            if ((which & bit) != 0) state &= ~(bit | bit << 8 | bit << USED_AT | bit << PRESSED_AT | bit << RELEASED_AT);
        }
        return state;
    }
}
