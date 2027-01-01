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
import java.util.Arrays;

/** Rows and columns, and children that take one or more cells. */
public class GridLayout extends ViewGroup {
    public static final int HORIZONTAL = 0, VERTICAL = 1, UNDEFINED = Integer.MIN_VALUE, ALIGN_BOUNDS = 0, ALIGN_MARGINS = 1;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    /** Where a child is in its cells: how much of the free room is before it. */
    public static class Alignment {
        final float part;
        final boolean fills, line;
        Alignment(float part, boolean fills, boolean line) { this.part = part; this.fills = fills; this.line = line; }
    }

    private static final Alignment NONE = new Alignment(0, false, false);
    public static final Alignment TOP = new Alignment(0, false, false), BOTTOM = new Alignment(1, false, false), START = new Alignment(0, false, false), END = new Alignment(1, false, false),
        LEFT = START, RIGHT = END, CENTER = new Alignment(0.5f, false, false), BASELINE = new Alignment(0, false, true), FILL = new Alignment(0, true, false);

    public static class Spec {
        final int start, size;
        final Alignment align;
        final float weight;
        Spec(int start, int size, Alignment align, float weight) { this.start = start; this.size = size; this.align = align; this.weight = weight; }
        public boolean equals(Object o) { return o instanceof Spec && ((Spec) o).start == start && ((Spec) o).size == size && ((Spec) o).align == align; }
        public int hashCode() { return start * 31 + size; }
    }

    public static Spec spec(int start, int size, Alignment align, float weight) { return new Spec(start, Math.max(1, size), align, weight); }
    public static Spec spec(int start, Alignment align, float weight) { return spec(start, 1, align, weight); }
    public static Spec spec(int start, int size, float weight) { return spec(start, size, NONE, weight); }
    public static Spec spec(int start, float weight) { return spec(start, 1, NONE, weight); }
    public static Spec spec(int start, int size, Alignment align) { return spec(start, size, align, 0); }
    public static Spec spec(int start, Alignment align) { return spec(start, 1, align, 0); }
    public static Spec spec(int start, int size) { return spec(start, size, NONE, 0); }
    public static Spec spec(int start) { return spec(start, 1, NONE, 0); }

    public static class LayoutParams extends MarginLayoutParams {
        public Spec rowSpec = spec(UNDEFINED), columnSpec = spec(UNDEFINED);
        int row, column;

