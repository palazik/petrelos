// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.KeyEvent;

public class HorizontalScrollView extends petrel.Scrolls {
    public HorizontalScrollView(Context context) { this(context, null); }
    public HorizontalScrollView(Context context, AttributeSet attrs) { this(context, attrs, attr.horizontalScrollViewStyle); }
    public HorizontalScrollView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public HorizontalScrollView(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise, false); }

    public boolean pageScroll(int direction) { return page(direction == FOCUS_RIGHT, true); }
    public boolean fullScroll(int direction) { return toEnd(direction == FOCUS_RIGHT); }
    public boolean arrowScroll(int direction) { return page(direction == FOCUS_RIGHT, false); }
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect area) { return distance(area); }

    public boolean executeKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        return event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT ? arrowScroll(FOCUS_LEFT) : event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT && arrowScroll(FOCUS_RIGHT);
    }

    public boolean dispatchKeyEvent(KeyEvent event) { return super.dispatchKeyEvent(event) || executeKeyEvent(event); }
    public CharSequence getAccessibilityClassName() { return "android.widget.HorizontalScrollView"; }
}
