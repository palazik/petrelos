// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Layout;
import android.text.Spannable;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.TextView;

/** Knows what the keys mean, and how a text scrolls. */
public class BaseMovementMethod implements MovementMethod {
    public boolean canSelectArbitrarily() { return false; }
    public void initialize(TextView widget, Spannable text) {}

    public boolean onKeyDown(TextView widget, Spannable text, int keyCode, KeyEvent event) {
        boolean handled = handleMovementKey(widget, text, keyCode, getMovementMetaState(text, event), event);
        if (handled) {
            MetaKeyKeyListener.adjustMetaAfterKeypress(text);
            MetaKeyKeyListener.resetLockedMeta(text);
        }
        return handled;
    }

    public boolean onKeyOther(TextView widget, Spannable text, KeyEvent event) {
        int code = event.getKeyCode(), times = event.getRepeatCount();
        if (code == KeyEvent.KEYCODE_UNKNOWN || event.getAction() != KeyEvent.ACTION_MULTIPLE) return false;
        int meta = getMovementMetaState(text, event);
        boolean handled = false;
        for (int i = 0; i < times && handleMovementKey(widget, text, code, meta, event); i++) handled = true;
        if (handled) {
            MetaKeyKeyListener.adjustMetaAfterKeypress(text);
            MetaKeyKeyListener.resetLockedMeta(text);
        }
        return handled;
    }

    public boolean onKeyUp(TextView widget, Spannable text, int keyCode, KeyEvent event) { return false; }
    public void onTakeFocus(TextView widget, Spannable text, int direction) {}
    public boolean onTouchEvent(TextView widget, Spannable text, MotionEvent event) { return false; }
    public boolean onTrackballEvent(TextView widget, Spannable text, MotionEvent event) { return false; }

