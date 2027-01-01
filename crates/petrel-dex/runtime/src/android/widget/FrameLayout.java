// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

/** Puts its children on top of each other. */
public class FrameLayout extends ViewGroup {
    private static final int[] LOOK = {attr.measureAllChildren}, PLACE = {attr.layout_gravity};
    private static final int START = Gravity.TOP | Gravity.START;

    public static class LayoutParams extends MarginLayoutParams {
        public static final int UNSPECIFIED_GRAVITY = -1;
        public int gravity = UNSPECIFIED_GRAVITY;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, PLACE);
            gravity = a.getInt(0, UNSPECIFIED_GRAVITY);
            a.recycle();
        }

        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, int gravity) { super(width, height); this.gravity = gravity; }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(MarginLayoutParams from) { super(from); }
        public LayoutParams(LayoutParams from) { super(from); gravity = from.gravity; }
    }

    private boolean all;

    public FrameLayout(Context context) { super(context); }
    public FrameLayout(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public FrameLayout(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public FrameLayout(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        all = a.getBoolean(0, false);
        a.recycle();
    }

    public void setMeasureAllChildren(boolean all) { this.all = all; }
    public boolean getMeasureAllChildren() { return all; }
    public boolean getConsiderGoneChildrenWhenMeasuring() { return all; }
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(MATCH, MATCH); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) {
        return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : from instanceof MarginLayoutParams ? new LayoutParams((MarginLayoutParams) from) : new LayoutParams(from);
    }

    protected void onMeasure(int width, int height) {
        boolean open = MeasureSpec.getMode(width) != MeasureSpec.EXACTLY || MeasureSpec.getMode(height) != MeasureSpec.EXACTLY;
        int w = 0, h = 0, state = 0, n = getChildCount();
        ArrayList<View> again = null;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (!all && child.getVisibility() == GONE) continue;
            measureChildWithMargins(child, width, 0, height, 0);
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            w = Math.max(w, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            h = Math.max(h, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            state = combineMeasuredStates(state, child.getMeasuredState());
            if (open && (lp.width == MATCH || lp.height == MATCH)) {
                if (again == null) again = new ArrayList<>(2);
                again.add(child);
            }
        }
        w = Math.max(w + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth());
        h = Math.max(h + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight());
        if (getForeground() != null) {
            w = Math.max(w, getForeground().getMinimumWidth());
            h = Math.max(h, getForeground().getMinimumHeight());
        }
        setMeasuredDimension(resolveSizeAndState(w, width, state), resolveSizeAndState(h, height, state << MEASURED_HEIGHT_STATE_SHIFT));
        if (again == null || again.size() == 1 && n == 1 && !open) return;
        // Those that fill it did not know yet how large it is.
        for (View child : again) {
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            int across = getPaddingLeft() + getPaddingRight() + lp.leftMargin + lp.rightMargin, along = getPaddingTop() + getPaddingBottom() + lp.topMargin + lp.bottomMargin;
            child.measure(lp.width == MATCH ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredWidth() - across), MeasureSpec.EXACTLY) : getChildMeasureSpec(width, across, lp.width),
                lp.height == MATCH ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredHeight() - along), MeasureSpec.EXACTLY) : getChildMeasureSpec(height, along, lp.height));
        }
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int left = getPaddingLeft(), right = r - l - getPaddingRight(), top = getPaddingTop(), bottom = b - t - getPaddingBottom();
        for (int i = 0, n = getChildCount(); i < n; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight(), gravity = Gravity.getAbsoluteGravity(lp.gravity == -1 ? START : lp.gravity, LAYOUT_DIRECTION_LTR);
            int across = gravity & Gravity.HORIZONTAL_GRAVITY_MASK, along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
            int x = across == Gravity.CENTER_HORIZONTAL ? left + (right - left - w) / 2 + lp.leftMargin - lp.rightMargin : across == Gravity.RIGHT ? right - w - lp.rightMargin : left + lp.leftMargin;
            int y = along == Gravity.CENTER_VERTICAL ? top + (bottom - top - h) / 2 + lp.topMargin - lp.bottomMargin : along == Gravity.BOTTOM ? bottom - h - lp.bottomMargin : top + lp.topMargin;
            child.layout(x, y, x + w, y + h);
        }
    }

    public boolean shouldDelayChildPressedState() { return false; }
    public CharSequence getAccessibilityClassName() { return "android.widget.FrameLayout"; }
}
