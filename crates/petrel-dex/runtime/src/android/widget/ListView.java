// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import petrel.Looks;

public class ListView extends AbsListView {
    public class FixedViewInfo {
        public View view;
        public Object data;
        public boolean isSelectable;
    }

    /** For `measureHeightOfChildren`: up to the last row. */
    static final int NO_POSITION = -1;
    private static final int[] LOOK = {android.R.attr.divider, android.R.attr.dividerHeight, android.R.attr.headerDividersEnabled,
        android.R.attr.footerDividersEnabled, android.R.attr.overScrollHeader, android.R.attr.overScrollFooter, android.R.attr.entries};

    private ArrayList<FixedViewInfo> headers = new ArrayList<>(), footers = new ArrayList<>();
    private Drawable divider, overHeader, overFooter;
    private int dividerHeight;
    private boolean dividerOpaque, headerDividers, footerDividers, childrenFocus, cacheOpaque;
    private Paint blank;

    public ListView(Context context) { this(context, null); }
    public ListView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.listViewStyle); }
    public ListView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        CharSequence[] entries = a.getTextArray(6);
        if (entries != null) setAdapter(new ArrayAdapter<CharSequence>(context, android.R.layout.simple_list_item_1, entries));
        Drawable d = a.getDrawable(0);
        if (d == null && !Looks.said(attrs, android.R.attr.divider)) d = Looks.picture(context, "divider");
        if (d != null) setDivider(d);
        Drawable header = a.getDrawable(4), footer = a.getDrawable(5);
        if (header != null) setOverscrollHeader(header);
        if (footer != null) setOverscrollFooter(footer);
        if (a.hasValue(1)) {
            int height = a.getDimensionPixelSize(1, 0);
            if (height != 0) setDividerHeight(height);
        }
        headerDividers = a.getBoolean(2, true);
        footerDividers = a.getBoolean(3, true);
        a.recycle();
    }

    public int getMaxScrollAmount() { return (int) (0.33f * getHeight()); }

    // ---- Headers and footers

    private FixedViewInfo fixed(View view, Object data, boolean selectable) {
        FixedViewInfo info = new FixedViewInfo();
        info.view = view;
        info.data = data;
        info.isSelectable = selectable;
        return info;
    }

    public void addHeaderView(View v, Object data, boolean isSelectable) { add(headers, fixed(v, data, isSelectable)); }
    public void addHeaderView(View v) { addHeaderView(v, null, true); }
    public void addFooterView(View v, Object data, boolean isSelectable) { add(footers, fixed(v, data, isSelectable)); }
    public void addFooterView(View v) { addFooterView(v, null, true); }

    private void add(ArrayList<FixedViewInfo> to, FixedViewInfo info) {
        if (info.view.getParent() != null && info.view.getParent() != this) {
            android.util.Log.w("ListView", "The specified child already has a parent. You must call removeView() on the child's parent first.");
        }
        to.add(info);
        if (mAdapter == null) return;
        if (!(mAdapter instanceof HeaderViewListAdapter)) mAdapter = wrapHeaderListAdapterInternal(headers, footers, mAdapter);
        else mAdapter = wrapHeaderListAdapterInternal(headers, footers, ((HeaderViewListAdapter) mAdapter).getWrappedAdapter());
        if (mDataSetObserver != null) mDataSetObserver.onChanged();
    }

    protected HeaderViewListAdapter wrapHeaderListAdapterInternal(ArrayList<FixedViewInfo> headerViewInfos,
            ArrayList<FixedViewInfo> footerViewInfos, ListAdapter adapter) {
        return new HeaderViewListAdapter(headerViewInfos, footerViewInfos, adapter);
    }

    public int getHeaderViewsCount() { return headers.size(); }
    public int getFooterViewsCount() { return footers.size(); }
    public boolean removeHeaderView(View v) { return remove(headers, v, true); }
    public boolean removeFooterView(View v) { return remove(footers, v, false); }

    private boolean remove(ArrayList<FixedViewInfo> from, View v, boolean header) {
        if (from.isEmpty()) return false;
        boolean gone = false;
        if (mAdapter instanceof HeaderViewListAdapter) {
            HeaderViewListAdapter adapter = (HeaderViewListAdapter) mAdapter;
            gone = header ? adapter.removeHeader(v) : adapter.removeFooter(v);
            if (gone && mDataSetObserver != null) mDataSetObserver.onChanged();
        }
        for (int i = from.size() - 1; i >= 0; i--) {
            if (from.get(i).view == v) {
                from.remove(i);
                if (!gone) return mAdapter != null;
                break;
            }
        }
        // Out of sight it has no parent, but it still thinks that it is in the window.
        if (v.getParent() == null && v.isAttachedToWindow()) removeDetachedView(v, false);
        return gone;
    }

    @Override public ListAdapter getAdapter() { return mAdapter; }

    @Override public void setAdapter(ListAdapter adapter) {
        takeAdapter(headers.isEmpty() && footers.isEmpty() ? adapter : wrapHeaderListAdapterInternal(headers, footers, adapter));
        super.setAdapter(adapter);
        adapterTaken();
    }

    // ---- Measuring

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // An EditText in a row must stay visible above the keyboard.
        View focused = getChildCount() > 0 ? getFocusedChild() : null;
        if (focused == null || h >= oldh) return;
        int position = mFirstPosition + indexOfChild(focused), over = Math.max(0, focused.getBottom() - (h - getPaddingTop()));
        int top = focused.getTop() - over;
        post(() -> setSelectionFromTop(position, top - mListPadding.top));
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int widthMode = MeasureSpec.getMode(widthMeasureSpec), heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int width = MeasureSpec.getSize(widthMeasureSpec), height = MeasureSpec.getSize(heightMeasureSpec);
        int childWidth = 0, childHeight = 0, childState = 0;
        mItemCount = mAdapter == null ? 0 : mAdapter.getCount();
        if (mItemCount > 0 && (widthMode == MeasureSpec.UNSPECIFIED || heightMode == MeasureSpec.UNSPECIFIED)) {
            View child = obtainView(0);
            measureScrapChild(child, 0, inner(widthMeasureSpec));
            childWidth = child.getMeasuredWidth();
            childHeight = child.getMeasuredHeight();
            childState = combineMeasuredStates(childState, child.getMeasuredState());
            if (recycleOnMeasure()) mRecycler.add(child, 0);
        }
        if (widthMode == MeasureSpec.UNSPECIFIED) {
            width = mListPadding.left + mListPadding.right + childWidth + getVerticalScrollbarWidth();
        } else {
            width |= childState & MEASURED_STATE_MASK;
        }
        if (heightMode == MeasureSpec.UNSPECIFIED) {
            height = mListPadding.top + mListPadding.bottom + childHeight + getVerticalFadingEdgeLength() * 2;
        } else if (heightMode == MeasureSpec.AT_MOST) {
            height = measureHeightOfChildren(widthMeasureSpec, 0, NO_POSITION, height, -1);
        }
        setMeasuredDimension(width, height);
        mWidthSpec = inner(widthMeasureSpec);
    }

    /** The room for a row. */
    private int inner(int spec) {
        int mode = MeasureSpec.getMode(spec);
        if (mode == MeasureSpec.UNSPECIFIED) return spec;
        return MeasureSpec.makeMeasureSpec(Math.max(0, MeasureSpec.getSize(spec) - mListPadding.left - mListPadding.right), mode);
    }

    private void measureScrapChild(View child, int position, int widthSpec) {
        LayoutParams params = paramsOf(child);
        params.viewType = mAdapter.getItemViewType(position);
        params.isEnabled = mAdapter.isEnabled(position);
        measureRow(child, params, widthSpec);
        // It was measured, but not laid out.
        params.spec = -1;
    }

    protected boolean recycleOnMeasure() { return true; }

    /** How high the rows are together, but not more than `maxHeight`. */
    final int measureHeightOfChildren(int widthMeasureSpec, int startPosition, int endPosition, int maxHeight, int disallowPartialChildPosition) {
        ListAdapter adapter = mAdapter;
        int high = mListPadding.top + mListPadding.bottom, fitting = 0;
        if (adapter == null) return high;
        int end = endPosition == NO_POSITION ? adapter.getCount() - 1 : endPosition, spec = inner(widthMeasureSpec);
        for (int i = startPosition; i <= end; i++) {
            View child = obtainView(i);
            measureScrapChild(child, i, spec);
            if (i > 0) high += dividerHeight;
            if (recycleOnMeasure()) mRecycler.add(child, NO_POSITION);
            high += child.getMeasuredHeight();
            if (high >= maxHeight) {
                return disallowPartialChildPosition >= 0 && i > disallowPartialChildPosition && fitting > 0 && high != maxHeight ? fitting : maxHeight;
            }
            if (disallowPartialChildPosition >= 0 && i >= disallowPartialChildPosition) fitting = high;
        }
        return high;
    }

    @Override protected void layoutChildren() {
        // The width that the rows get is the one of now, not the one somebody tried while measuring.
        mWidthSpec = MeasureSpec.makeMeasureSpec(Math.max(0, getWidth() - mListPadding.left - mListPadding.right), MeasureSpec.EXACTLY);
        super.layoutChildren();
    }

    @Override int row(int position, int y, boolean down) {
        View child = mDataChanged ? null : mRecycler.kept(position);
        if (child == null) child = obtainView(position);
        return put(child, position, down ? -1 : 0, mListPadding.left, y, down, mWidthSpec, true);
    }

    @Override int gap() { return dividerHeight; }

    // ---- Selecting and moving

    @Override public void setSelection(int position) { setSelectionFromTop(position, 0); }

    public void setSelectionAfterHeaderView() {
        int count = headers.size();
        if (count > 0) {
            // Without an adapter the place is only remembered.
            if (mAdapter != null) setSelection(count);
            else mNextSelectedPosition = 0;
        } else if (mAdapter != null) {
            setSelection(0);
        } else {
            mNextSelectedPosition = 0;
        }
    }

    @Override public void smoothScrollToPosition(int position) { super.smoothScrollToPosition(position); }
    @Override public void smoothScrollByOffset(int offset) { super.smoothScrollByOffset(offset); }

    @Override public boolean requestChildRectangleOnScreen(View child, Rect rect, boolean immediate) {
        int top = rect.top + child.getTop() - child.getScrollY(), bottom = top + rect.height();
        int from = mListPadding.top, to = getHeight() - mListPadding.bottom, dy = 0;
        if (bottom > to && top > from) dy = rect.height() > to - from ? top - from : bottom - to;
        else if (top < from && bottom < to) dy = rect.height() > to - from ? bottom - to : top - from;
        if (dy == 0) return false;
        boolean moved = scrollRows(-dy) != -dy;
        if (moved) {
            positionSelector(INVALID_POSITION, child);
            invalidate();
        }
        return moved;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        boolean handled = super.dispatchKeyEvent(event);
        // A child that has the focus and did not want the key leaves it to the list.
        if (!handled && getFocusedChild() != null && event.getAction() == KeyEvent.ACTION_DOWN) handled = onKeyDown(event.getKeyCode(), event);
        return handled;
    }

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

    public void setItemsCanFocus(boolean itemsCanFocus) {
        childrenFocus = itemsCanFocus;
        if (!itemsCanFocus) setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        else setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
    }

    public boolean getItemsCanFocus() { return childrenFocus; }

    // ---- Drawing

    public Drawable getDivider() { return divider; }

    public void setDivider(Drawable divider) {
        dividerHeight = divider == null ? 0 : Math.max(0, divider.getIntrinsicHeight());
        this.divider = divider;
        dividerOpaque = divider == null || divider.getOpacity() == PixelFormat.OPAQUE;
        requestLayout();
        invalidate();
    }

    public int getDividerHeight() { return dividerHeight; }

    public void setDividerHeight(int height) {
        dividerHeight = height;
        requestLayout();
        invalidate();
    }

    public void setHeaderDividersEnabled(boolean enabled) {
        headerDividers = enabled;
        invalidate();
    }

    public boolean areHeaderDividersEnabled() { return headerDividers; }

    public void setFooterDividersEnabled(boolean enabled) {
        footerDividers = enabled;
        invalidate();
    }

    public boolean areFooterDividersEnabled() { return footerDividers; }

    public void setOverscrollHeader(Drawable header) {
        overHeader = header;
        if (getScrollY() < 0) invalidate();
    }

    public Drawable getOverscrollHeader() { return overHeader; }

    public void setOverscrollFooter(Drawable footer) {
        overFooter = footer;
        invalidate();
    }

    public Drawable getOverscrollFooter() { return overFooter; }

    @Override public void setCacheColorHint(int color) {
        cacheOpaque = color >>> 24 == 0xff;
        if (cacheOpaque) {
            if (blank == null) blank = new Paint();
            blank.setColor(color);
        }
        super.setCacheColorHint(color);
    }

    @Override public boolean isOpaque() { return cacheOpaque && dividerOpaque && getCacheColorHint() != 0 || super.isOpaque(); }

    /** Whether a line may be next to a row: not if the row cannot be chosen, and not if it is a header that wants none. */
    private boolean bordered(int position) {
        if (position < 0 || position >= mItemCount) return false;
        int count = headers.size();
        if (position < count && !headerDividers || position >= mItemCount - footers.size() && !footerDividers) return false;
        return mAdapter.isEnabled(position);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int count = getChildCount(), high = dividerHeight;
        if (overHeader != null && getScrollY() < 0 && count > 0) over(canvas, overHeader, getScrollY(), getChildAt(0).getTop());
        if (high > 0 && divider != null && mAdapter != null && count > 0) {
            boolean clip = getClipToPadding(), all = mAdapter.areAllItemsEnabled() && (headers.isEmpty() || headerDividers)
                && (footers.isEmpty() || footerDividers);
            int left = getPaddingLeft(), right = getWidth() - getPaddingRight();
            int first = clip ? getPaddingTop() : 0, last = getHeight() - (clip ? getPaddingBottom() : 0) + getScrollY();
            for (int i = 0; i < count; i++) {
                int y = getChildAt(i).getBottom();
                if (y >= last) break;
                int position = mFirstPosition + i;
                if (y + high <= first) continue;
                // Rows that grow from the end have no line under the last one.
                if (mStackFromBottom && position == mItemCount - 1) continue;
                if (!all && (!bordered(position) || position + 1 < mItemCount && !bordered(position + 1))) continue;
                divider.setBounds(left, y, right, y + high);
                drawDivider(canvas, divider, position);
            }
        }
        if (overFooter != null && count > 0 && mFirstPosition + count == mItemCount) {
            int bottom = getChildAt(count - 1).getBottom(), end = getHeight() + getScrollY();
            if (end > bottom) over(canvas, overFooter, bottom, end);
        }
        super.dispatchDraw(canvas);
    }

    void drawDivider(Canvas canvas, Drawable divider, int position) { divider.draw(canvas); }

    private void over(Canvas canvas, Drawable picture, int top, int bottom) {
        int high = Math.max(picture.getMinimumHeight(), bottom - top), saved = canvas.save();
        canvas.clipRect(0, top, getWidth(), bottom);
        picture.setBounds(0, top, getWidth(), top + high);
        picture.draw(canvas);
        canvas.restoreToCount(saved);
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long drawingTime) { return super.drawChild(canvas, child, drawingTime); }
    @Override protected boolean canAnimate() { return super.canAnimate() && mItemCount > 0; }

    // ---- The rest

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        // Views inside of the tag in the XML are headers.
        int count = getChildCount();
        if (count == 0) return;
        for (int i = 0; i < count; i++) addHeaderView(getChildAt(i));
        removeAllViewsInLayout();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        leave(headers);
        leave(footers);
    }

    private void leave(ArrayList<FixedViewInfo> infos) {
        for (FixedViewInfo info : infos) {
            if (info.view.getParent() == null && info.view.isAttachedToWindow()) removeDetachedView(info.view, false);
        }
    }

    /** Headers and footers can be found even if they are out of sight. */
    @Override protected View petrelFind(int id) {
        View found = super.petrelFind(id);
        for (int i = 0; found == null && i < headers.size() + footers.size(); i++) {
            View view = i < headers.size() ? headers.get(i).view : footers.get(i - headers.size()).view;
            if (view.getParent() == null) found = view.findViewById(id);
        }
        return found;
    }

    @Override protected View petrelFindTag(Object tag) {
        View found = super.petrelFindTag(tag);
        for (int i = 0; found == null && i < headers.size() + footers.size(); i++) {
            View view = i < headers.size() ? headers.get(i).view : footers.get(i - headers.size()).view;
            if (view.getParent() == null) found = view.findViewWithTag(tag);
        }
        return found;
    }

    @Deprecated
    public long[] getCheckItemIds() {
        if (mAdapter != null && mAdapter.hasStableIds()) return getCheckedItemIds();
        if (mChoiceMode == CHOICE_MODE_NONE || mCheckStates == null || mAdapter == null) return new long[0];
        SparseBooleanArray states = mCheckStates;
        int count = 0;
        long[] ids = new long[states.size()];
        for (int i = 0; i < states.size(); i++) {
            if (states.valueAt(i)) ids[count++] = mAdapter.getItemId(states.keyAt(i));
        }
        return java.util.Arrays.copyOf(ids, count);
    }

    @Override public CharSequence getAccessibilityClassName() { return ListView.class.getName(); }

    @Override public void onInitializeAccessibilityNodeInfoForItem(View view, int position, AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfoForItem(view, position, info);
        boolean heading = mAdapter != null && mAdapter.getItemViewType(position) == ITEM_VIEW_TYPE_HEADER_OR_FOOTER;
        info.setCollectionItemInfo(AccessibilityNodeInfo.CollectionItemInfo.obtain(position, 1, 0, 1, heading, isItemChecked(position)));
    }
}
