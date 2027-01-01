// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

public class TableRow extends LinearLayout {
    public static class LayoutParams extends LinearLayout.LayoutParams {
        public int column = -1, span = 1;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.layout_column, attr.layout_span});
            column = a.getInt(0, -1);
            span = Math.max(1, a.getInt(1, 1));
            a.recycle();
        }

        public LayoutParams() { super(MATCH_PARENT, WRAP_CONTENT); }
        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, float weight) { super(width, height, weight); }
        public LayoutParams(int column) { this(); this.column = column; }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(ViewGroup.MarginLayoutParams from) { super(from); }

        protected void setBaseAttributes(TypedArray a, int width, int height) {
            this.width = a.hasValue(width) ? a.getLayoutDimension(width, "layout_width") : MATCH_PARENT;
            this.height = a.hasValue(height) ? a.getLayoutDimension(height, "layout_height") : WRAP_CONTENT;
        }
    }

    /** The widths that the table has found, or null outside of one. */
    int[] widths;

    public TableRow(Context context) { super(context); }
    public TableRow(Context context, AttributeSet attrs) { super(context, attrs); }

    /** Asks each child how wide it wants to be. */
    void wishes(int[][] out, int room) {
        int column = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column >= 0) column = Math.max(column, lp.column);
            int spec = lp.width >= 0 ? MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(room, MeasureSpec.UNSPECIFIED);
            child.measure(spec, getChildMeasureSpec(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0, lp.height));
            int wide = child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
            if (column + lp.span > out[0].length) out[0] = java.util.Arrays.copyOf(out[0], column + lp.span);
            // One over many columns only makes them wider if they are too narrow for it.
            if (lp.span == 1) {
                out[0][column] = Math.max(out[0][column], wide);
            } else {
                int have = 0;
                for (int k = 0; k < lp.span; k++) have += out[0][column + k];
                for (int k = 0; k < lp.span && have < wide; k++) out[0][column + k] += (wide - have + lp.span - 1) / lp.span;
            }
            column += lp.span;
        }
    }

    private int cell(int column, int span) {
        int wide = 0;
        for (int i = column; i < column + span && i < widths.length; i++) wide += widths[i];
        return wide;
    }

    protected void onMeasure(int width, int height) {
        if (widths == null) {
            super.onMeasure(width, height);
            return;
        }
        int column = 0, high = 0, above = 0, below = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column >= 0) column = Math.max(column, lp.column);
            int room = Math.max(0, cell(column, lp.span) - lp.leftMargin - lp.rightMargin), across = lp.gravity < 0 ? 0 : lp.gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
            boolean fills = lp.width < 0 && (lp.gravity < 0 || across == Gravity.FILL_HORIZONTAL || across == 0);
            int spec = MeasureSpec.makeMeasureSpec(lp.width >= 0 ? Math.min(lp.width, room) : room, fills || lp.width >= 0 ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST);
            child.measure(spec, getChildMeasureSpec(height, getPaddingTop() + getPaddingBottom() + lp.topMargin + lp.bottomMargin, lp.height));
            high = Math.max(high, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            int base = child.getBaseline();
            if (base >= 0 && isBaselineAligned()) {
                above = Math.max(above, base + lp.topMargin);
                below = Math.max(below, child.getMeasuredHeight() - base + lp.bottomMargin);
            }
            column += lp.span;
        }
        line = above;
        high = Math.max(Math.max(high, above + below) + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight());
        setMeasuredDimension(Math.max(MeasureSpec.getMode(width) == MeasureSpec.UNSPECIFIED ? 0 : MeasureSpec.getSize(width), 0), resolveSize(high, height));
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (child.getVisibility() == GONE || lp.height != LayoutParams.MATCH_PARENT) continue;
            child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredHeight() - getPaddingTop() - getPaddingBottom() - lp.topMargin - lp.bottomMargin), MeasureSpec.EXACTLY));
        }
    }

    private int line;

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (widths == null) {
            super.onLayout(changed, l, t, r, b);
            return;
        }
        int column = 0, high = b - t - getPaddingTop() - getPaddingBottom();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column >= 0) column = Math.max(column, lp.column);
            int x = getPaddingLeft() + cell(0, column), room = cell(column, lp.span), w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            int gravity = Gravity.getAbsoluteGravity(lp.gravity < 0 ? getGravity() : lp.gravity, LAYOUT_DIRECTION_LTR), across = gravity & Gravity.HORIZONTAL_GRAVITY_MASK, along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
            if (across == Gravity.RIGHT) x += room - w - lp.rightMargin;
            else if (across == Gravity.CENTER_HORIZONTAL) x += (room - w + lp.leftMargin - lp.rightMargin) / 2;
            else x += lp.leftMargin;
            int y = getPaddingTop();
            if (along == Gravity.BOTTOM) y += high - h - lp.bottomMargin;
            else if (along == Gravity.CENTER_VERTICAL) y += (high - h + lp.topMargin - lp.bottomMargin) / 2;
            else y += child.getBaseline() >= 0 && isBaselineAligned() && lp.height != LayoutParams.MATCH_PARENT ? line - child.getBaseline() : lp.topMargin;
            child.layout(x, y, x + w, y + h);
            column += lp.span;
        }
    }

    public View getVirtualChildAt(int index) {
        int column = 0;
        for (int i = 0; i < getChildCount(); i++) {
            LayoutParams lp = (LayoutParams) getChildAt(i).getLayoutParams();
            if (lp.column >= 0) column = Math.max(column, lp.column);
            if (index >= column && index < column + lp.span) return getChildAt(i);
            column += lp.span;
        }
        return null;
    }

    public int getVirtualChildCount() {
        int column = 0;
        for (int i = 0; i < getChildCount(); i++) {
            LayoutParams lp = (LayoutParams) getChildAt(i).getLayoutParams();
            column = Math.max(column, lp.column) + lp.span;
        }
        return column;
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LinearLayout.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
    protected LinearLayout.LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) { return new LayoutParams(from); }
    public CharSequence getAccessibilityClassName() { return "android.widget.TableRow"; }
}
