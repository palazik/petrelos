// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class AbsoluteLayout extends ViewGroup {
    public static class LayoutParams extends ViewGroup.LayoutParams {
        public int x, y;
        public LayoutParams(int width, int height, int x, int y) { super(width, height); this.x = x; this.y = y; }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.layout_x, attr.layout_y});
            x = a.getDimensionPixelOffset(0, 0);
            y = a.getDimensionPixelOffset(1, 0);
            a.recycle();
        }
    }

    public AbsoluteLayout(Context context) { super(context); }
    public AbsoluteLayout(Context context, AttributeSet attrs) { super(context, attrs); }
    public AbsoluteLayout(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public AbsoluteLayout(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise); }

    protected void onMeasure(int width, int height) {
        measureChildren(width, height);
        int w = 0, h = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            w = Math.max(w, lp.x + child.getMeasuredWidth());
            h = Math.max(h, lp.y + child.getMeasuredHeight());
        }
        setMeasuredDimension(resolveSizeAndState(Math.max(w + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth()), width, 0),
            resolveSizeAndState(Math.max(h + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight()), height, 0));
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int x = getPaddingLeft() + lp.x, y = getPaddingTop() + lp.y;
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
        }
    }

    public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(-2, -2, 0, 0); }
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) { return new LayoutParams(from); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
    public boolean shouldDelayChildPressedState() { return false; }
}
