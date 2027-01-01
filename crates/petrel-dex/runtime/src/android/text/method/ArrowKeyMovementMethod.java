// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Layout;
import android.text.Selection;
import android.text.Spannable;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

/** Moves the cursor with the keys and the finger, and selects while shift is held. */
public class ArrowKeyMovementMethod extends BaseMovementMethod implements MovementMethod {
    private static ArrowKeyMovementMethod one;

    private static boolean selecting(Spannable text) {
        return MetaKeyKeyListener.getMetaState(text, MetaKeyKeyListener.META_SHIFT_ON) == 1 || MetaKeyKeyListener.getMetaState(text, MetaKeyKeyListener.META_SELECTING) != 0;
    }

    protected boolean handleMovementKey(TextView widget, Spannable text, int keyCode, int meta, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER && KeyEvent.metaStateHasNoModifiers(meta) && event.getAction() == KeyEvent.ACTION_DOWN
            && event.getRepeatCount() == 0 && MetaKeyKeyListener.getMetaState(text, MetaKeyKeyListener.META_SELECTING, event) != 0) return widget.showContextMenu();
        // A shift that is held right now has left no mark in the text.
        if (event != null && event.isShiftPressed() && !selecting(text)) {
            MetaKeyKeyListener.startSelecting(widget, text);
            try {
                return super.handleMovementKey(widget, text, keyCode, meta, event);
            } finally {
                MetaKeyKeyListener.stopSelecting(widget, text);
            }
        }
        return super.handleMovementKey(widget, text, keyCode, meta, event);
    }

    protected boolean left(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendLeft(text, widget.getLayout()) : Selection.moveLeft(text, widget.getLayout());
    }

    protected boolean right(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendRight(text, widget.getLayout()) : Selection.moveRight(text, widget.getLayout());
    }

    protected boolean up(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendUp(text, widget.getLayout()) : Selection.moveUp(text, widget.getLayout());
    }

    protected boolean down(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendDown(text, widget.getLayout()) : Selection.moveDown(text, widget.getLayout());
    }

    private boolean page(TextView widget, Spannable text, int way) {
        Layout layout = widget.getLayout();
        boolean select = selecting(text), moved = false;
        int goal = layout.getLineTop(layout.getLineForOffset(Selection.getSelectionEnd(text))) + way * inner(widget);
        while (true) {
            int before = Selection.getSelectionEnd(text);
            if (way < 0) up(widget, text);
            else down(widget, text);
            int now = Selection.getSelectionEnd(text);
            if (now == before) return moved;
            moved = true;
            int top = layout.getLineTop(layout.getLineForOffset(now));
            if (way < 0 ? top <= goal : top >= goal) return true;
        }
    }

    protected boolean pageUp(TextView widget, Spannable text) { return page(widget, text, -1); }
    protected boolean pageDown(TextView widget, Spannable text) { return page(widget, text, 1); }

    private static boolean to(Spannable text, int at) {
        if (selecting(text)) Selection.extendSelection(text, at);
        else Selection.setSelection(text, at);
        return true;
    }

    protected boolean top(TextView widget, Spannable text) { return to(text, 0); }
    protected boolean bottom(TextView widget, Spannable text) { return to(text, text.length()); }

    protected boolean lineStart(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendToLeftEdge(text, widget.getLayout()) : Selection.moveToLeftEdge(text, widget.getLayout());
    }

    protected boolean lineEnd(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendToRightEdge(text, widget.getLayout()) : Selection.moveToRightEdge(text, widget.getLayout());
    }

    private static WordIterator words(Spannable text) {
        WordIterator out = new WordIterator();
        int at = Selection.getSelectionEnd(text);
        out.setCharSequence(text, at, at);
        return out;
    }

    protected boolean leftWord(TextView widget, Spannable text) { return Selection.moveToPreceding(text, words(text), selecting(text)); }
    protected boolean rightWord(TextView widget, Spannable text) { return Selection.moveToFollowing(text, words(text), selecting(text)); }
    protected boolean home(TextView widget, Spannable text) { return lineStart(widget, text); }
    protected boolean end(TextView widget, Spannable text) { return lineEnd(widget, text); }

    public boolean previousParagraph(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendToParagraphStart(text) : Selection.moveToParagraphStart(text, widget.getLayout());
    }

    public boolean nextParagraph(TextView widget, Spannable text) {
        return selecting(text) ? Selection.extendToParagraphEnd(text) : Selection.moveToParagraphEnd(text, widget.getLayout());
    }

    public boolean onTouchEvent(TextView widget, Spannable text, MotionEvent event) {
        int action = event.getAction(), beforeX = -1, beforeY = -1;
        if (action == MotionEvent.ACTION_UP) {
            beforeX = Touch.getInitialScrollX(widget, text);
            beforeY = Touch.getInitialScrollY(widget, text);
        }
        boolean handled = Touch.onTouchEvent(widget, text, event);
        if (action != MotionEvent.ACTION_UP || !widget.isFocused() || widget.didTouchFocusSelect()) return handled;
        // A finger that has scrolled does not set the cursor.
        if (beforeY >= 0 && beforeY != widget.getScrollY() || beforeX >= 0 && beforeX != widget.getScrollX()) {
            widget.moveCursorToVisibleOffset();
            return true;
        }
        int at = widget.getOffsetForPosition(event.getX(), event.getY());
        to(text, at);
        MetaKeyKeyListener.adjustMetaAfterKeypress(text);
        MetaKeyKeyListener.resetLockedMeta(text);
        return true;
    }

    public boolean canSelectArbitrarily() { return true; }
    public void initialize(TextView widget, Spannable text) { Selection.setSelection(text, 0); }

    public void onTakeFocus(TextView widget, Spannable text, int direction) {
        if ((direction & (View.FOCUS_FORWARD | View.FOCUS_DOWN)) == 0) Selection.setSelection(text, text.length());
        else if (Selection.getSelectionStart(text) < 0) Selection.setSelection(text, 0);
    }

    public static MovementMethod getInstance() {
        if (one == null) one = new ArrowKeyMovementMethod();
        return one;
    }
}