        public LayoutParams(Spec row, Spec column) { super(WRAP, WRAP); rowSpec = row; columnSpec = column; }
        public LayoutParams() { super(WRAP, WRAP); }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(MarginLayoutParams from) { super(from); }
        public LayoutParams(LayoutParams from) { super(from); rowSpec = from.rowSpec; columnSpec = from.columnSpec; }

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.layout_row, attr.layout_rowSpan, attr.layout_rowWeight, attr.layout_column, attr.layout_columnSpan, attr.layout_columnWeight, attr.layout_gravity});
            int gravity = a.getInt(6, 0);
            rowSpec = spec(a.getInt(0, UNDEFINED), a.getInt(1, 1), along(gravity), a.getFloat(2, 0));
            columnSpec = spec(a.getInt(3, UNDEFINED), a.getInt(4, 1), across(gravity), a.getFloat(5, 0));
            a.recycle();
        }

        private static Alignment across(int gravity) {
            int g = Gravity.getAbsoluteGravity(gravity, LAYOUT_DIRECTION_LTR) & Gravity.HORIZONTAL_GRAVITY_MASK;
            return g == Gravity.LEFT ? LEFT : g == Gravity.RIGHT ? RIGHT : g == Gravity.CENTER_HORIZONTAL ? CENTER : g == Gravity.FILL_HORIZONTAL ? FILL : NONE;
        }

        private static Alignment along(int gravity) {
            int g = gravity & Gravity.VERTICAL_GRAVITY_MASK;
            return g == Gravity.TOP ? TOP : g == Gravity.BOTTOM ? BOTTOM : g == Gravity.CENTER_VERTICAL ? CENTER : g == Gravity.FILL_VERTICAL ? FILL : NONE;
        }

        public void setGravity(int gravity) {
            rowSpec = new Spec(rowSpec.start, rowSpec.size, along(gravity), rowSpec.weight);
            columnSpec = new Spec(columnSpec.start, columnSpec.size, across(gravity), columnSpec.weight);
        }

        protected void setBaseAttributes(TypedArray a, int width, int height) {
            this.width = a.hasValue(width) ? a.getLayoutDimension(width, "layout_width") : WRAP;
            this.height = a.hasValue(height) ? a.getLayoutDimension(height, "layout_height") : WRAP;
        }
    }

    private int orientation, rows = UNDEFINED, columns = UNDEFINED, mode = ALIGN_MARGINS;
    private boolean margins, rowOrder = true, columnOrder = true;
    private int[] xs = {0}, ys = {0};

    public GridLayout(Context context) { this(context, null); }
    public GridLayout(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public GridLayout(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public GridLayout(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.orientation, attr.rowCount, attr.columnCount, attr.useDefaultMargins, attr.alignmentMode}, style, otherwise);
        orientation = a.getInt(0, HORIZONTAL);
        rows = a.getInt(1, UNDEFINED);
        columns = a.getInt(2, UNDEFINED);
        margins = a.getBoolean(3, false);
        mode = a.getInt(4, ALIGN_MARGINS);
        a.recycle();
    }

    public int getOrientation() { return orientation; }
    public void setOrientation(int way) { orientation = way; requestLayout(); }
    public int getRowCount() { place(); return Math.max(rows, rowsUsed); }
    public void setRowCount(int count) { rows = count; requestLayout(); }
    public int getColumnCount() { place(); return Math.max(columns, columnsUsed); }
    public void setColumnCount(int count) { columns = count; requestLayout(); }
    public boolean getUseDefaultMargins() { return margins; }
    public void setUseDefaultMargins(boolean on) { margins = on; requestLayout(); }
    public int getAlignmentMode() { return mode; }
    public void setAlignmentMode(int mode) { this.mode = mode; requestLayout(); }
    public boolean isRowOrderPreserved() { return rowOrder; }
    public void setRowOrderPreserved(boolean on) { rowOrder = on; }
    public boolean isColumnOrderPreserved() { return columnOrder; }
    public void setColumnOrderPreserved(boolean on) { columnOrder = on; }

    private int rowsUsed, columnsUsed;

    /** Finds a place for those that do not say where they want to be: the next free one. */
    private void place() {
        boolean across = orientation == HORIZONTAL;
        int most = across ? columns : rows, major = 0, minor = 0;
        int[] filled = new int[most == UNDEFINED ? 0 : most];
        rowsUsed = columnsUsed = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Spec one = across ? lp.rowSpec : lp.columnSpec, two = across ? lp.columnSpec : lp.rowSpec;
            int size = filled.length > 0 ? Math.min(two.size, filled.length) : two.size;
            if (one.start != UNDEFINED) major = one.start;
            if (two.start != UNDEFINED) minor = two.start;
            if (filled.length > 0 && (one.start == UNDEFINED || two.start == UNDEFINED)) {
                while (!free(filled, major, minor, minor + size)) {
                    if (two.start != UNDEFINED) {
                        major++;
                    } else if (minor + size <= filled.length) {
                        minor++;
                    } else {
                        minor = 0;
                        major++;
                    }
                }
            }
            for (int k = minor; k < minor + size && k < filled.length; k++) filled[k] = major + one.size;
            lp.row = across ? major : minor;
            lp.column = across ? minor : major;
            rowsUsed = Math.max(rowsUsed, lp.row + lp.rowSpec.size);
            columnsUsed = Math.max(columnsUsed, lp.column + lp.columnSpec.size);
            minor += size;
        }
    }

    private static boolean free(int[] filled, int major, int from, int to) {
        if (to > filled.length) return false;
        for (int i = from; i < to; i++) if (filled[i] > major) return false;
        return true;
    }

    private int margin(View child, LayoutParams lp, boolean across, boolean before) {
        int own = across ? before ? lp.leftMargin : lp.rightMargin : before ? lp.topMargin : lp.bottomMargin;
        return own == 0 && margins && !(child instanceof Space) ? Math.round(4 * getResources().getDisplayMetrics().density) : own;
    }

    private int around(View child, LayoutParams lp, boolean across) { return margin(child, lp, across, true) + margin(child, lp, across, false); }
    private static boolean fills(Spec spec, int size) { return spec.align.fills || size == MATCH || spec.weight > 0 && spec.align == NONE; }

    /** The widths of the columns, or the heights of the rows. */
    private int[] sizes(boolean across, int spec) {
        int count = across ? Math.max(columns, columnsUsed) : Math.max(rows, rowsUsed);
        count = Math.max(0, count);
        int[] out = new int[count];
        float[] weights = new float[count];
        ArrayList<View> wide = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Spec one = across ? lp.columnSpec : lp.rowSpec;
            int at = across ? lp.column : lp.row;
            if (one.size > 1) {
                wide.add(child);
                continue;
            }
            out[at] = Math.max(out[at], (across ? child.getMeasuredWidth() : child.getMeasuredHeight()) + around(child, lp, across));
            weights[at] = Math.max(weights[at], one.weight);
        }
        for (View child : wide) {
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Spec one = across ? lp.columnSpec : lp.rowSpec;
            int at = across ? lp.column : lp.row, end = Math.min(count, at + one.size), have = 0, wanted = (across ? child.getMeasuredWidth() : child.getMeasuredHeight()) + around(child, lp, across);
            float heavy = 0;
            for (int i = at; i < end; i++) {
                have += out[i];
                heavy += weights[i];
            }
            if (one.weight > 0 && heavy == 0) for (int i = at; i < end; i++) weights[i] = one.weight / (end - at);
            for (int i = at, left = end - at; i < end && have < wanted; i++, left--) {
                int more = (wanted - have + left - 1) / left;
                out[i] += more;
                have += more;
            }
        }
        int total = 0, padding = across ? getPaddingLeft() + getPaddingRight() : getPaddingTop() + getPaddingBottom();
        float sum = 0;
        for (int i = 0; i < count; i++) {
            total += out[i];
            sum += weights[i];
        }
        int rest = MeasureSpec.getSize(spec) - padding - total;
        if (sum > 0 && MeasureSpec.getMode(spec) != MeasureSpec.UNSPECIFIED) {
            for (int i = 0; i < count; i++) {
                if (weights[i] == 0) continue;
                int more = Math.round(rest * weights[i] / sum);
                out[i] = Math.max(0, out[i] + more);
                rest -= more;
                sum -= weights[i];
            }
        }
        return out;
    }

    private static int[] ends(int[] sizes) {
        int[] out = new int[sizes.length + 1];
        for (int i = 0; i < sizes.length; i++) out[i + 1] = out[i] + sizes[i];
        return out;
    }

    protected void onMeasure(int width, int height) {
        place();
        int across = getPaddingLeft() + getPaddingRight(), along = getPaddingTop() + getPaddingBottom();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            // With a weight the wish does not count, only the share.
            int w = lp.width == MATCH ? WRAP : lp.width, h = lp.height == MATCH ? WRAP : lp.height;
            child.measure(getChildMeasureSpec(width, across + around(child, lp, true), w), getChildMeasureSpec(height, along + around(child, lp, false), h));
        }
        xs = ends(sizes(true, width));
        // What is as wide as its cells may become higher by that.
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int cell = xs[Math.min(xs.length - 1, lp.column + lp.columnSpec.size)] - xs[lp.column] - around(child, lp, true);
            if (!fills(lp.columnSpec, lp.width) && child.getMeasuredWidth() <= cell) continue;
            child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, cell), MeasureSpec.EXACTLY), getChildMeasureSpec(height, along + around(child, lp, false), lp.height == MATCH ? WRAP : lp.height));
        }
        ys = ends(sizes(false, height));
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int cell = ys[Math.min(ys.length - 1, lp.row + lp.rowSpec.size)] - ys[lp.row] - around(child, lp, false);
            if (fills(lp.rowSpec, lp.height)) child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, cell), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(resolveSizeAndState(Math.max(xs[xs.length - 1] + across, getSuggestedMinimumWidth()), width, 0),
            resolveSizeAndState(Math.max(ys[ys.length - 1] + along, getSuggestedMinimumHeight()), height, 0));
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int[] lines = new int[Math.max(1, ys.length)];
        Arrays.fill(lines, 0);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (child.getVisibility() != GONE && lp.rowSpec.align.line) lines[lp.row] = Math.max(lines[lp.row], child.getBaseline() + margin(child, lp, false, true));
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight(), left = margin(child, lp, true, true), top = margin(child, lp, false, true);
            int freeX = xs[Math.min(xs.length - 1, lp.column + lp.columnSpec.size)] - xs[lp.column] - around(child, lp, true) - w;
            int freeY = ys[Math.min(ys.length - 1, lp.row + lp.rowSpec.size)] - ys[lp.row] - around(child, lp, false) - h;
            int x = getPaddingLeft() + xs[lp.column] + left + Math.round(freeX * lp.columnSpec.align.part);
            int y = getPaddingTop() + ys[lp.row] + (lp.rowSpec.align.line && child.getBaseline() >= 0 ? lines[lp.row] - child.getBaseline() : top + Math.round(freeY * lp.rowSpec.align.part));
            child.layout(x, y, x + w, y + h);
        }
    }

    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(); }
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }

    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) {
        return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : from instanceof MarginLayoutParams ? new LayoutParams((MarginLayoutParams) from) : new LayoutParams(from);
    }

    public CharSequence getAccessibilityClassName() { return "android.widget.GridLayout"; }
}
