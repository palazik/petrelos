// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

/** The list in a popup. It acts as if it had the focus, which the text field keeps. */
class DropDownListView extends ListView {
    private final boolean hijack;
    private boolean hidden;
    private View pointed;

    DropDownListView(Context context, boolean hijackFocus) {
        super(context, null, android.R.attr.dropDownListViewStyle);
        hijack = hijackFocus;
        setCacheColorHint(0);
        setDivider(null);
    }

    /** No selection until a key asks for it. */
    void setListSelectionHidden(boolean hidden) { this.hidden = hidden; }

    @Override public boolean isInTouchMode() { return hijack && hidden || super.isInTouchMode(); }
    @Override public boolean hasWindowFocus() { return hijack || super.hasWindowFocus(); }
    @Override public boolean isFocused() { return hijack || super.isFocused(); }
    @Override public boolean hasFocus() { return hijack || super.hasFocus(); }

    /** A finger that began on the button which opened this. True while it matters here. */
    boolean forwarded(MotionEvent event) {
        int action = event.getActionMasked(), position = pointToPosition((int) event.getX(), (int) event.getY());
        View child = position < 0 || !mAdapter.isEnabled(position) ? null : getChildAt(position - mFirstPosition);
        if (pointed != null && pointed != child) pointed.setPressed(false);
        pointed = child;
        boolean up = action == MotionEvent.ACTION_UP, over = up || action == MotionEvent.ACTION_CANCEL;
        if (child == null || over) {
            if (child != null) child.setPressed(false);
            setPressed(false);
            pointed = null;
            mSelectorRect.setEmpty();
            invalidate();
        } else {
            child.setPressed(true);
            setPressed(true);
            positionSelector(position, child);
            if (mSelector != null) {
                mSelector.setState(getDrawableState());
                mSelector.setHotspot(event.getX(), event.getY());
            }
        }
        if (up && child != null) performItemClick(child, position, mAdapter.getItemId(position));
        return !over;
    }
}
