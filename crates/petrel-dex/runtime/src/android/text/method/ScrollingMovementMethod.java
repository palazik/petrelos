// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Layout;
import android.text.Spannable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

public class ScrollingMovementMethod extends BaseMovementMethod implements MovementMethod {
    private static ScrollingMovementMethod one;

    protected boolean left(TextView widget, Spannable text) { return scrollLeft(widget, text, 1); }
    protected boolean right(TextView widget, Spannable text) { return scrollRight(widget, text, 1); }
    protected boolean up(TextView widget, Spannable text) { return scrollUp(widget, text, 1); }
    protected boolean down(TextView widget, Spannable text) { return scrollDown(widget, text, 1); }
    protected boolean pageUp(TextView widget, Spannable text) { return scrollPageUp(widget, text); }
    protected boolean pageDown(TextView widget, Spannable text) { return scrollPageDown(widget, text); }
    protected boolean top(TextView widget, Spannable text) { return scrollTop(widget, text); }
    protected boolean bottom(TextView widget, Spannable text) { return scrollBottom(widget, text); }
    protected boolean lineStart(TextView widget, Spannable text) { return scrollLineStart(widget, text); }
    protected boolean lineEnd(TextView widget, Spannable text) { return scrollLineEnd(widget, text); }
    protected boolean home(TextView widget, Spannable text) { return top(widget, text); }
    protected boolean end(TextView widget, Spannable text) { return bottom(widget, text); }
    public boolean onTouchEvent(TextView widget, Spannable text, MotionEvent event) { return Touch.onTouchEvent(widget, text, event); }

    public void onTakeFocus(TextView widget, Spannable text, int direction) {
        Layout layout = widget.getLayout();
        if (layout != null && (direction & View.FOCUS_FORWARD) != 0) widget.scrollTo(widget.getScrollX(), layout.getLineTop(0));
        if (layout != null && (direction & View.FOCUS_BACKWARD) != 0) {
            widget.scrollTo(widget.getScrollX(), Math.max(0, layout.getLineTop(layout.getLineCount()) - inner(widget)));
        }
    }

    public static MovementMethod getInstance() {
        if (one == null) one = new ScrollingMovementMethod();
        return one;
    }
}
