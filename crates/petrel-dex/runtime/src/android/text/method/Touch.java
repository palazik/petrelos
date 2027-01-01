// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.Layout;
import android.text.NoCopySpan;
import android.text.Spannable;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;

/** Lets a finger pull a text. */
public class Touch {
    private static final class Pull implements NoCopySpan {
        float x, y;
        final int scrollX, scrollY;
        boolean far, used;

        Pull(float x, float y, int scrollX, int scrollY) {
            this.x = x;
            this.y = y;
            this.scrollX = scrollX;
            this.scrollY = scrollY;
        }
    }

    private Touch() {}

    /** Scrolls, but not further to the sides than the lines that are seen then go. */
    public static void scrollTo(TextView widget, Layout layout, int x, int y) {
        int high = widget.getHeight() - widget.getTotalPaddingTop() - widget.getTotalPaddingBottom();
        int wide = widget.getWidth() - widget.getTotalPaddingLeft() - widget.getTotalPaddingRight();
        int top = layout.getLineForVertical(y), bottom = layout.getLineForVertical(y + high);
        int left = Integer.MAX_VALUE, right = 0;
        for (int i = top; i <= bottom; i++) {
            left = (int) Math.min(left, layout.getLineLeft(i));
            right = (int) Math.max(right, layout.getLineRight(i));
        }
        int real = right - left;
        if (real < wide) {
            Layout.Alignment align = layout.getParagraphAlignment(top);
            boolean toLeft = layout.getParagraphDirection(top) > 0;
            x = align == Layout.Alignment.ALIGN_CENTER ? left - (wide - real) / 2
                : toLeft == (align == Layout.Alignment.ALIGN_OPPOSITE) ? left - (wide - real) : left;
        } else {
            x = Math.max(left, Math.min(x, right - wide));
        }
        widget.scrollTo(x, y);
    }

    public static boolean onTouchEvent(TextView widget, Spannable text, MotionEvent event) {
        Pull[] pulls;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (Pull old : text.getSpans(0, text.length(), Pull.class)) text.removeSpan(old);
                text.setSpan(new Pull(event.getX(), event.getY(), widget.getScrollX(), widget.getScrollY()), 0, 0, Spannable.SPAN_MARK_MARK);
                return true;
            case MotionEvent.ACTION_UP:
                pulls = text.getSpans(0, text.length(), Pull.class);
                for (Pull old : pulls) text.removeSpan(old);
                return pulls.length > 0 && pulls[0].used;
            case MotionEvent.ACTION_MOVE: {
                pulls = text.getSpans(0, text.length(), Pull.class);
                if (pulls.length == 0) return false;
                Pull pull = pulls[0];
                int slop = ViewConfiguration.get(widget.getContext()).getScaledTouchSlop();
                if (!pull.far && (Math.abs(event.getX() - pull.x) >= slop || Math.abs(event.getY() - pull.y) >= slop)) pull.far = true;
                if (!pull.far) return false;
                pull.used = true;
                float dx = pull.x - event.getX(), dy = pull.y - event.getY();
                pull.x = event.getX();
                pull.y = event.getY();
                int oldX = widget.getScrollX(), oldY = widget.getScrollY();
                Layout layout = widget.getLayout();
                int padding = widget.getTotalPaddingTop() + widget.getTotalPaddingBottom();
                int y = Math.max(0, Math.min(oldY + (int) dy, layout.getHeight() - (widget.getHeight() - padding)));
                scrollTo(widget, layout, oldX + (int) dx, Math.max(0, y));
                if (oldX != widget.getScrollX() || oldY != widget.getScrollY()) widget.cancelLongPress();
                return true;
            }
            default: return false;
        }
    }

    private static Pull pull(Spannable text) {
        Pull[] pulls = text.getSpans(0, text.length(), Pull.class);
        return pulls.length > 0 ? pulls[0] : null;
    }

    public static int getInitialScrollX(TextView widget, Spannable text) { Pull pull = pull(text); return pull == null ? -1 : pull.scrollX; }
    public static int getInitialScrollY(TextView widget, Spannable text) { Pull pull = pull(text); return pull == null ? -1 : pull.scrollY; }
}
