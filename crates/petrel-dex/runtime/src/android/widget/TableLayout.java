// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.SparseBooleanArray;
import android.view.View;
import android.view.ViewGroup;

public class TableLayout extends LinearLayout {
    public static class LayoutParams extends LinearLayout.LayoutParams {
        public LayoutParams(Context context, AttributeSet attrs) { super(context, attrs); }
        public LayoutParams() { super(MATCH_PARENT, WRAP_CONTENT); }
        public LayoutParams(int width, int height) { super(MATCH_PARENT, height); }
        public LayoutParams(int width, int height, float weight) { super(MATCH_PARENT, height, weight); }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); width = MATCH_PARENT; }
        public LayoutParams(ViewGroup.MarginLayoutParams from) { super(from); width = MATCH_PARENT; }

        protected void setBaseAttributes(TypedArray a, int width, int height) {
            this.width = MATCH_PARENT;
            this.height = a.hasValue(height) ? a.getLayoutDimension(height, "layout_height") : WRAP_CONTENT;
        }
    }

    private final SparseBooleanArray stretches = new SparseBooleanArray(), shrinks = new SparseBooleanArray(), collapsed = new SparseBooleanArray();
    private boolean allStretch, allShrink;

    public TableLayout(Context context) { this(context, null); }

    public TableLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.stretchColumns, attr.shrinkColumns, attr.collapseColumns});
        allStretch = list(a.getString(0), stretches);
        allShrink = list(a.getString(1), shrinks);
        list(a.getString(2), collapsed);
        a.recycle();
    }

    private static boolean list(String text, SparseBooleanArray out) {
        if (text == null) return false;
        if (text.startsWith("*")) return true;
        for (String one : text.split("\\s*,\\s*")) {
            try {
                out.put(Integer.parseInt(one.trim()), true);
            } catch (NumberFormatException e) {
                // Not a column.
            }
        }
        return false;
    }

    public boolean isShrinkAllColumns() { return allShrink; }
    public void setShrinkAllColumns(boolean on) { allShrink = on; requestLayout(); }
    public boolean isStretchAllColumns() { return allStretch; }
    public void setStretchAllColumns(boolean on) { allStretch = on; requestLayout(); }
    public void setColumnCollapsed(int column, boolean on) { collapsed.put(column, on); requestLayout(); }
    public boolean isColumnCollapsed(int column) { return collapsed.get(column); }
    public void setColumnStretchable(int column, boolean on) { stretches.put(column, on); requestLayout(); }
    public boolean isColumnStretchable(int column) { return allStretch || stretches.get(column); }
    public void setColumnShrinkable(int column, boolean on) { shrinks.put(column, on); requestLayout(); }
    public boolean isColumnShrinkable(int column) { return allShrink || shrinks.get(column); }

    protected void onMeasure(int width, int height) {
        int room = MeasureSpec.getSize(width) - getPaddingLeft() - getPaddingRight(), mode = MeasureSpec.getMode(width);
        int[][] found = {new int[0]};
        for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof TableRow && getChildAt(i).getVisibility() != GONE) ((TableRow) getChildAt(i)).wishes(found, Math.max(0, room));
        int[] widths = found[0];
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            if (collapsed.get(i)) widths[i] = 0;
            total += widths[i];
        }
        if (mode != MeasureSpec.UNSPECIFIED) {
            if (total > room) share(widths, room - total, false);
            else if (total < room && (mode == MeasureSpec.EXACTLY || allStretch || stretches.size() > 0)) share(widths, room - total, true);
        }
        for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof TableRow) {
            TableRow row = (TableRow) getChildAt(i);
            if (!java.util.Arrays.equals(row.widths, widths)) row.forceLayout();
            row.widths = widths;
        }
        int all = 0;
        for (int one : widths) all += one;
        if (mode != MeasureSpec.EXACTLY) {
            int wanted = Math.max(all + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth());
            for (int i = 0; i < getChildCount(); i++) if (!(getChildAt(i) instanceof TableRow) && getChildAt(i).getVisibility() != GONE) {
                measureChildWithMargins(getChildAt(i), width, 0, height, 0);
                if (getChildAt(i).getLayoutParams().width != ViewGroup.LayoutParams.MATCH_PARENT) wanted = Math.max(wanted, getChildAt(i).getMeasuredWidth());
            }
            width = MeasureSpec.makeMeasureSpec(mode == MeasureSpec.AT_MOST ? Math.min(wanted, MeasureSpec.getSize(width)) : wanted, MeasureSpec.EXACTLY);
        }
        super.onMeasure(width, height);
    }

    private void share(int[] widths, int more, boolean stretch) {
        int count = 0;
        for (int i = 0; i < widths.length; i++) if (!collapsed.get(i) && (stretch ? isColumnStretchable(i) : isColumnShrinkable(i) && widths[i] > 0)) count++;
        for (int i = 0; i < widths.length && count > 0; i++) {
            if (collapsed.get(i) || !(stretch ? isColumnStretchable(i) : isColumnShrinkable(i) && widths[i] > 0)) continue;
            int part = more / count--, now = Math.max(0, widths[i] + part);
            more -= now - widths[i];
            widths[i] = now;
        }
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LinearLayout.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
    protected LinearLayout.LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) { return new LayoutParams(from); }
    public CharSequence getAccessibilityClassName() { return "android.widget.TableLayout"; }
}
