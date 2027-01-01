// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.KeyEvent;

public class ScrollView extends petrel.Scrolls {
    public ScrollView(Context context) { this(context, null); }
    public ScrollView(Context context, AttributeSet attrs) { this(context, attrs, attr.scrollViewStyle); }
    public ScrollView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public ScrollView(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise, true); }

    public boolean pageScroll(int direction) { return page(direction == FOCUS_DOWN, true); }
    public boolean fullScroll(int direction) { return toEnd(direction == FOCUS_DOWN); }
    public boolean arrowScroll(int direction) { return page(direction == FOCUS_DOWN, false); }
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect area) { return distance(area); }

    public boolean executeKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: return arrowScroll(FOCUS_UP);
            case KeyEvent.KEYCODE_DPAD_DOWN: return arrowScroll(FOCUS_DOWN);
            case KeyEvent.KEYCODE_SPACE: return pageScroll(event.isShiftPressed() ? FOCUS_UP : FOCUS_DOWN);
        }
        return false;
    }

    public boolean dispatchKeyEvent(KeyEvent event) { return super.dispatchKeyEvent(event) || executeKeyEvent(event); }
    public CharSequence getAccessibilityClassName() { return "android.widget.ScrollView"; }
}
