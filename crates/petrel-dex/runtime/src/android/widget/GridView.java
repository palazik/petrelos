// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.GridLayoutAnimationController;

public class GridView extends AbsListView {
    public static final int NO_STRETCH = 0, STRETCH_SPACING = 1, STRETCH_COLUMN_WIDTH = 2, STRETCH_SPACING_UNIFORM = 3, AUTO_FIT = -1;
    private static final int[] LOOK = {android.R.attr.horizontalSpacing, android.R.attr.verticalSpacing, android.R.attr.stretchMode,
        android.R.attr.columnWidth, android.R.attr.numColumns, android.R.attr.gravity};

    private int columns = 1, askedColumns = AUTO_FIT, space, askedSpace, rowSpace, stretch = STRETCH_COLUMN_WIDTH, width, askedWidth;
    private int gravity = Gravity.START, margin;

    public GridView(Context context) { this(context, null); }
    public GridView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.gridViewStyle); }
    public GridView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public GridView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        setHorizontalSpacing(a.getDimensionPixelOffset(0, 0));
        setVerticalSpacing(a.getDimensionPixelOffset(1, 0));
        int mode = a.getInt(2, STRETCH_COLUMN_WIDTH);
        if (mode >= 0) setStretchMode(mode);
        int wide = a.getDimensionPixelOffset(3, -1);
        if (wide > 0) setColumnWidth(wide);
        setNumColumns(a.getInt(4, 1));
        int place = a.getInt(5, -1);
        if (place >= 0) setGravity(place);
        a.recycle();
    }

    @Override public ListAdapter getAdapter() { return mAdapter; }

    @Override public void setAdapter(ListAdapter adapter) {
        takeAdapter(adapter);
        super.setAdapter(adapter);
        adapterTaken();
    }

    @Override public void smoothScrollToPosition(int position) { super.smoothScrollToPosition(position); }
    @Override public void smoothScrollByOffset(int offset) { super.smoothScrollByOffset(offset); }

    /** Finds how many columns there are and how wide. True if they have less room than they want. */
    private boolean arrange(int room) {
        columns = askedColumns != AUTO_FIT ? askedColumns : askedWidth > 0 ? (room + askedSpace) / (askedWidth + askedSpace) : 2;
        if (columns <= 0) columns = 1;
        space = askedSpace;
        width = askedWidth;
        margin = 0;
        if (stretch == NO_STRETCH) return false;
        int left = room - columns * askedWidth - (columns - 1) * askedSpace;
        boolean small = left < 0;
        if (small) left = 0;
        if (stretch == STRETCH_COLUMN_WIDTH) {
            width = askedWidth + left / columns;
        } else if (stretch == STRETCH_SPACING) {
            space = columns > 1 ? askedSpace + left / (columns - 1) : askedSpace + left;
        } else {
            space = askedSpace + left / (columns + 1);
            margin = space;
        }
        return small;
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int widthMode = MeasureSpec.getMode(widthMeasureSpec), heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int wide = MeasureSpec.getSize(widthMeasureSpec), high = MeasureSpec.getSize(heightMeasureSpec);
        int sides = mListPadding.left + mListPadding.right;
        if (widthMode == MeasureSpec.UNSPECIFIED) wide = (width > 0 ? width : 0) + sides + getVerticalScrollbarWidth();
        boolean small = arrange(wide - sides);
        mItemCount = mAdapter == null ? 0 : mAdapter.getCount();
        int childHeight = 0;
        if (mItemCount > 0 && heightMode != MeasureSpec.EXACTLY) {
            View child = obtainView(0);
            LayoutParams params = paramsOf(child);
            params.viewType = mAdapter.getItemViewType(0);
            params.isEnabled = mAdapter.isEnabled(0);
            measureRow(child, params, MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY));
            params.spec = -1;
            childHeight = child.getMeasuredHeight();
            mRecycler.add(child, -1);
        }
        if (heightMode == MeasureSpec.UNSPECIFIED) {
            high = mListPadding.top + mListPadding.bottom + childHeight + getVerticalFadingEdgeLength() * 2;
        } else if (heightMode == MeasureSpec.AT_MOST) {
            int ours = mListPadding.top + mListPadding.bottom, rows = (mItemCount + columns - 1) / columns;
            if (rows > 0) ours += rows * childHeight + (rows - 1) * rowSpace;
            high = Math.min(high, ours);
        }
        if (widthMode == MeasureSpec.AT_MOST && askedColumns != AUTO_FIT) {
            int ours = askedColumns * width + (askedColumns - 1) * space + sides;
            if (ours > wide || small) wide |= MEASURED_STATE_TOO_SMALL;
        }
        setMeasuredDimension(wide, high);
    }

    @Override protected void layoutChildren() {
        // A measure with another width may have come last.
        arrange(getWidth() - mListPadding.left - mListPadding.right);
        super.layoutChildren();
    }

    @Override int columns() { return columns; }
    @Override int gap() { return rowSpace; }

    @Override int row(int position, int y, boolean down) {
        int start = mListPadding.left + margin, step = width + space, end = Math.min(position + columns, mItemCount), high = 0;
        int spec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), count = down ? getChildCount() : 0;
        boolean mirror = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = position; i < end; i++) {
            View child = mDataChanged ? null : mRecycler.kept(i);
            if (child == null) child = obtainView(i);
            int column = mirror ? columns - 1 - (i - position) : i - position;
            high = Math.max(high, put(child, i, count + i - position, start + column * step, y, down, spec, false));
        }
        if (down) {
            if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.CENTER_VERTICAL || (gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) {
                align(count, end - position, y, high);
            }
        } else {
            // All of them begin at the top of their row.
            align(0, end - position, y - high, high);
        }
        return high;
    }

    private void align(int from, int count, int top, int high) {
        int place = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        for (int i = from; i < from + count; i++) {
            View child = getChildAt(i);
            int free = high - child.getHeight();
            int want = top + (place == Gravity.CENTER_VERTICAL ? free / 2 : place == Gravity.BOTTOM ? free : 0);
            if (child.getTop() != want) child.offsetTopAndBottom(want - child.getTop());
        }
    }

    @Override int aside(int room) {
        int place = Gravity.getAbsoluteGravity(gravity, getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
        return place == Gravity.CENTER_HORIZONTAL ? room / 2 : place == Gravity.RIGHT ? room : 0;
    }

    @Override protected void attachLayoutAnimationParameters(View child, ViewGroup.LayoutParams params, int index, int count) {
        GridLayoutAnimationController.AnimationParameters animation = (GridLayoutAnimationController.AnimationParameters) params.layoutAnimationParameters;
        if (animation == null) params.layoutAnimationParameters = animation = new GridLayoutAnimationController.AnimationParameters();
        animation.count = count;
        animation.index = index;
        animation.columnsCount = columns;
        animation.rowsCount = count / columns;
        animation.column = index % columns;
        animation.row = index / columns;
    }

    @Override public void setSelection(int position) { super.setSelection(position); }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) { return keyMove(keyCode, event) || super.onKeyDown(keyCode, event); }

    @Override public boolean onKeyMultiple(int keyCode, int repeatCount, KeyEvent event) {
        boolean moved = false;
        while (repeatCount-- > 0 && keyMove(keyCode, event)) moved = true;
        return moved || super.onKeyMultiple(keyCode, repeatCount, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) { return super.onKeyUp(keyCode, event); }

    @Override protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
    }

    private void change() {
        if (getChildCount() > 0) {
            // The places of all views are others now.
            mDataChanged = true;
            rememberSyncState();
        }
        requestLayout();
    }

    public void setGravity(int gravity) {
        if (this.gravity == gravity) return;
        this.gravity = gravity;
        change();
    }

    public int getGravity() { return gravity; }

    public void setHorizontalSpacing(int horizontalSpacing) {
        if (horizontalSpacing == askedSpace) return;
        askedSpace = horizontalSpacing;
        change();
    }

    public int getHorizontalSpacing() { return space; }
    public int getRequestedHorizontalSpacing() { return askedSpace; }

    public void setVerticalSpacing(int verticalSpacing) {
        if (verticalSpacing == rowSpace) return;
        rowSpace = verticalSpacing;
        change();
    }

    public int getVerticalSpacing() { return rowSpace; }

    public void setStretchMode(int stretchMode) {
        if (stretchMode == stretch) return;
        stretch = stretchMode;
        change();
    }

    public int getStretchMode() { return stretch; }

    public void setColumnWidth(int columnWidth) {
        if (columnWidth == askedWidth) return;
        askedWidth = columnWidth;
        change();
    }

    public int getColumnWidth() { return width; }
    public int getRequestedColumnWidth() { return askedWidth; }

    public void setNumColumns(int numColumns) {
        if (numColumns == askedColumns) return;
        askedColumns = numColumns;
        change();
    }

    public int getNumColumns() { return columns; }

    @Override protected int computeVerticalScrollExtent() { return super.computeVerticalScrollExtent(); }
    @Override protected int computeVerticalScrollOffset() { return super.computeVerticalScrollOffset(); }
    @Override protected int computeVerticalScrollRange() { return super.computeVerticalScrollRange(); }

    @Override public CharSequence getAccessibilityClassName() { return GridView.class.getName(); }

    @Override public void onInitializeAccessibilityNodeInfoForItem(View view, int position, AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfoForItem(view, position, info);
        info.setCollectionItemInfo(AccessibilityNodeInfo.CollectionItemInfo.obtain(position / columns, 1, position % columns, 1, false, isItemChecked(position)));
    }
}