    public boolean onGenericMotionEvent(TextView widget, Spannable text, MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_SCROLL) return false;
        float down = -event.getAxisValue(MotionEvent.AXIS_VSCROLL), right = event.getAxisValue(MotionEvent.AXIS_HSCROLL);
        boolean handled = false;
        if (right != 0) handled = right < 0 ? scrollLeft(widget, text, (int) Math.ceil(-right)) : scrollRight(widget, text, (int) Math.ceil(right));
        if (down != 0) handled |= down < 0 ? scrollUp(widget, text, (int) Math.ceil(-down)) : scrollDown(widget, text, (int) Math.ceil(down));
        return handled;
    }

    /** What is held besides the key, without shift: that selects. */
    protected int getMovementMetaState(Spannable text, KeyEvent event) {
        int meta = MetaKeyKeyListener.getMetaState(text, event)
            & ~(MetaKeyKeyListener.META_CAP_LOCKED | MetaKeyKeyListener.META_ALT_LOCKED | MetaKeyKeyListener.META_SYM_LOCKED | MetaKeyKeyListener.META_SELECTING);
        return KeyEvent.normalizeMetaState(meta) & ~(KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON | KeyEvent.META_SHIFT_RIGHT_ON);
    }

    protected boolean handleMovementKey(TextView widget, Spannable text, int keyCode, int meta, KeyEvent event) {
        boolean plain = KeyEvent.metaStateHasNoModifiers(meta), ctrl = KeyEvent.metaStateHasModifiers(meta, KeyEvent.META_CTRL_ON),
            alt = KeyEvent.metaStateHasModifiers(meta, KeyEvent.META_ALT_ON);
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return plain ? left(widget, text) : ctrl ? leftWord(widget, text) : alt && lineStart(widget, text);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return plain ? right(widget, text) : ctrl ? rightWord(widget, text) : alt && lineEnd(widget, text);
            case KeyEvent.KEYCODE_DPAD_UP: return plain ? up(widget, text) : ctrl ? previousParagraph(widget, text) : alt && top(widget, text);
            case KeyEvent.KEYCODE_DPAD_DOWN: return plain ? down(widget, text) : ctrl ? nextParagraph(widget, text) : alt && bottom(widget, text);
            case KeyEvent.KEYCODE_PAGE_UP: return plain ? pageUp(widget, text) : alt && top(widget, text);
            case KeyEvent.KEYCODE_PAGE_DOWN: return plain ? pageDown(widget, text) : alt && bottom(widget, text);
            case KeyEvent.KEYCODE_MOVE_HOME: return plain ? home(widget, text) : ctrl && top(widget, text);
            case KeyEvent.KEYCODE_MOVE_END: return plain ? end(widget, text) : ctrl && bottom(widget, text);
            default: return false;
        }
    }

    protected boolean left(TextView widget, Spannable text) { return false; }
    protected boolean right(TextView widget, Spannable text) { return false; }
    protected boolean up(TextView widget, Spannable text) { return false; }
    protected boolean down(TextView widget, Spannable text) { return false; }
    protected boolean pageUp(TextView widget, Spannable text) { return false; }
    protected boolean pageDown(TextView widget, Spannable text) { return false; }
    protected boolean top(TextView widget, Spannable text) { return false; }
    protected boolean bottom(TextView widget, Spannable text) { return false; }
    protected boolean lineStart(TextView widget, Spannable text) { return false; }
    protected boolean lineEnd(TextView widget, Spannable text) { return false; }
    protected boolean leftWord(TextView widget, Spannable text) { return false; }
    protected boolean rightWord(TextView widget, Spannable text) { return false; }
    protected boolean home(TextView widget, Spannable text) { return false; }
    protected boolean end(TextView widget, Spannable text) { return false; }
    public boolean previousParagraph(TextView widget, Spannable text) { return false; }
    public boolean nextParagraph(TextView widget, Spannable text) { return false; }

    static int inner(TextView widget) { return widget.getHeight() - widget.getTotalPaddingTop() - widget.getTotalPaddingBottom(); }
    private static int across(TextView widget) { return widget.getWidth() - widget.getTotalPaddingLeft() - widget.getTotalPaddingRight(); }
    private static int first(TextView widget) { return widget.getLayout().getLineForVertical(widget.getScrollY()); }
    private static int last(TextView widget) { return widget.getLayout().getLineForVertical(widget.getScrollY() + inner(widget)); }
    private static int step(TextView widget) { return (int) Math.ceil(widget.getPaint().getFontSpacing()); }

    private static int leftmost(TextView widget) {
        Layout layout = widget.getLayout();
        int out = Integer.MAX_VALUE;
        for (int line = first(widget), end = last(widget); line <= end; line++) out = Math.min(out, (int) Math.floor(layout.getLineLeft(line)));
        return out;
    }

    private static int rightmost(TextView widget) {
        Layout layout = widget.getLayout();
        int out = Integer.MIN_VALUE;
        for (int line = first(widget), end = last(widget); line <= end; line++) out = Math.max(out, (int) Math.ceil(layout.getLineRight(line)));
        return out;
    }

    protected boolean scrollLeft(TextView widget, Spannable text, int amount) {
        int least = leftmost(widget), now = widget.getScrollX();
        if (now <= least) return false;
        widget.scrollTo(Math.max(now - step(widget) * amount, least), widget.getScrollY());
        return true;
    }

    protected boolean scrollRight(TextView widget, Spannable text, int amount) {
        int most = rightmost(widget) - across(widget), now = widget.getScrollX();
        if (now >= most) return false;
        widget.scrollTo(Math.min(now + step(widget) * amount, most), widget.getScrollY());
        return true;
    }

    private static boolean to(TextView widget, int y) {
        int most = Math.max(0, widget.getLayout().getHeight() - inner(widget)), to = Math.max(0, Math.min(most, y));
        if (to == widget.getScrollY()) return false;
        Touch.scrollTo(widget, widget.getLayout(), widget.getScrollX(), to);
        return true;
    }

    protected boolean scrollUp(TextView widget, Spannable text, int amount) {
        Layout layout = widget.getLayout();
        int y = widget.getScrollY(), line = layout.getLineForVertical(y);
        if (layout.getLineTop(line) == y) line--;
        return line >= 0 && to(widget, layout.getLineTop(Math.max(0, line - amount + 1)));
    }

    protected boolean scrollDown(TextView widget, Spannable text, int amount) {
        Layout layout = widget.getLayout();
        int bottom = widget.getScrollY() + inner(widget), line = layout.getLineForVertical(bottom), end = layout.getLineCount() - 1;
        if (layout.getLineTop(line + 1) < bottom + 1) line++;
        return line <= end && to(widget, layout.getLineTop(Math.min(line + amount - 1, end) + 1) - inner(widget));
    }

    protected boolean scrollPageUp(TextView widget, Spannable text) {
        Layout layout = widget.getLayout();
        return to(widget, layout.getLineTop(layout.getLineForVertical(widget.getScrollY() - inner(widget))));
    }

    protected boolean scrollPageDown(TextView widget, Spannable text) {
        Layout layout = widget.getLayout();
        int line = layout.getLineForVertical(widget.getScrollY() + 2 * inner(widget));
        return to(widget, layout.getLineTop(line + 1) - inner(widget));
    }

    protected boolean scrollTop(TextView widget, Spannable text) { return to(widget, 0); }
    protected boolean scrollBottom(TextView widget, Spannable text) { return to(widget, widget.getLayout().getHeight()); }

    protected boolean scrollLineStart(TextView widget, Spannable text) {
        int least = leftmost(widget);
        if (widget.getScrollX() <= least) return false;
        widget.scrollTo(least, widget.getScrollY());
        return true;
    }

    protected boolean scrollLineEnd(TextView widget, Spannable text) {
        int most = rightmost(widget) - across(widget);
        if (widget.getScrollX() >= most) return false;
        widget.scrollTo(most, widget.getScrollY());
        return true;
    }
}
