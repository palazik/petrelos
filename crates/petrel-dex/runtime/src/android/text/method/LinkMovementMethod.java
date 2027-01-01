// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Layout;
import android.text.NoCopySpan;
import android.text.Selection;
import android.text.Spannable;
import android.text.style.ClickableSpan;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

/** Follows the link that is touched, or goes from one to the next with the keys. */
public class LinkMovementMethod extends ScrollingMovementMethod {
    private static final int CLICK = 0, UP = 1, DOWN = 2;
    private static final Object FROM_BELOW = new NoCopySpan.Concrete();
    private static LinkMovementMethod one;

    public boolean canSelectArbitrarily() { return true; }

    protected boolean handleMovementKey(TextView widget, Spannable text, int keyCode, int meta, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) && KeyEvent.metaStateHasNoModifiers(meta)
            && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && action(CLICK, widget, text)) return true;
        return super.handleMovementKey(widget, text, keyCode, meta, event);
    }

    protected boolean up(TextView widget, Spannable text) { return action(UP, widget, text) || super.up(widget, text); }
    protected boolean down(TextView widget, Spannable text) { return action(DOWN, widget, text) || super.down(widget, text); }
    protected boolean left(TextView widget, Spannable text) { return action(UP, widget, text) || super.left(widget, text); }
    protected boolean right(TextView widget, Spannable text) { return action(DOWN, widget, text) || super.right(widget, text); }

    /** Only among what can be seen now. */
    private boolean action(int what, TextView widget, Spannable text) {
        Layout layout = widget.getLayout();
        int top = widget.getScrollY(), bottom = top + inner(widget);
        int first = layout.getLineStart(layout.getLineForVertical(top)), last = layout.getLineEnd(layout.getLineForVertical(bottom));
        ClickableSpan[] links = text.getSpans(first, last, ClickableSpan.class);
        int a = Selection.getSelectionStart(text), b = Selection.getSelectionEnd(text), from = Math.min(a, b), to = Math.max(a, b);
        if (from < 0 && text.getSpanStart(FROM_BELOW) >= 0) from = to = text.length();
        if (from > last) from = to = Integer.MAX_VALUE;
        if (to < first) from = to = -1;
        if (what == CLICK) {
            if (from == to) return false;
            ClickableSpan[] link = text.getSpans(from, to, ClickableSpan.class);
            if (link.length != 1) return false;
            link[0].onClick(widget);
            return true;
        }
        int bestFrom = what == UP ? -1 : Integer.MAX_VALUE, bestTo = bestFrom;
        for (ClickableSpan link : links) {
            int start = text.getSpanStart(link), end = text.getSpanEnd(link);
            if (what == UP ? (end < to || from == to) && end > bestTo : (start > from || from == to) && start < bestFrom) {
                bestFrom = start;
                bestTo = end;
            }
        }
        if (what == UP ? bestFrom < 0 : bestTo == Integer.MAX_VALUE) return false;
        Selection.setSelection(text, what == UP ? bestTo : bestFrom, what == UP ? bestFrom : bestTo);
        return true;
    }

    public boolean onTouchEvent(TextView widget, Spannable text, MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_DOWN) {
            float x = event.getX() - widget.getTotalPaddingLeft() + widget.getScrollX();
            int y = (int) event.getY() - widget.getTotalPaddingTop() + widget.getScrollY();
            Layout layout = widget.getLayout();
            int line = layout.getLineForVertical(y), at = layout.getOffsetForHorizontal(line, x);
            boolean inside = y >= 0 && y < layout.getHeight() && x >= layout.getLineLeft(line) && x <= layout.getLineRight(line);
            ClickableSpan[] links = inside ? text.getSpans(at, at, ClickableSpan.class) : new ClickableSpan[0];
            if (links.length != 0) {
                if (action == MotionEvent.ACTION_UP) links[0].onClick(widget);
                else Selection.setSelection(text, text.getSpanStart(links[0]), text.getSpanEnd(links[0]));
                return true;
            }
            Selection.removeSelection(text);
        }
        return super.onTouchEvent(widget, text, event);
    }

    public void initialize(TextView widget, Spannable text) {
        Selection.removeSelection(text);
        text.removeSpan(FROM_BELOW);
    }

    public void onTakeFocus(TextView widget, Spannable text, int direction) {
        Selection.removeSelection(text);
        if ((direction & View.FOCUS_BACKWARD) != 0) text.setSpan(FROM_BELOW, 0, 0, Spannable.SPAN_POINT_POINT);
        else text.removeSpan(FROM_BELOW);
    }

    public static MovementMethod getInstance() {
        if (one == null) one = new LinkMovementMethod();
        return one;
    }
}
