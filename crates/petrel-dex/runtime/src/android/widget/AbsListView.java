// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.LongSparseArray;
import android.util.SparseArray;
import android.util.SparseBooleanArray;
import android.util.StateSet;
import android.view.ActionMode;
import android.view.ContextMenu;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.util.ArrayList;
import java.util.List;
import petrel.Looks;

/**
 * Lists and grids: rows of views that come from an adapter as they are needed. Here is all that does not depend
 * on how many things are in a row: filling, moving, touches, choices. `row` of the children of this class puts one
 * row in place. While rows only move, nothing is made, measured or laid out again, apart from the rows that come in.
 */
public abstract class AbsListView extends AdapterView<ListAdapter> implements TextWatcher,
        ViewTreeObserver.OnGlobalLayoutListener, Filter.FilterListener, ViewTreeObserver.OnTouchModeChangeListener {
    public static final int TRANSCRIPT_MODE_DISABLED = 0, TRANSCRIPT_MODE_NORMAL = 1, TRANSCRIPT_MODE_ALWAYS_SCROLL = 2;
    public static final int CHOICE_MODE_NONE = 0, CHOICE_MODE_SINGLE = 1, CHOICE_MODE_MULTIPLE = 2, CHOICE_MODE_MULTIPLE_MODAL = 3;

    public interface OnScrollListener {
        int SCROLL_STATE_IDLE = 0, SCROLL_STATE_TOUCH_SCROLL = 1, SCROLL_STATE_FLING = 2;

        void onScrollStateChanged(AbsListView view, int scrollState);
        void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount);
    }

    public interface SelectionBoundsAdjuster {
        void adjustListItemSelectionBounds(Rect bounds);
    }

    public interface RecyclerListener {
        void onMovedToScrapHeap(View view);
    }

    public interface MultiChoiceModeListener extends ActionMode.Callback {
        void onItemCheckedStateChanged(ActionMode mode, int position, long id, boolean checked);
    }

    public static class LayoutParams extends ViewGroup.LayoutParams {
        int viewType, from, spec = -1;
        long itemId = -1;
        boolean isEnabled = true;

        public LayoutParams(Context c, AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int w, int h) { super(w, h); }

        public LayoutParams(int w, int h, int viewType) {
            super(w, h);
            this.viewType = viewType;
        }

        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
    }

    /** What the finger does. */
    static final int REST = -1, DOWN = 0, TAP = 1, WAITED = 2, SCROLL = 3, FLING = 4, OVERSCROLL = 5, SPRING = 6;
    /** How the next layout finds its place: as it was, at the start, at the end, where somebody wants it, as before a change. */
    static final int AS_IS = 0, START = 1, END = 2, AT = 3, SYNC = 4;
    private static final int[] LOOK = {android.R.attr.listSelector, android.R.attr.drawSelectorOnTop, android.R.attr.stackFromBottom,
        android.R.attr.scrollingCache, android.R.attr.textFilterEnabled, android.R.attr.transcriptMode, android.R.attr.cacheColorHint,
        android.R.attr.fastScrollEnabled, android.R.attr.smoothScrollbar, android.R.attr.choiceMode, android.R.attr.fastScrollAlwaysVisible};

    ListAdapter mAdapter;
    AdapterDataSetObserver mDataSetObserver;
    final Recycler mRecycler = new Recycler();
    /** The space between the edge and the rows. It counts the space that the selector wants too. */
    final Rect mListPadding = new Rect();
    int mLayoutMode = AS_IS, mTouchMode = REST, mWanted, mWidthSpec;
    boolean mStackFromBottom;
    private boolean smoothScrollbar = true, scrollingCache = true, filters, atEnd, toEnd, reveals;
    private int transcript, cacheColor, lastCount;
    private CharSequence filterText;

    Drawable mSelector;
    int mSelectorPosition = INVALID_POSITION;
    final Rect mSelectorRect = new Rect();
    private final Rect selectorPadding = new Rect(), touchFrame = new Rect();
    private boolean selectorOnTop;
    /** Libraries look for this one by its name. */
    private boolean mIsChildViewEnabled;

    private int pointer = -1, motionPosition, motionX, motionY, lastY, nestedY;
    private final int slop, minFling, maxFling;
    private final int[] consumed = new int[2], offset = new int[2];
    private VelocityTracker tracker;
    private float velocityScale = 1;
    private Runnable tap, longPress, unpress;
    private Fling fling;
    private Travel travel;
    private Runnable afterLayout;
    private OnScrollListener scrollListener;
    private int scrollState = OnScrollListener.SCROLL_STATE_IDLE;
    public EdgeEffect mEdgeGlowTop, mEdgeGlowBottom;
    FastScroller mFast;
    private boolean fastAlways;
    private View above, below;

    int mChoiceMode = CHOICE_MODE_NONE;
    SparseBooleanArray mCheckStates;
    LongSparseArray<Integer> mCheckedIdStates;
    private int checkedCount;
    private ActionMode choiceAction;
    private MultiChoice multiChoice;
    private ContextMenu.ContextMenuInfo menuInfo;

    public AbsListView(Context context) { this(context, null, 0, 0); }
    public AbsListView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.absListViewStyle); }
    public AbsListView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AbsListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setClickable(true);
        setFocusableInTouchMode(true);
        setWillNotDraw(false);
        setAlwaysDrawnWithCacheEnabled(false);
        if (!Looks.said(attrs, android.R.attr.scrollbars)) setVerticalScrollBarEnabled(true);
        ViewConfiguration config = ViewConfiguration.get(context);
        slop = config.getScaledTouchSlop();
        minFling = config.getScaledMinimumFlingVelocity();
        maxFling = config.getScaledMaximumFlingVelocity();
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        Drawable selector = a.getDrawable(0);
        if (selector != null) setSelector(selector);
        else if (Looks.said(attrs, android.R.attr.listSelector)) setSelector(new android.graphics.drawable.ColorDrawable(0));
        else setSelector(Looks.picture(context, "pressed"));
        selectorOnTop = a.getBoolean(1, false);
        setStackFromBottom(a.getBoolean(2, false));
        setScrollingCacheEnabled(a.getBoolean(3, true));
        setTextFilterEnabled(a.getBoolean(4, false));
        setTranscriptMode(a.getInt(5, TRANSCRIPT_MODE_DISABLED));
        setCacheColorHint(a.getColor(6, 0));
        setSmoothScrollbarEnabled(a.getBoolean(8, true));
        setChoiceMode(a.getInt(9, CHOICE_MODE_NONE));
        setFastScrollEnabled(a.getBoolean(7, false));
        setFastScrollAlwaysVisible(a.getBoolean(10, false));
        a.recycle();
        // Makes the glows, if the mode wants them.
        setOverScrollMode(getOverScrollMode());
    }

    // ---- How a list and a grid differ

    /** Puts a row in place: at `y` is its upper edge, or its lower one if it goes above the others. Gives its height. */
    abstract int row(int position, int y, boolean down);
    int columns() { return 1; }
    /** The space between two rows. */
    int gap() { return 0; }

    final int rowStart(int position) { return position - position % columns(); }

    /** The edges of the row of a child. */
    final int rowTop(int index) {
        int columns = columns();
        if (columns == 1) return getChildAt(index).getTop();
        int top = Integer.MAX_VALUE, start = index - index % columns;
        for (int i = Math.min(start + columns, getChildCount()) - 1; i >= start; i--) top = Math.min(top, getChildAt(i).getTop());
        return top;
    }

    final int rowBottom(int index) {
        int columns = columns();
        if (columns == 1) return getChildAt(index).getBottom();
        int bottom = Integer.MIN_VALUE, start = index - index % columns;
        for (int i = Math.min(start + columns, getChildCount()) - 1; i >= start; i--) bottom = Math.max(bottom, getChildAt(i).getBottom());
        return bottom;
    }

    // ---- The adapter

    @Override public void setAdapter(ListAdapter adapter) {
        if (adapter != null && mChoiceMode != CHOICE_MODE_NONE && adapter.hasStableIds() && mCheckedIdStates == null) {
            mCheckedIdStates = new LongSparseArray<>();
        }
        clearChoices();
    }

    /** What both kinds do with another adapter. */
    final void takeAdapter(ListAdapter adapter) {
        if (mAdapter != null && mDataSetObserver != null) mAdapter.unregisterDataSetObserver(mDataSetObserver);
        mDataSetObserver = null;
        resetList();
        mRecycler.clear();
        mAdapter = adapter;
        mOldSelectedPosition = INVALID_POSITION;
        mOldSelectedRowId = INVALID_ROW_ID;
    }

    final void adapterTaken() {
        if (mAdapter != null) {
            mOldItemCount = mItemCount;
            mItemCount = mAdapter.getCount();
            checkFocus();
            mDataSetObserver = new AdapterDataSetObserver();
            mAdapter.registerDataSetObserver(mDataSetObserver);
            mRecycler.types(mAdapter.getViewTypeCount());
            if (!isInTouchMode()) {
                int first = lookForSelectablePosition(mStackFromBottom ? mItemCount - 1 : 0, !mStackFromBottom);
                setSelectedPositionInt(first);
                setNextSelectedPositionInt(first);
            }
            if (mItemCount == 0) checkSelectionChanged();
        } else {
            checkFocus();
            checkSelectionChanged();
        }
        if (mFast != null) mFast.sections();
        requestLayout();
    }

    void resetList() {
        if (fling != null) fling.end();
        removeAllViewsInLayout();
        mFirstPosition = 0;
        mDataChanged = false;
        mNeedSync = false;
        mLayoutMode = AS_IS;
        afterLayout = null;
        setSelectedPositionInt(INVALID_POSITION);
        setNextSelectedPositionInt(INVALID_POSITION);
        mSelectorPosition = INVALID_POSITION;
        mSelectorRect.setEmpty();
        invalidate();
    }

    @Override public int getCount() { return mItemCount; }

    /** A row of the adapter, from an old view if there is one. */
    final View obtainView(int position) {
        View old = mRecycler.find(position);
        View child = mAdapter.getView(position, old, this);
        if (child == null) throw new NullPointerException("Adapter.getView(" + position + ") gave no view");
        if (old != null) {
            if (child == old) old.dispatchFinishTemporaryDetach();
            else mRecycler.add(old, position);
        }
        LayoutParams params = paramsOf(child);
        if (mAdapter.hasStableIds()) params.itemId = mAdapter.getItemId(position);
        return child;
    }

    final LayoutParams paramsOf(View child) {
        ViewGroup.LayoutParams params = child.getLayoutParams();
        if (params instanceof LayoutParams) return (LayoutParams) params;
        LayoutParams own = (LayoutParams) (params == null ? generateDefaultLayoutParams() : generateLayoutParams(params));
        child.setLayoutParams(own);
        return own;
    }

    /** Puts a view between the others. Only a new or changed one is measured. */
    final int put(View child, int position, int index, int left, int y, boolean down, int widthSpec, boolean fill) {
        LayoutParams params = paramsOf(child);
        params.viewType = mAdapter.getItemViewType(position);
        params.isEnabled = mAdapter.isEnabled(position);
        if (child.isAttachedToWindow()) attachViewToParent(child, index, params);
        else addViewInLayout(child, index, params, true);

        boolean selected = position == mSelectedPosition && shouldShowSelector();
        boolean other = child.isSelected() != selected;
        if (other) child.setSelected(selected);
        boolean pressed = (mTouchMode == TAP || mTouchMode == WAITED) && motionPosition == position && isPressed();
        if (child.isPressed() != pressed) child.setPressed(pressed);
        if (mChoiceMode != CHOICE_MODE_NONE && mCheckStates != null) showChecked(child, mCheckStates.get(position));

        if (other || child.isLayoutRequested() || params.spec != widthSpec) {
            params.spec = widthSpec;
            measureRow(child, params, widthSpec);
            int width = child.getMeasuredWidth(), height = child.getMeasuredHeight(), top = down ? y : y - height;
            int x = fill ? left : left + aside(MeasureSpec.getSize(widthSpec) - width);
            child.layout(x, top, x + width, top + height);
            return height;
        }
        int height = child.getHeight(), x = fill ? left : left + aside(MeasureSpec.getSize(widthSpec) - child.getWidth());
        int dx = x - child.getLeft(), dy = (down ? y : y - height) - child.getTop();
        if (dx != 0) child.offsetLeftAndRight(dx);
        if (dy != 0) child.offsetTopAndBottom(dy);
        return height;
    }

    /** How far from the left a view stands that does not fill its column. */
    int aside(int room) { return 0; }

    final void measureRow(View child, LayoutParams params, int widthSpec) {
        int wide = ViewGroup.getChildMeasureSpec(widthSpec, 0, params.width);
        int high = params.height > 0 ? MeasureSpec.makeMeasureSpec(params.height, MeasureSpec.EXACTLY)
            : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        child.measure(wide, high);
    }

    private static void showChecked(View child, boolean checked) {
        if (child instanceof Checkable) ((Checkable) child).setChecked(checked);
        else child.setActivated(checked);
    }

    // ---- Layout

    @Override public void requestLayout() {
        if (!mBlockLayoutRequests && !mInLayout) super.requestLayout();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mSelector == null) setSelector(Looks.picture(getContext(), "pressed"));
        padding();
        if (transcript == TRANSCRIPT_MODE_NORMAL || mStackFromBottom) atEnd = getChildCount() > 0 && showsEnd();
    }

    private boolean showsEnd() {
        int count = getChildCount();
        return count == 0 || mFirstPosition + count >= lastCount && rowBottom(count - 1) <= getHeight() - getPaddingBottom();
    }

    final void padding() {
        mListPadding.set(selectorPadding.left + getPaddingLeft(), selectorPadding.top + getPaddingTop(),
            selectorPadding.right + getPaddingRight(), selectorPadding.bottom + getPaddingBottom());
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (getChildCount() > 0 && (w != oldw || transcript != TRANSCRIPT_MODE_DISABLED || mStackFromBottom)) {
            mDataChanged = true;
            toEnd = mStackFromBottom && atEnd;
            rememberSyncState();
        }
        if (mFast != null) mFast.sized();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        mInLayout = true;
        try {
            padding();
            layoutChildren();
        } finally {
            mInLayout = false;
        }
        if (mFast != null) mFast.counted();
    }

    protected void layoutChildren() {
        if (mBlockLayoutRequests) return;
        mBlockLayoutRequests = true;
        try {
            invalidate();
            if (mAdapter == null) {
                resetList();
                invokeOnItemScrollListener();
                return;
            }
            int count = getChildCount(), oldFirst = mFirstPosition, oldTop = count > 0 ? rowTop(0) : 0;
            boolean ended = toEnd;
            toEnd = false;
            View focus = count > 0 && getFocusedChild() != null ? getFocusedChild().findFocus() : null;
            if (mItemCount != mAdapter.getCount()) {
                // The app forgot to tell. Android stops the app here, we only look again.
                if (!mDataChanged) rememberSyncState();
                mDataChanged = true;
                mItemCount = mAdapter.getCount();
            }
            boolean other = mDataChanged;
            if (other) handleDataChanged();
            if (mItemCount == 0) {
                resetList();
                invokeOnItemScrollListener();
                return;
            }
            setSelectedPositionInt(mNextSelectedPosition);
            if (other) {
                for (int i = 0; i < count; i++) mRecycler.add(getChildAt(i), oldFirst + i);
            } else {
                mRecycler.keep(count, oldFirst);
            }
            detachAllViewsFromParent();
            mRecycler.dropSkipped();

            int mode = mLayoutMode;
            if (mode == SYNC && ended && !mSyncSelected || mode == AS_IS && count == 0 && mStackFromBottom) mode = END;
            if (mode == AT) anchor(mWanted, mSpecificTop);
            else if (mode == SYNC) anchor(mSyncPosition, mSpecificTop);
            else if (mode == END) anchorEnd();
            else if (mode == START) anchor(0, mListPadding.top);
            else if (count > 0) anchor(oldFirst, oldTop);
            else anchor(Math.max(0, isInTouchMode() ? 0 : mSelectedPosition), mListPadding.top);
            if (reveals || count == 0) revealSelected();
            reveals = false;
            mRecycler.scrapKept();

            if (focus != null && !focus.isFocused() && focus.isAttachedToWindow() && isAncestorOf(focus)) focus.requestFocus();
            placeSelector();
            mLayoutMode = AS_IS;
            mDataChanged = false;
            mNeedSync = false;
            lastCount = mItemCount;
            setNextSelectedPositionInt(mSelectedPosition);
            updateScrollIndicators();
            checkSelectionChanged();
            invokeOnItemScrollListener();
            if (afterLayout != null) {
                post(afterLayout);
                afterLayout = null;
            }
        } finally {
            mBlockLayoutRequests = false;
        }
    }

    private boolean isAncestorOf(View view) {
        ViewParent up = view.getParent();
        while (up != null && up != this) up = up.getParent();
        return up == this;
    }

    /** Builds everything around one row. */
    private void anchor(int position, int top) {
        int first = rowStart(Math.max(0, Math.min(position, mItemCount - 1)));
        mFirstPosition = first;
        row(first, top, true);
        fillUp();
        fillDown();
        settle();
    }

    private void anchorEnd() {
        int first = rowStart(mItemCount - 1);
        mFirstPosition = first;
        row(first, getHeight() - mListPadding.bottom, false);
        fillUp();
        settle();
    }

    private void fillDown() {
        int count = getChildCount(), columns = columns(), gap = gap(), position = mFirstPosition + count;
        int y = count == 0 ? mListPadding.top : rowBottom(count - 1) + gap;
        int limit = getHeight() - (getClipToPadding() ? mListPadding.bottom : 0);
        for (; y < limit && position < mItemCount; position += columns) y += row(position, y, true) + gap;
    }

    private void fillUp() {
        int columns = columns(), gap = gap(), limit = getClipToPadding() ? mListPadding.top : 0;
        int y = getChildCount() == 0 ? getHeight() - mListPadding.bottom : rowTop(0) - gap;
        while (y > limit && mFirstPosition >= columns) {
            mFirstPosition -= columns;
            y -= row(mFirstPosition, y, false) + gap;
        }
    }

    /** No empty space may be at an end while there are rows that could fill it. Gives how far the rows had to move. */
    private int settle() {
        int count = getChildCount(), moved = 0, top = mListPadding.top, end = getHeight() - mListPadding.bottom;
        if (count == 0) return 0;
        if (mFirstPosition + count >= mItemCount) {
            int gap = end - rowBottom(count - 1);
            if (mFirstPosition == 0) gap = Math.min(gap, mStackFromBottom ? gap : top - rowTop(0));
            if (gap > 0) {
                shift(gap);
                moved += gap;
                fillUp();
            }
        }
        if (mFirstPosition == 0) {
            int gap = rowTop(0) - top;
            count = getChildCount();
            // Few rows of a list that grows from the end stay there.
            if (gap > 0 && mStackFromBottom && count >= mItemCount) gap = Math.min(gap, rowBottom(count - 1) - end);
            if (gap > 0) {
                shift(-gap);
                moved -= gap;
                fillDown();
            }
        }
        return moved;
    }

    private void shift(int dy) {
        for (int i = getChildCount() - 1; i >= 0; i--) getChildAt(i).offsetTopAndBottom(dy);
    }

    /** Moves the rows as little as possible, so that the chosen one can be seen. */
    private void revealSelected() {
        int position = isInTouchMode() ? -1 : mSelectedPosition;
        if (position < 0) return;
        if (position < mFirstPosition || position >= mFirstPosition + getChildCount()) {
            boolean up = position < mFirstPosition;
            detachToScrap();
            int first = rowStart(position);
            mFirstPosition = first;
            row(first, up ? mListPadding.top : getHeight() - mListPadding.bottom, up);
            fillUp();
            fillDown();
            settle();
            return;
        }
        View child = getChildAt(position - mFirstPosition);
        int top = mListPadding.top, end = getHeight() - mListPadding.bottom;
        int dy = child.getTop() < top ? top - child.getTop() : child.getBottom() > end ? Math.max(end - child.getBottom(), top - child.getTop()) : 0;
        if (dy == 0) return;
        shift(dy);
        if (dy < 0) fillDown();
        else fillUp();
        settle();
    }

    private void detachToScrap() {
        for (int i = getChildCount() - 1; i >= 0; i--) mRecycler.add(getChildAt(i), mFirstPosition + i);
        detachAllViewsFromParent();
        mRecycler.dropSkipped();
    }

    /** Jumps, at once and not with the next layout. */
    final void jump(int position, int top) {
        if (mAdapter == null || mItemCount == 0) return;
        mLayoutMode = AT;
        mWanted = position;
        mSpecificTop = top;
        boolean inside = mInLayout;
        mInLayout = true;
        layoutChildren();
        mInLayout = inside;
    }

    @Override protected void handleDataChanged() {
        int count = mItemCount;
        if (mChoiceMode != CHOICE_MODE_NONE && mAdapter != null && mAdapter.hasStableIds()) confirmCheckedPositionsById();
        mRecycler.clearTransient();
        if (count > 0) {
            if (mNeedSync) {
                mNeedSync = false;
                if (transcript == TRANSCRIPT_MODE_ALWAYS_SCROLL || transcript == TRANSCRIPT_MODE_NORMAL && (atEnd || showsEnd())) {
                    atEnd = false;
                    mLayoutMode = END;
                    return;
                }
                if (transcript == TRANSCRIPT_MODE_NORMAL) awakenScrollBars();
                if (!mSyncSelected || isInTouchMode()) {
                    mLayoutMode = SYNC;
                    mSyncPosition = Math.max(0, Math.min(mSyncPosition, count - 1));
                    return;
                }
                int place = findSyncPosition();
                if (place >= 0 && lookForSelectablePosition(place, true) == place) {
                    mSyncPosition = place;
                    mLayoutMode = SYNC;
                    setNextSelectedPositionInt(place);
                    return;
                }
            }
            if (!isInTouchMode()) {
                int place = Math.max(0, Math.min(count - 1, getSelectedItemPosition()));
                int selectable = lookForSelectablePosition(place, true);
                if (selectable < 0) selectable = lookForSelectablePosition(place, false);
                if (selectable >= 0) {
                    setNextSelectedPositionInt(selectable);
                    return;
                }
            } else if (mLayoutMode == AT || mLayoutMode == SYNC) {
                // Somebody has already said where to go.
                return;
            } else if (getChildCount() > 0 && mLayoutMode == AS_IS) {
                return;
            }
        }
        mLayoutMode = mStackFromBottom ? END : START;
        mSelectedPosition = mNextSelectedPosition = INVALID_POSITION;
        mSelectedRowId = mNextSelectedRowId = INVALID_ROW_ID;
        mNeedSync = false;
        mSelectorPosition = INVALID_POSITION;
        checkSelectionChanged();
    }

    public void invalidateViews() {
        mDataChanged = true;
        rememberSyncState();
        requestLayout();
        invalidate();
    }

    // ---- Moving

    /** Moves the rows by so many pixels, down if more than 0. Gives what was too much. */
    final int scrollRows(int dy) {
        int count = getChildCount();
        if (count == 0 || dy == 0) return dy;
        int top = mListPadding.top, end = getHeight() - mListPadding.bottom, room = Math.max(1, end - top - 1);
        int firstTop = rowTop(0), lastBottom = rowBottom(count - 1), wanted = dy;
        dy = Math.max(-room, Math.min(room, dy));
        boolean first = mFirstPosition == 0, last = mFirstPosition + count >= mItemCount;
        if (dy > 0 && first) dy = Math.min(dy, Math.max(0, top - firstTop));
        if (dy < 0 && last) dy = Math.max(dy, Math.min(0, end - lastBottom));
        if (dy == 0) return wanted;

        mBlockLayoutRequests = true;
        try {
            int columns = columns(), gone = 0, start = 0;
            if (dy < 0) {
                int edge = (getClipToPadding() ? top : 0) - dy;
                while (gone + columns < count && rowBottom(gone) < edge) gone += columns;
            } else {
                int edge = getHeight() - (getClipToPadding() ? mListPadding.bottom : 0) - dy;
                start = count;
                while (true) {
                    int row = (start - 1) / columns * columns;
                    if (row <= 0 || rowTop(row) <= edge) break;
                    start = row;
                }
                gone = count - start;
            }
            if (gone > 0) {
                View focus = getFocusedChild();
                for (int i = start; i < start + gone; i++) {
                    View child = getChildAt(i);
                    if (child == focus) child.clearFocus();
                    mRecycler.add(child, mFirstPosition + i);
                }
                detachViewsFromParent(start, gone);
                mRecycler.dropSkipped();
                if (dy < 0) mFirstPosition += gone;
            }
            shift(dy);
            if (dy > 0) fillUp();
            else fillDown();
            int back = settle();
            dy += back;
            moveSelector(dy);
        } finally {
            mBlockLayoutRequests = false;
        }
        if (!awakenScrollBars()) invalidate();
        invokeOnItemScrollListener();
        // What one step could not do is not too much. The next one goes on.
        boolean edge = wanted > 0 ? !canMove(1) : !canMove(-1);
        return edge ? wanted - dy : 0;
    }

    /** Whether the rows can move: down for more than 0, up for less. */
    private boolean canMove(int direction) {
        int count = getChildCount();
        if (count == 0) return false;
        if (direction > 0) return mFirstPosition > 0 || rowTop(0) < mListPadding.top;
        return mFirstPosition + count < mItemCount || rowBottom(count - 1) > getHeight() - mListPadding.bottom;
    }

    public boolean canScrollList(int direction) { return canMove(-direction); }
    @Override public boolean canScrollVertically(int direction) { return canMove(-direction); }

    public void scrollListBy(int y) {
        mInLayout = true;
        scrollRows(-y);
        mInLayout = false;
    }

    void invokeOnItemScrollListener() {
        if (mFast != null) mFast.scrolled();
        if (scrollListener != null) scrollListener.onScroll(this, mFirstPosition, getChildCount(), mItemCount);
        onScrollChanged(0, 0, 0, 0);
    }

    private void report(int state) {
        if (state == scrollState) return;
        scrollState = state;
        if (scrollListener != null) scrollListener.onScrollStateChanged(this, state);
    }

    public void setOnScrollListener(OnScrollListener l) {
        scrollListener = l;
        invokeOnItemScrollListener();
    }

    private boolean fits() {
        int count = getChildCount();
        return count == 0 || count == mItemCount && rowTop(0) >= mListPadding.top && rowBottom(count - 1) <= getHeight() - mListPadding.bottom;
    }

    private boolean glows() {
        int mode = getOverScrollMode();
        return mode == OVER_SCROLL_ALWAYS || mode == OVER_SCROLL_IF_CONTENT_SCROLLS && !fits();
    }

    @Override public void setOverScrollMode(int mode) {
        if (mode == OVER_SCROLL_NEVER) {
            mEdgeGlowTop = mEdgeGlowBottom = null;
        } else if (mEdgeGlowTop == null) {
            mEdgeGlowTop = new EdgeEffect(getContext());
            mEdgeGlowBottom = new EdgeEffect(getContext());
        }
        super.setOverScrollMode(mode);
    }

    @Override protected void onOverScrolled(int scrollX, int scrollY, boolean clampedX, boolean clampedY) {
        if (getScrollY() != scrollY) {
            scrollTo(getScrollX(), scrollY);
            awakenScrollBars();
        }
    }

    public void setFriction(float friction) { fling().scroller.setFriction(friction); }
    public void setVelocityScale(float scale) { velocityScale = scale; }

    private Fling fling() {
        if (fling == null) fling = new Fling();
        return fling;
    }

    public void fling(int velocityY) {
        report(OnScrollListener.SCROLL_STATE_FLING);
        fling().start(velocityY);
    }

    public void smoothScrollBy(int distance, int duration) {
        if (travel != null) travel.stop();
        int count = getChildCount();
        if (distance == 0 || mItemCount == 0 || count == 0 || !canMove(-distance)) {
            fling().end();
            return;
        }
        report(OnScrollListener.SCROLL_STATE_FLING);
        fling().way(distance, duration);
    }

    public void smoothScrollToPosition(int position) { travel(position, INVALID_POSITION, Integer.MIN_VALUE, -1); }
    public void smoothScrollToPosition(int position, int boundPosition) { travel(position, boundPosition, Integer.MIN_VALUE, -1); }
    public void smoothScrollToPositionFromTop(int position, int offset) { travel(position, INVALID_POSITION, offset, -1); }
    public void smoothScrollToPositionFromTop(int position, int offset, int duration) { travel(position, INVALID_POSITION, offset, duration); }

    void smoothScrollByOffset(int offset) {
        int position = offset < 0 ? getFirstVisiblePosition() : offset > 0 ? getLastVisiblePosition() : -1;
        if (position < 0) return;
        View child = getChildAt(position - mFirstPosition);
        if (child == null) return;
        // A row that is mostly hidden counts as the next one.
        boolean half = child.getTop() < 0 && -child.getTop() * 4 > child.getHeight()
            || child.getBottom() > getHeight() && (child.getBottom() - getHeight()) * 4 > child.getHeight();
        if (half) position += offset < 0 ? 1 : -1;
        smoothScrollToPosition(Math.max(0, Math.min(mItemCount, position + offset)));
    }

    private void travel(final int position, final int bound, final int top, final int duration) {
        if (mDataChanged || getChildCount() == 0) {
            if (mAdapter != null) afterLayout = () -> travel(position, bound, top, duration);
            return;
        }
        if (mItemCount == 0) return;
        if (travel == null) travel = new Travel();
        travel.start(Math.max(0, Math.min(mItemCount - 1, position)), bound, top, duration);
    }

    /** A throw, or a way of a known length. */
    private final class Fling implements Runnable {
        final OverScroller scroller = new OverScroller(getContext());
        private int last;

        void start(int velocity) {
            int from = velocity < 0 ? Integer.MAX_VALUE : 0;
            last = from;
            scroller.fling(0, from, 0, velocity, 0, Integer.MAX_VALUE, 0, Integer.MAX_VALUE);
            go();
        }

        void way(int distance, int duration) {
            int from = distance < 0 ? Integer.MAX_VALUE : 0;
            last = from;
            scroller.startScroll(0, from, 0, distance, duration);
            go();
        }

        void back() {
            if (scroller.springBack(0, getScrollY(), 0, 0, 0, 0)) {
                mTouchMode = SPRING;
                invalidate();
                removeCallbacks(this);
                postOnAnimation(this);
            } else {
                mTouchMode = REST;
                report(OnScrollListener.SCROLL_STATE_IDLE);
            }
        }

        private void go() {
            mTouchMode = FLING;
            removeCallbacks(this);
            postOnAnimation(this);
        }

        void end() {
            mTouchMode = REST;
            removeCallbacks(this);
            report(OnScrollListener.SCROLL_STATE_IDLE);
            scroller.abortAnimation();
        }

        @Override public void run() {
            if (mTouchMode == SPRING) {
                boolean more = scroller.computeScrollOffset();
                int y = getScrollY(), dy = scroller.getCurrY() - y;
                if (!more) end();
                else {
                    overScrollBy(0, dy, 0, y, 0, 0, 0, Math.abs(y), false);
                    postOnAnimation(this);
                }
                return;
            }
            if (mTouchMode != FLING) return;
            if (mDataChanged) layoutChildren();
            if (mItemCount == 0 || getChildCount() == 0) {
                end();
                return;
            }
            boolean more = scroller.computeScrollOffset();
            int y = scroller.getCurrY(), room = Math.max(1, getHeight() - getPaddingTop() - getPaddingBottom() - 1);
            int dy = Math.max(-room, Math.min(room, last - y));
            int left = scrollRows(dy);
            if (left != 0) {
                if (glows() && mEdgeGlowTop != null) {
                    int speed = (int) scroller.getCurrVelocity();
                    (dy > 0 ? mEdgeGlowTop : mEdgeGlowBottom).onAbsorb(speed);
                    invalidate();
                }
                end();
            } else if (more) {
                last = y;
                postOnAnimation(this);
            } else {
                end();
            }
        }
    }

    /** The way to a row. How far it is gets clearer on the way, so each step takes a part of what is left. */
    private final class Travel implements Runnable {
        private int position, bound, top, duration;
        private long begin;
        private float before;

        void start(int position, int bound, int top, int duration) {
            stop();
            if (fling != null) fling.end();
            this.position = position;
            this.bound = bound;
            this.top = top;
            int left = left();
            if (left == 0) return;
            int height = Math.max(1, getHeight());
            if (Math.abs(left) > height * 4) {
                // Nobody can follow so many rows, so most of them are left out.
                int rows = Math.max(1, getChildCount()) * 2;
                jump(left > 0 ? Math.max(0, position - rows) : Math.min(mItemCount - 1, position + rows), mListPadding.top);
                left = left();
            }
            this.duration = duration > 0 ? duration : 180 + (int) Math.min(320, 160L * Math.abs(left) / height);
            begin = AnimationUtils.currentAnimationTimeMillis();
            before = 1;
            report(OnScrollListener.SCROLL_STATE_FLING);
            postOnAnimation(this);
        }

        void stop() { removeCallbacks(this); }

        /** How far it still is, more or less. */
        private int left() {
            int count = getChildCount(), index = rowStart(position) - mFirstPosition;
            if (count == 0) return 0;
            int start = mListPadding.top, end = getHeight() - mListPadding.bottom;
            int out;
            if (index >= 0 && index < count) {
                int upper = rowTop(index), lower = rowBottom(index);
                if (top != Integer.MIN_VALUE) out = upper - start - top;
                else if (upper < start) out = upper - start;
                else if (lower > end) out = Math.min(lower - end, upper - start);
                else out = 0;
            } else {
                int columns = columns(), rows = (count + columns - 1) / columns;
                int size = Math.max(1, (rowBottom(count - 1) - rowTop(0)) / rows);
                if (index < 0) out = rowTop(0) + index / columns * size - start - (top == Integer.MIN_VALUE ? 0 : top);
                else out = rowBottom(count - 1) + ((index - count) / columns + 1) * size - (top == Integer.MIN_VALUE ? end : start + top + size);
            }
            if (bound != INVALID_POSITION) {
                // This one must stay on the screen.
                int b = rowStart(bound) - mFirstPosition;
                if (b >= 0 && b < count) out = out > 0 ? Math.min(out, Math.max(0, rowTop(b) - start)) : Math.max(out, Math.min(0, rowBottom(b) - end));
            }
            return out;
        }

        @Override public void run() {
            if (mDataChanged) layoutChildren();
            float t = (AnimationUtils.currentAnimationTimeMillis() - begin) / (float) duration;
            float rest = t >= 1 ? 0 : (1 - t) * (1 - t) * (1 - t);
            int left = left(), step = rest == 0 || before == 0 ? left : Math.round(left * (1 - rest / before));
            before = rest;
            int over = step == 0 ? 0 : scrollRows(-step);
            if (left == 0 || over != 0 || t >= 1 && left() == 0 || t > 3) report(OnScrollListener.SCROLL_STATE_IDLE);
            else postOnAnimation(this);
        }
    }

    // ---- Touches

    public int pointToPosition(int x, int y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View child = getChildAt(i);
            if (child.getVisibility() == VISIBLE) {
                child.getHitRect(touchFrame);
                if (touchFrame.contains(x, y)) return mFirstPosition + i;
            }
        }
        return INVALID_POSITION;
    }

    public long pointToRowId(int x, int y) {
        int position = pointToPosition(x, y);
        return position >= 0 ? mAdapter.getItemId(position) : INVALID_ROW_ID;
    }

    private View motionView() { return motionPosition < 0 ? null : getChildAt(motionPosition - mFirstPosition); }

    private void track(MotionEvent event) {
        if (tracker == null) tracker = VelocityTracker.obtain();
        if (nestedY == 0) {
            tracker.addMovement(event);
            return;
        }
        MotionEvent moved = MotionEvent.obtain(event);
        moved.offsetLocation(0, nestedY);
        tracker.addMovement(moved);
        moved.recycle();
    }

    private void forgetTrack() {
        if (tracker != null) tracker.recycle();
        tracker = null;
    }

    private void forgetPress() {
        if (tap != null) removeCallbacks(tap);
        if (longPress != null) removeCallbacks(longPress);
    }

    private void endUnpress() {
        if (unpress == null) return;
        removeCallbacks(unpress);
        unpress = null;
        if (mTouchMode == TAP) mTouchMode = REST;
        letGo();
    }

    private void letGo() {
        setPressed(false);
        View child = motionView();
        if (child != null) child.setPressed(false);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (travel != null) travel.stop();
        if (!isAttachedToWindow()) return false;
        if (mFast != null && mFast.intercepts(event)) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                nestedY = 0;
                pointer = event.getPointerId(0);
                startNestedScroll(SCROLL_AXIS_VERTICAL);
                if (mTouchMode == FLING || mTouchMode == SPRING) return true;
                endUnpress();
                aim(event, 0);
                mTouchMode = DOWN;
                forgetTrack();
                track(event);
                break;
            case MotionEvent.ACTION_MOVE:
                if (mTouchMode == DOWN) {
                    int index = Math.max(0, event.findPointerIndex(pointer));
                    track(event);
                    if (startScroll((int) event.getY(index), event.getX(index))) return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mTouchMode = REST;
                pointer = -1;
                forgetTrack();
                report(OnScrollListener.SCROLL_STATE_IDLE);
                stopNestedScroll();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                otherPointer(event);
                break;
            default:
        }
        return false;
    }

    private void aim(MotionEvent event, int index) {
        motionX = (int) event.getX(index);
        motionY = lastY = (int) event.getY(index);
        motionPosition = pointToPosition(motionX, motionY);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return isClickable() || isLongClickable();
        if (travel != null) travel.stop();
        if (!isAttachedToWindow()) return false;
        if (mFast != null && mFast.touched(event)) return true;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            nestedY = 0;
            forgetTrack();
        }
        track(event);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDown(event);
                break;
            case MotionEvent.ACTION_MOVE:
                touchMove(event);
                break;
            case MotionEvent.ACTION_UP:
                touchUp(event);
                break;
            case MotionEvent.ACTION_CANCEL:
                touchCancel();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                otherPointer(event);
                break;
            case MotionEvent.ACTION_POINTER_DOWN: {
                int index = event.getActionIndex();
                pointer = event.getPointerId(index);
                aim(event, index);
                break;
            }
            default:
        }
        return true;
    }

    private void touchDown(MotionEvent event) {
        endUnpress();
        pointer = event.getPointerId(0);
        startNestedScroll(SCROLL_AXIS_VERTICAL);
        aim(event, 0);
        if (mTouchMode == SPRING) {
            fling.scroller.abortAnimation();
            removeCallbacks(fling);
            mTouchMode = OVERSCROLL;
            report(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
            return;
        }
        if (mTouchMode == FLING) {
            // A finger holds what moves.
            fling.scroller.abortAnimation();
            removeCallbacks(fling);
            mTouchMode = SCROLL;
            report(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
            ViewParent parent = getParent();
            if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
            return;
        }
        mTouchMode = DOWN;
        if (mDataChanged || motionPosition < 0 || !mAdapter.isEnabled(motionPosition)) return;
        if (tap == null) tap = this::showPress;
        postDelayed(tap, ViewConfiguration.getTapTimeout());
    }

    private void showPress() {
        if (mTouchMode != DOWN) return;
        mTouchMode = TAP;
        View child = motionView();
        if (child == null || child.hasFocusable()) return;
        if (mDataChanged) {
            mTouchMode = WAITED;
            return;
        }
        press(child, motionX, motionY);
        if (isLongClickable()) {
            if (longPress == null) longPress = this::pressLong;
            postDelayed(longPress, ViewConfiguration.getLongPressTimeout() - ViewConfiguration.getTapTimeout());
        } else {
            mTouchMode = WAITED;
        }
    }

    private void press(View child, float x, float y) {
        child.setPressed(true);
        setPressed(true);
        if (mSelector != null) mSelector.setHotspot(x, y);
        positionSelector(motionPosition, child, true, x, y);
        refreshDrawableState();
        child.drawableHotspotChanged(x - child.getLeft(), y - child.getTop());
    }

    private void pressLong() {
        if (mTouchMode != TAP && mTouchMode != DOWN) return;
        View child = motionView();
        if (child == null) return;
        boolean done = !mDataChanged && performLongPress(child, motionPosition, mAdapter.getItemId(motionPosition), motionX, motionY);
        if (done) {
            mTouchMode = REST;
            letGo();
        } else {
            mTouchMode = WAITED;
        }
    }

    boolean performLongPress(View child, int position, long id, float x, float y) {
        if (mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL) {
            if (choiceAction == null && multiChoice != null && (choiceAction = startActionMode(multiChoice)) != null) {
                setItemChecked(position, true);
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
            return true;
        }
        boolean done = mOnItemLongClickListener != null && mOnItemLongClickListener.onItemLongClick(this, child, position, id);
        if (!done) {
            menuInfo = createContextMenuInfo(child, position, id);
            done = super.showContextMenuForChild(this);
        }
        if (done) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        return done;
    }

    private void touchMove(MotionEvent event) {
        int index = event.findPointerIndex(pointer);
        if (index < 0) {
            index = 0;
            pointer = event.getPointerId(0);
            lastY = (int) event.getY();
        }
        if (mDataChanged) layoutChildren();
        int y = (int) event.getY(index);
        float x = event.getX(index);
        if (mTouchMode == SCROLL || mTouchMode == OVERSCROLL) {
            drag(y, x);
            return;
        }
        if (mTouchMode == REST) {
            // After a long press that did something the finger means nothing more.
            return;
        }
        if (startScroll(y, x)) return;
        View child = motionView();
        if (child == null) return;
        boolean away = x < child.getLeft() - slop || x > child.getRight() + slop || y < child.getTop() - slop || y > child.getBottom() + slop;
        if (away) {
            forgetPress();
            letGo();
            mTouchMode = WAITED;
            updateSelectorState();
        } else if (isPressed() && mSelector != null) {
            mSelector.setHotspot(x, y);
        }
    }

    private boolean startScroll(int y, float x) {
        int dy = y - motionY;
        boolean over = getScrollY() != 0;
        if (!over && Math.abs(dy) <= slop || (getNestedScrollAxes() & SCROLL_AXIS_VERTICAL) != 0) return false;
        mTouchMode = over ? OVERSCROLL : SCROLL;
        // The way that only told a drag from a tap does not count.
        lastY = over ? motionY : motionY + (dy > 0 ? slop : -slop);
        forgetPress();
        letGo();
        report(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
        ViewParent parent = getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
        drag(y, x);
        return true;
    }

    private void drag(int y, float x) {
        int dy = y - lastY;
        offset[1] = consumed[1] = 0;
        if (dispatchNestedPreScroll(0, -dy, consumed, offset)) {
            dy += consumed[1];
            nestedY += offset[1];
        }
        lastY = y - offset[1];
        if (dy == 0) return;
        int over = getScrollY();
        if (over != 0 && (over < 0) != (dy > 0)) {
            // First back from beyond the edge.
            int back = Math.abs(dy) < Math.abs(over) ? dy : over;
            overScrollBy(0, -back, 0, over, 0, 0, 0, Math.abs(over), true);
            dy -= back;
            if (getScrollY() == 0) mTouchMode = SCROLL;
            if (dy == 0) return;
        }
        // The same for the glow.
        EdgeEffect glow = dy < 0 ? mEdgeGlowTop : mEdgeGlowBottom;
        int height = Math.max(1, getHeight());
        if (glow != null && glow.getDistance() > 0) {
            float used = glow.onPullDistance(-Math.abs(dy) / (float) height, x / Math.max(1, getWidth()));
            if (glow.getDistance() == 0) glow.onRelease();
            dy -= Math.round(-used * height) * (dy > 0 ? 1 : -1);
            invalidate();
            if (dy == 0) return;
        }
        int left = scrollRows(dy);
        offset[1] = 0;
        if (dispatchNestedScroll(0, left - dy, 0, -left, offset)) {
            lastY -= offset[1];
            nestedY += offset[1];
            return;
        }
        if (left == 0 || !glows()) return;
        overScrollBy(0, -left, 0, getScrollY(), 0, 0, 0, 0, true);
        if (getScrollY() != 0) mTouchMode = OVERSCROLL;
        if (mEdgeGlowTop == null) return;
        EdgeEffect here = left > 0 ? mEdgeGlowTop : mEdgeGlowBottom, other = left > 0 ? mEdgeGlowBottom : mEdgeGlowTop;
        float place = x / Math.max(1, getWidth());
        here.onPull(Math.abs(left) / (float) height, left > 0 ? place : 1 - place);
        if (!other.isFinished()) other.onRelease();
        invalidate();
    }

    private void touchUp(MotionEvent event) {
        if (mTouchMode == DOWN || mTouchMode == TAP || mTouchMode == WAITED) {
            boolean quick = mTouchMode != WAITED;
            View child = motionView();
            float x = event.getX();
            forgetPress();
            mTouchMode = REST;
            if (child != null && !child.hasFocusable() && x > mListPadding.left && x < getWidth() - mListPadding.right
                    && !mDataChanged && mAdapter.isEnabled(motionPosition) && (quick || isPressed())) {
                final int position = motionPosition;
                mTouchMode = TAP;
                if (!isPressed()) press(child, x, event.getY());
                // The press has to be seen for a moment before something happens.
                unpress = () -> {
                    unpress = null;
                    mTouchMode = REST;
                    child.setPressed(false);
                    setPressed(false);
                    if (!mDataChanged && isAttachedToWindow()) click(position);
                };
                postDelayed(unpress, ViewConfiguration.getPressedStateDuration());
            } else {
                letGo();
                updateSelectorState();
            }
        } else if (mTouchMode == SCROLL) {
            int speed = 0;
            if (tracker != null) {
                tracker.computeCurrentVelocity(1000, maxFling);
                speed = (int) (tracker.getYVelocity(pointer) * velocityScale);
            }
            boolean throwing = Math.abs(speed) > minFling;
            mTouchMode = REST;
            if (throwing && canMove(speed)) {
                if (!dispatchNestedPreFling(0, -speed)) {
                    fling(-speed);
                    dispatchNestedFling(0, -speed, true);
                } else {
                    report(OnScrollListener.SCROLL_STATE_IDLE);
                }
            } else {
                if (throwing) dispatchNestedFling(0, -speed, false);
                report(OnScrollListener.SCROLL_STATE_IDLE);
            }
        } else if (mTouchMode == OVERSCROLL) {
            fling().back();
        }
        over();
    }

    private void over() {
        if (mTouchMode != TAP) setPressed(false);
        releaseGlow();
        forgetPress();
        forgetTrack();
        pointer = -1;
        stopNestedScroll();
    }

    private void touchCancel() {
        if (mTouchMode == OVERSCROLL) {
            fling().back();
        } else if (mTouchMode != FLING && mTouchMode != SPRING) {
            mTouchMode = REST;
            letGo();
            report(OnScrollListener.SCROLL_STATE_IDLE);
        }
        over();
    }

    private void otherPointer(MotionEvent event) {
        int index = event.getActionIndex();
        if (event.getPointerId(index) != pointer) return;
        int next = index == 0 ? 1 : 0;
        pointer = event.getPointerId(next);
        motionX = (int) event.getX(next);
        motionY = lastY = (int) event.getY(next);
    }

    private void releaseGlow() {
        if (mEdgeGlowTop == null || mEdgeGlowTop.isFinished() && mEdgeGlowBottom.isFinished()) return;
        mEdgeGlowTop.onRelease();
        mEdgeGlowBottom.onRelease();
        invalidate();
    }

    private void click(int position) {
        if (mAdapter == null || position < 0 || position >= mAdapter.getCount()) return;
        View view = getChildAt(position - mFirstPosition);
        if (view != null) performItemClick(view, position, mAdapter.getItemId(position));
    }

    @Override public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_CLASS_POINTER) && event.getActionMasked() == MotionEvent.ACTION_SCROLL && mTouchMode == REST) {
            float turns = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (turns != 0) {
                int left = scrollRows(Math.round(turns * 64 * petrel.Host.density()));
                if (left == 0) return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        if (disallowIntercept) forgetTrack();
        super.requestDisallowInterceptTouchEvent(disallowIntercept);
    }

    @Override public void onCancelPendingInputEvents() {
        super.onCancelPendingInputEvents();
        forgetPress();
        endUnpress();
    }

    @Override public boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) {
        return (nestedScrollAxes & SCROLL_AXIS_VERTICAL) != 0;
    }

    @Override public void onNestedScrollAccepted(View child, View target, int axes) {
        super.onNestedScrollAccepted(child, target, axes);
        startNestedScroll(SCROLL_AXIS_VERTICAL);
    }

    @Override public void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {
        int left = scrollRows(-dyUnconsumed);
        dispatchNestedScroll(0, dyUnconsumed + left, 0, -left, null);
    }

    @Override public boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) {
        if (consumed || !canMove((int) -velocityY)) return dispatchNestedFling(velocityX, velocityY, consumed);
        fling((int) velocityY);
        return true;
    }

    // ---- Menus of a row

    ContextMenu.ContextMenuInfo createContextMenuInfo(View view, int position, long id) { return new AdapterContextMenuInfo(view, position, id); }
    @Override protected ContextMenu.ContextMenuInfo getContextMenuInfo() { return menuInfo; }

    @Override public boolean showContextMenuForChild(View originalView) {
        return menuFor(originalView) && super.showContextMenuForChild(originalView) || took;
    }

    @Override public boolean showContextMenuForChild(View originalView, float x, float y) {
        return menuFor(originalView) && super.showContextMenuForChild(originalView, x, y) || took;
    }

    /** Whether the listener already did something with a long press inside of a row. */
    private boolean took;

    private boolean menuFor(View view) {
        int position = getPositionForView(view);
        took = false;
        if (position < 0) return false;
        long id = mAdapter.getItemId(position);
        took = mOnItemLongClickListener != null && mOnItemLongClickListener.onItemLongClick(this, view, position, id);
        if (took) return false;
        menuInfo = createContextMenuInfo(getChildAt(position - mFirstPosition), position, id);
        return true;
    }

    // ---- What is chosen

    public int getCheckedItemCount() { return checkedCount; }
    public boolean isItemChecked(int position) { return mChoiceMode != CHOICE_MODE_NONE && mCheckStates != null && mCheckStates.get(position); }

    public int getCheckedItemPosition() {
        return mChoiceMode == CHOICE_MODE_SINGLE && mCheckStates != null && mCheckStates.size() == 1 ? mCheckStates.keyAt(0) : INVALID_POSITION;
    }

    public SparseBooleanArray getCheckedItemPositions() { return mChoiceMode != CHOICE_MODE_NONE ? mCheckStates : null; }

    public long[] getCheckedItemIds() {
        if (mChoiceMode == CHOICE_MODE_NONE || mCheckedIdStates == null || mAdapter == null) return new long[0];
        long[] ids = new long[mCheckedIdStates.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = mCheckedIdStates.keyAt(i);
        return ids;
    }

    public void clearChoices() {
        if (mCheckStates != null) mCheckStates.clear();
        if (mCheckedIdStates != null) mCheckedIdStates.clear();
        checkedCount = 0;
    }

    private void mark(int position, boolean value) {
        mCheckStates.put(position, value);
        if (mCheckedIdStates != null && mAdapter != null && mAdapter.hasStableIds()) {
            if (value) mCheckedIdStates.put(mAdapter.getItemId(position), position);
            else mCheckedIdStates.delete(mAdapter.getItemId(position));
        }
    }

    public void setItemChecked(int position, boolean value) {
        if (mChoiceMode == CHOICE_MODE_NONE) return;
        if (value && mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL && choiceAction == null) {
            if (multiChoice == null || multiChoice.listener == null) {
                throw new IllegalStateException("AbsListView: attempted to start selection mode for CHOICE_MODE_MULTIPLE_MODAL but no choice "
                    + "mode callback was supplied. Call setMultiChoiceModeListener to set a callback.");
            }
            choiceAction = startActionMode(multiChoice);
        }
        boolean change;
        if (mChoiceMode == CHOICE_MODE_SINGLE) {
            boolean was = isItemChecked(position);
            change = was != value;
            if (value || was) clearChoices();
            if (value) {
                mark(position, true);
                checkedCount = 1;
            }
        } else {
            change = mCheckStates.get(position) != value;
            mark(position, value);
            if (change) checkedCount += value ? 1 : -1;
            if (choiceAction != null) {
                long id = mAdapter.getItemId(position);
                multiChoice.onItemCheckedStateChanged(choiceAction, position, id, value);
            }
        }
        if (change && !mInLayout && !mBlockLayoutRequests) again();
    }

    private void again() {
        mDataChanged = true;
        rememberSyncState();
        requestLayout();
    }

    @Override public boolean performItemClick(View view, int position, long id) {
        boolean handled = false, tell = true, change = false;
        if (mChoiceMode != CHOICE_MODE_NONE) {
            handled = true;
            if (mChoiceMode == CHOICE_MODE_MULTIPLE || mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL && choiceAction != null) {
                boolean checked = !mCheckStates.get(position, false);
                mark(position, checked);
                checkedCount += checked ? 1 : -1;
                change = true;
                if (choiceAction != null) {
                    multiChoice.onItemCheckedStateChanged(choiceAction, position, id, checked);
                    tell = false;
                }
            } else if (mChoiceMode == CHOICE_MODE_SINGLE) {
                if (!mCheckStates.get(position, false)) {
                    clearChoices();
                    mark(position, true);
                    checkedCount = 1;
                } else if (mCheckStates.size() == 0 || !mCheckStates.valueAt(0)) {
                    checkedCount = 0;
                }
                change = true;
            }
            if (change) {
                for (int i = getChildCount() - 1; i >= 0; i--) showChecked(getChildAt(i), mCheckStates.get(mFirstPosition + i));
            }
        }
        if (tell) handled |= super.performItemClick(view, position, id);
        return handled;
    }

    public int getChoiceMode() { return mChoiceMode; }

    public void setChoiceMode(int choiceMode) {
        mChoiceMode = choiceMode;
        if (choiceAction != null) {
            choiceAction.finish();
            choiceAction = null;
        }
        if (choiceMode == CHOICE_MODE_NONE) return;
        if (mCheckStates == null) mCheckStates = new SparseBooleanArray(0);
        if (mCheckedIdStates == null && mAdapter != null && mAdapter.hasStableIds()) mCheckedIdStates = new LongSparseArray<>(0);
        if (choiceMode == CHOICE_MODE_MULTIPLE_MODAL) {
            clearChoices();
            setLongClickable(true);
        }
    }

    public void setMultiChoiceModeListener(MultiChoiceModeListener listener) {
        if (multiChoice == null) multiChoice = new MultiChoice();
        multiChoice.listener = listener;
    }

    /** What is chosen goes with its number in the data, not with its place. */
    private void confirmCheckedPositionsById() {
        if (mCheckedIdStates == null) return;
        mCheckStates.clear();
        boolean fewer = false;
        for (int i = 0; i < mCheckedIdStates.size(); i++) {
            long id = mCheckedIdStates.keyAt(i);
            int last = mCheckedIdStates.valueAt(i);
            if (last < mItemCount && mAdapter.getItemId(last) == id) {
                mCheckStates.put(last, true);
                continue;
            }
            int found = -1;
            for (int at = Math.max(0, last - 20), end = Math.min(last + 20, mItemCount); at < end && found < 0; at++) {
                if (mAdapter.getItemId(at) == id) found = at;
            }
            if (found >= 0) {
                mCheckStates.put(found, true);
                mCheckedIdStates.setValueAt(i, found);
            } else {
                mCheckedIdStates.delete(id);
                i--;
                checkedCount--;
                fewer = true;
                if (choiceAction != null && multiChoice != null) multiChoice.onItemCheckedStateChanged(choiceAction, last, id, false);
            }
        }
        if (fewer && choiceAction != null) choiceAction.invalidate();
    }

    private final class MultiChoice implements MultiChoiceModeListener {
        MultiChoiceModeListener listener;

        @Override public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            if (listener == null || !listener.onCreateActionMode(mode, menu)) return false;
            setLongClickable(false);
            return true;
        }

        @Override public boolean onPrepareActionMode(ActionMode mode, Menu menu) { return listener.onPrepareActionMode(mode, menu); }
        @Override public boolean onActionItemClicked(ActionMode mode, MenuItem item) { return listener.onActionItemClicked(mode, item); }

        @Override public void onDestroyActionMode(ActionMode mode) {
            listener.onDestroyActionMode(mode);
            choiceAction = null;
            clearChoices();
            again();
            setLongClickable(true);
        }

        @Override public void onItemCheckedStateChanged(ActionMode mode, int position, long id, boolean checked) {
            listener.onItemCheckedStateChanged(mode, position, id, checked);
            // Nothing is chosen any more.
            if (getCheckedItemCount() == 0) mode.finish();
        }
    }

    // ---- The chosen row and the mark behind it

    @Override public View getSelectedView() {
        return mItemCount > 0 && mSelectedPosition >= 0 ? getChildAt(mSelectedPosition - mFirstPosition) : null;
    }

    @Override public void setSelection(int position) { setSelectionFromTop(position, 0); }

    public void setSelectionFromTop(int position, int y) {
        if (mAdapter == null) return;
        if (!isInTouchMode()) {
            position = lookForSelectablePosition(position, true);
            if (position >= 0) setNextSelectedPositionInt(position);
        }
        if (position < 0) return;
        if (travel != null) travel.stop();
        padding();
        mLayoutMode = AT;
        mWanted = position;
        mSpecificTop = mListPadding.top + y;
        if (mNeedSync) {
            mSyncPosition = position;
            mSyncRowId = position < mAdapter.getCount() ? mAdapter.getItemId(position) : INVALID_ROW_ID;
        }
        requestLayout();
    }

    @Override int lookForSelectablePosition(int position, boolean lookDown) {
        ListAdapter adapter = mAdapter;
        if (adapter == null || isInTouchMode()) return INVALID_POSITION;
        int count = adapter.getCount();
        if (!adapter.areAllItemsEnabled()) {
            position = lookDown ? Math.max(0, position) : Math.min(position, count - 1);
            while (position >= 0 && position < count && !adapter.isEnabled(position)) position += lookDown ? 1 : -1;
        }
        return position < 0 || position >= count ? INVALID_POSITION : position;
    }

    private boolean shouldShowSelector() { return isFocused() && !isInTouchMode() || (mTouchMode == TAP || mTouchMode == WAITED) && isPressed(); }
    /** Whether the mark is for the keys, and not for a finger. */
    private boolean byKeys() { return (isFocused() || hasFocus()) && !isInTouchMode(); }

    private void placeSelector() {
        View pressed = mTouchMode == TAP || mTouchMode == WAITED ? motionView() : null;
        View selected = byKeys() ? getSelectedView() : null;
        if (pressed != null && isPressed()) positionSelector(motionPosition, pressed, false, -1, -1);
        else if (selected != null) positionSelector(mSelectedPosition, selected, false, -1, -1);
        else if (mSelectorPosition >= 0 && getChildAt(mSelectorPosition - mFirstPosition) != null) {
            positionSelector(mSelectorPosition, getChildAt(mSelectorPosition - mFirstPosition), false, -1, -1);
        } else {
            mSelectorPosition = INVALID_POSITION;
            mSelectorRect.setEmpty();
        }
    }

    private void moveSelector(int dy) {
        if (mSelectorPosition < 0) return;
        if (getChildAt(mSelectorPosition - mFirstPosition) != null) mSelectorRect.offset(0, dy);
        else mSelectorRect.setEmpty();
    }

    /** Puts the mark behind a row. Libraries look for this one by its name. */
    private void positionSelector(int position, View sel, boolean manageHotspot, float x, float y) {
        boolean other = position != mSelectorPosition;
        if (position != INVALID_POSITION) mSelectorPosition = position;
        mSelectorRect.set(sel.getLeft(), sel.getTop(), sel.getRight(), sel.getBottom());
        if (sel instanceof SelectionBoundsAdjuster) ((SelectionBoundsAdjuster) sel).adjustListItemSelectionBounds(mSelectorRect);
        mSelectorRect.left -= selectorPadding.left;
        mSelectorRect.top -= selectorPadding.top;
        mSelectorRect.right += selectorPadding.right;
        mSelectorRect.bottom += selectorPadding.bottom;
        Drawable selector = mSelector;
        if (selector != null) {
            if (other) {
                // What another row had must not fade out here.
                selector.setVisible(false, false);
                selector.setState(StateSet.NOTHING);
            }
            selector.setBounds(mSelectorRect);
            if (other && getVisibility() == VISIBLE) selector.setVisible(true, false);
            if (manageHotspot) selector.setHotspot(x, y);
            updateSelectorState();
        }
        if (mIsChildViewEnabled != sel.isEnabled()) {
            mIsChildViewEnabled = !mIsChildViewEnabled;
            if (getSelectedItemPosition() != INVALID_POSITION) refreshDrawableState();
        }
        invalidate();
    }

    void positionSelector(int position, View sel) { positionSelector(position, sel, false, -1, -1); }

    void updateSelectorState() {
        if (mSelector == null || !mSelector.isStateful()) return;
        if (shouldShowSelector()) {
            if (mSelector.setState(getDrawableState())) invalidate();
        } else if (mSelector.setState(StateSet.NOTHING)) {
            invalidate();
        }
    }

    public boolean isSelectedChildViewEnabled() { return mIsChildViewEnabled; }
    public void setSelectedChildViewEnabled(boolean selectedChildViewEnabled) { mIsChildViewEnabled = selectedChildViewEnabled; }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        updateSelectorState();
    }

    @Override protected int[] onCreateDrawableState(int extraSpace) {
        if (mIsChildViewEnabled || !isEnabled()) return super.onCreateDrawableState(extraSpace);
        // The row is not there for anybody, so the mark must not say that it is.
        int[] state = super.onCreateDrawableState(extraSpace + 1);
        for (int i = state.length - 1; i >= 0; i--) {
            if (state[i] == android.R.attr.state_enabled) {
                System.arraycopy(state, i + 1, state, i, state.length - i - 1);
                break;
            }
        }
        return state;
    }

    public void setDrawSelectorOnTop(boolean onTop) { selectorOnTop = onTop; }
    public boolean isDrawSelectorOnTop() { return selectorOnTop; }
    public void setSelector(int resID) { setSelector(getContext().getDrawable(resID)); }

    public void setSelector(Drawable sel) {
        if (mSelector != null) {
            mSelector.setCallback(null);
            unscheduleDrawable(mSelector);
        }
        mSelector = sel;
        if (sel == null) return;
        if (!sel.getPadding(selectorPadding)) selectorPadding.setEmpty();
        sel.setCallback(this);
        updateSelectorState();
    }

    public Drawable getSelector() { return mSelector; }

    @Override public boolean verifyDrawable(Drawable dr) { return mSelector == dr || super.verifyDrawable(dr); }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mSelector != null) mSelector.jumpToCurrentState();
    }

    @Override protected void dispatchSetPressed(boolean pressed) {
        // A pressed list does not mean that all of its rows are.
    }

    @Override public void dispatchDrawableHotspotChanged(float x, float y) {}

    @Override public void getFocusedRect(Rect r) {
        View view = getSelectedView();
        if (view != null && view.getParent() == this) {
            view.getFocusedRect(r);
            offsetDescendantRectToMyCoords(view, r);
        } else {
            super.getFocusedRect(r);
        }
    }

    // ---- Keys

    /** Moves the selection by rows or things. */
    final boolean moveSelection(int by) {
        if (mAdapter == null || mItemCount == 0) return false;
        if (isInTouchMode() || mSelectedPosition < 0) return wakeSelection();
        int target = Math.max(0, Math.min(mItemCount - 1, mSelectedPosition + by));
        int found = lookForSelectablePosition(target, by > 0);
        if (found < 0 || found == mSelectedPosition || by > 0 != found > mSelectedPosition) {
            // Nothing more to choose there, but perhaps something to see.
            return canMove(-by) && scrollRows(by > 0 ? -getHeight() / 3 : getHeight() / 3) == 0;
        }
        setNextSelectedPositionInt(found);
        reveals = true;
        boolean inside = mInLayout;
        mInLayout = true;
        layoutChildren();
        mInLayout = inside;
        return true;
    }

    private boolean wakeSelection() {
        if (isInTouchMode() || getChildCount() == 0) return false;
        int first = -1;
        for (int i = 0; i < getChildCount() && first < 0; i++) {
            if (getChildAt(i).getTop() >= mListPadding.top && mAdapter.isEnabled(mFirstPosition + i)) first = mFirstPosition + i;
        }
        if (first < 0) return false;
        setNextSelectedPositionInt(first);
        reveals = true;
        layoutChildren();
        return true;
    }

    /** What the keys do that move. */
    final boolean keyMove(int code, KeyEvent event) {
        int columns = columns(), rows = Math.max(1, (getChildCount() + columns - 1) / columns - 1);
        boolean alt = event.hasModifiers(KeyEvent.META_ALT_ON), plain = event.hasNoModifiers();
        if (!plain && !alt && !event.hasModifiers(KeyEvent.META_SHIFT_ON)) return false;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: return moveSelection(alt ? -mItemCount : -columns);
            case KeyEvent.KEYCODE_DPAD_DOWN: return moveSelection(alt ? mItemCount : columns);
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return columns > 1 && mSelectedPosition % columns > 0 && moveSelection(-1);
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return columns > 1 && mSelectedPosition >= 0 && mSelectedPosition % columns < columns - 1 && moveSelection(1);
            case KeyEvent.KEYCODE_PAGE_UP: return plain && moveSelection(-rows * columns);
            case KeyEvent.KEYCODE_PAGE_DOWN: return plain && moveSelection(rows * columns);
            case KeyEvent.KEYCODE_SPACE: return moveSelection(event.isShiftPressed() ? -rows * columns : rows * columns);
            case KeyEvent.KEYCODE_MOVE_HOME: return plain && moveSelection(-mItemCount);
            case KeyEvent.KEYCODE_MOVE_END: return plain && moveSelection(mItemCount);
            default: return false;
        }
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!KeyEvent.isConfirmKey(keyCode) || !isEnabled()) return super.onKeyDown(keyCode, event);
        View view = getSelectedView();
        if (view == null || mAdapter == null || !mAdapter.isEnabled(mSelectedPosition) || view.hasFocusable()) return super.onKeyDown(keyCode, event);
        if (event.getRepeatCount() == 0) {
            view.setPressed(true);
            setPressed(true);
            positionSelector(mSelectedPosition, view);
        }
        return true;
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!KeyEvent.isConfirmKey(keyCode) || !isEnabled()) return super.onKeyUp(keyCode, event);
        View view = getSelectedView();
        if (isPressed() && view != null && mAdapter != null && mSelectedPosition < mAdapter.getCount()) {
            view.setPressed(false);
            setPressed(false);
            performItemClick(view, mSelectedPosition, mSelectedRowId);
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override public void onTouchModeChanged(boolean isInTouchMode) {
        if (isInTouchMode) {
            if (mSelectedPosition == INVALID_POSITION) return;
            setSelectedPositionInt(INVALID_POSITION);
            setNextSelectedPositionInt(INVALID_POSITION);
            mSelectorRect.setEmpty();
            requestLayout();
        } else if (hasFocus()) {
            wakeSelection();
        }
    }

    @Override protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        if (!gainFocus || mSelectedPosition >= 0 || isInTouchMode()) return;
        if (!isAttachedToWindow() && mAdapter != null) {
            mDataChanged = true;
            mOldItemCount = mItemCount;
            mItemCount = mAdapter.getCount();
        }
        wakeSelection();
    }

    // ---- Drawing

    @Override protected void dispatchDraw(Canvas canvas) {
        boolean clip = getClipToPadding();
        int saved = 0;
        if (clip) {
            saved = canvas.save();
            int x = getScrollX(), y = getScrollY();
            canvas.clipRect(x + getPaddingLeft(), y + getPaddingTop(), x + getWidth() - getPaddingRight(), y + getHeight() - getPaddingBottom());
        }
        if (!selectorOnTop) drawSelector(canvas);
        super.dispatchDraw(canvas);
        if (selectorOnTop) drawSelector(canvas);
        if (clip) canvas.restoreToCount(saved);
    }

    private void drawSelector(Canvas canvas) {
        if (mSelector == null || mSelectorRect.isEmpty()) return;
        mSelector.setBounds(mSelectorRect);
        mSelector.draw(canvas);
    }

    @Override public void draw(Canvas canvas) {
        super.draw(canvas);
        if (mEdgeGlowTop != null && !mEdgeGlowTop.isFinished()) drawGlow(canvas, mEdgeGlowTop, false);
        if (mEdgeGlowBottom != null && !mEdgeGlowBottom.isFinished()) drawGlow(canvas, mEdgeGlowBottom, true);
        if (mFast != null) mFast.draw(canvas);
    }

    private void drawGlow(Canvas canvas, EdgeEffect glow, boolean bottom) {
        int saved = canvas.save(), width = getWidth(), height = getHeight();
        canvas.translate(getScrollX(), getScrollY());
        if (bottom) {
            canvas.translate(width, height);
            canvas.rotate(180);
        }
        glow.setSize(width, height);
        if (glow.draw(canvas)) postInvalidateOnAnimation();
        canvas.restoreToCount(saved);
    }

    public void setEdgeEffectColor(int color) {
        setTopEdgeEffectColor(color);
        setBottomEdgeEffectColor(color);
    }

    public void setBottomEdgeEffectColor(int color) {
        if (mEdgeGlowBottom != null) mEdgeGlowBottom.setColor(color);
    }

    public void setTopEdgeEffectColor(int color) {
        if (mEdgeGlowTop != null) mEdgeGlowTop.setColor(color);
    }

    public int getTopEdgeEffectColor() { return mEdgeGlowTop == null ? 0 : mEdgeGlowTop.getColor(); }
    public int getBottomEdgeEffectColor() { return mEdgeGlowBottom == null ? 0 : mEdgeGlowBottom.getColor(); }

    // ---- Scrollbars

    public void setSmoothScrollbarEnabled(boolean enabled) { smoothScrollbar = enabled; }
    public boolean isSmoothScrollbarEnabled() { return smoothScrollbar; }

    @Override protected int computeVerticalScrollExtent() {
        int count = getChildCount();
        if (count == 0) return 0;
        if (!smoothScrollbar) return 1;
        int columns = columns(), rows = (count + columns - 1) / columns, extent = rows * 100;
        int top = rowTop(0), high = rowBottom(0) - top;
        if (high > 0) extent += top * 100 / high;
        int bottom = rowBottom(count - 1);
        high = bottom - rowTop(count - 1);
        if (high > 0) extent -= (bottom - getHeight()) * 100 / high;
        return extent;
    }

    @Override protected int computeVerticalScrollOffset() {
        int count = getChildCount();
        if (mFirstPosition < 0 || count == 0) return 0;
        if (!smoothScrollbar) {
            int index = mFirstPosition == 0 ? 0 : mFirstPosition + count == mItemCount ? mItemCount : mFirstPosition + count / 2;
            return (int) (mFirstPosition + count * (index / (float) mItemCount));
        }
        int columns = columns(), top = rowTop(0), high = rowBottom(0) - top;
        if (high <= 0) return 0;
        int rows = (mItemCount + columns - 1) / columns;
        int over = getScrollY() == 0 ? 0 : (int) ((float) getScrollY() / getHeight() * rows * 100);
        return Math.max(mFirstPosition / columns * 100 - top * 100 / high + over, 0);
    }

    @Override protected int computeVerticalScrollRange() {
        if (!smoothScrollbar) return mItemCount;
        int columns = columns();
        return Math.max((mItemCount + columns - 1) / columns * 100, 0);
    }

    @Override protected float getTopFadingEdgeStrength() {
        float edge = super.getTopFadingEdgeStrength();
        int length = getVerticalFadingEdgeLength();
        if (getChildCount() == 0 || length == 0) return edge;
        if (mFirstPosition > 0) return 1;
        int top = rowTop(0);
        return top < getPaddingTop() ? Math.min(1, (getPaddingTop() - top) / (float) length) : edge;
    }

    @Override protected float getBottomFadingEdgeStrength() {
        float edge = super.getBottomFadingEdgeStrength();
        int length = getVerticalFadingEdgeLength(), count = getChildCount();
        if (count == 0 || length == 0) return edge;
        if (mFirstPosition + count < mItemCount) return 1;
        int over = rowBottom(count - 1) - getHeight() + getPaddingBottom();
        return over > 0 ? Math.min(1, over / (float) length) : edge;
    }

    public void setFastScrollEnabled(boolean enabled) {
        if (enabled == (mFast != null)) return;
        mFast = enabled ? new FastScroller(this) : null;
        if (mFast != null) {
            mFast.always(fastAlways);
            mFast.sections();
        }
        invalidate();
    }

    public boolean isFastScrollEnabled() { return mFast != null; }
    public void setFastScrollStyle(int styleResId) {}

    public void setFastScrollAlwaysVisible(boolean alwaysShow) {
        fastAlways = alwaysShow;
        if (alwaysShow) setFastScrollEnabled(true);
        if (mFast != null) mFast.always(alwaysShow);
    }

    public boolean isFastScrollAlwaysVisible() { return mFast != null && fastAlways; }

    @Override public int getVerticalScrollbarWidth() {
        return mFast != null && fastAlways ? Math.max(super.getVerticalScrollbarWidth(), mFast.width()) : super.getVerticalScrollbarWidth();
    }

    public void setScrollIndicators(View up, View down) {
        above = up;
        below = down;
    }

    private void updateScrollIndicators() {
        if (above != null) above.setVisibility(canMove(1) ? VISIBLE : INVISIBLE);
        if (below != null) below.setVisibility(canMove(-1) ? VISIBLE : INVISIBLE);
    }

    // ---- Searching while typing

    public void setTextFilterEnabled(boolean textFilterEnabled) { filters = textFilterEnabled; }
    public boolean isTextFilterEnabled() { return filters; }

    public void setFilterText(String text) {
        if (!filters || TextUtils.isEmpty(text)) return;
        filterText = text;
        if (mAdapter instanceof Filterable) {
            Filter filter = ((Filterable) mAdapter).getFilter();
            if (filter != null) filter.filter(text, this);
        }
    }

    public CharSequence getTextFilter() { return filters ? filterText : null; }

    public void clearTextFilter() {
        if (filterText == null) return;
        filterText = null;
        if (mAdapter instanceof Filterable) {
            Filter filter = ((Filterable) mAdapter).getFilter();
            if (filter != null) filter.filter(null, this);
        }
    }

    public boolean hasTextFilter() { return filterText != null; }
    @Override protected boolean isInFilterMode() { return filterText != null; }

    @Override public void onFilterComplete(int count) {
        if (mSelectedPosition < 0 && count > 0) wakeSelection();
    }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    @Override public void afterTextChanged(Editable s) {}
    @Override public InputConnection onCreateInputConnection(EditorInfo outAttrs) { return null; }
    @Override public boolean checkInputConnectionProxy(View view) { return false; }
    @Override public void onGlobalLayout() {}

    // ---- The rest

    public boolean isScrollingCacheEnabled() { return scrollingCache; }
    public void setScrollingCacheEnabled(boolean enabled) { scrollingCache = enabled; }
    public int getListPaddingTop() { return mListPadding.top; }
    public int getListPaddingBottom() { return mListPadding.bottom; }
    public int getListPaddingLeft() { return mListPadding.left; }
    public int getListPaddingRight() { return mListPadding.right; }
    public boolean isStackFromBottom() { return mStackFromBottom; }

    public void setStackFromBottom(boolean stackFromBottom) {
        if (mStackFromBottom == stackFromBottom) return;
        mStackFromBottom = stackFromBottom;
        resetList();
        if (mAdapter != null) {
            mDataChanged = true;
            requestLayout();
        }
    }

    public void setTranscriptMode(int mode) { transcript = mode; }
    public int getTranscriptMode() { return transcript; }
    @Override public int getSolidColor() { return cacheColor; }
    public void setCacheColorHint(int color) { cacheColor = color; }
    public int getCacheColorHint() { return cacheColor; }

    @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0);
    }
    @Override protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) { return new LayoutParams(p); }
    @Override public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p) { return p instanceof LayoutParams; }

    @Override public void addTouchables(ArrayList<View> views) {
        if (mAdapter == null) return;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (mAdapter.isEnabled(mFirstPosition + i)) views.add(child);
            child.addTouchables(views);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnTouchModeChangeListener(this);
        if (mAdapter != null && mDataSetObserver == null) {
            mDataSetObserver = new AdapterDataSetObserver();
            mAdapter.registerDataSetObserver(mDataSetObserver);
            // Nobody listened for a while.
            mDataChanged = true;
            mOldItemCount = mItemCount;
            mItemCount = mAdapter.getCount();
            requestLayout();
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mRecycler.clear();
        getViewTreeObserver().removeOnTouchModeChangeListener(this);
        if (mAdapter != null && mDataSetObserver != null) {
            mAdapter.unregisterDataSetObserver(mDataSetObserver);
            mDataSetObserver = null;
        }
        if (fling != null) fling.end();
        if (travel != null) travel.stop();
        forgetPress();
        if (unpress != null) removeCallbacks(unpress);
        unpress = null;
        if (mTouchMode != REST) {
            mTouchMode = REST;
            letGo();
        }
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus && fling != null && mTouchMode == FLING) fling.end();
        if (hasWindowFocus && !isInTouchMode() && hasFocus() && mSelectedPosition < 0) wakeSelection();
    }

    @Override protected void onDisplayHint(int hint) { super.onDisplayHint(hint); }

    public void onInitializeAccessibilityNodeInfoForItem(View view, int position, AccessibilityNodeInfo info) {
        if (position < 0 || mAdapter == null || position >= mAdapter.getCount()) return;
        boolean enabled = isEnabled() && mAdapter.isEnabled(position);
        info.setEnabled(enabled);
        if (!enabled) return;
        info.setSelected(position == getSelectedItemPosition());
        info.setClickable(true);
        info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (isLongClickable()) info.setLongClickable(true);
    }

    @Override public CharSequence getAccessibilityClassName() { return AbsListView.class.getName(); }

    public void reclaimViews(List<View> views) {
        int count = getChildCount();
        RecyclerListener listener = mRecycler.listener;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (paramsOf(child).viewType >= 0) {
                views.add(child);
                if (listener != null) listener.onMovedToScrapHeap(child);
            }
        }
        mRecycler.giveAll(views);
        removeAllViewsInLayout();
    }

    public void setRecyclerListener(RecyclerListener listener) { mRecycler.listener = listener; }

    /** Lists from other apps do not exist here. */
    public void setRemoteViewsAdapter(Intent intent) {}
    public void deferNotifyDataSetChanged() {}
    public boolean onRemoteAdapterConnected() { return false; }
    public void onRemoteAdapterDisconnected() {}

    /** Keeps the views that went away, for the next rows of the same kind. */
    final class Recycler {
        RecyclerListener listener;
        private ArrayList<View>[] heaps = heaps(1);
        /** Views that stay as they are during a layout. */
        private View[] kept = new View[0];
        private int keptFirst, keptCount;
        private final ArrayList<View> skipped = new ArrayList<>();
        /** Views that are in the middle of something, such as an animation, and so belong to one place only. */
        private SparseArray<View> busy;
        private LongSparseArray<View> busyById;

        @SuppressWarnings("unchecked")
        private ArrayList<View>[] heaps(int count) {
            ArrayList<View>[] made = new ArrayList[count];
            for (int i = 0; i < count; i++) made[i] = new ArrayList<>();
            return made;
        }

        void types(int count) {
            if (count < 1) throw new IllegalArgumentException("Can't have a viewTypeCount < 1");
            heaps = heaps(count);
        }

        void keep(int count, int first) {
            if (kept.length < count) kept = new View[count];
            keptFirst = first;
            keptCount = count;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                // Headers and footers come back from the adapter itself.
                kept[i] = paramsOf(child).viewType == ITEM_VIEW_TYPE_HEADER_OR_FOOTER ? null : child;
            }
        }

        View kept(int position) {
            int index = position - keptFirst;
            if (index < 0 || index >= keptCount) return null;
            View view = kept[index];
            kept[index] = null;
            return view;
        }

        void scrapKept() {
            for (int i = 0; i < keptCount; i++) {
                View view = kept[i];
                kept[i] = null;
                if (view != null) add(view, keptFirst + i);
            }
            keptCount = 0;
            dropSkipped();
            // As many as are on the screen are enough.
            int most = Math.max(4, getChildCount());
            for (ArrayList<View> heap : heaps) {
                while (heap.size() > most) removeDetachedView(heap.remove(heap.size() - 1), false);
            }
        }

        void add(View view, int position) {
            LayoutParams params = paramsOf(view);
            params.from = position;
            int type = params.viewType;
            if (type == ITEM_VIEW_TYPE_HEADER_OR_FOOTER) return;
            if (type < 0 || type >= heaps.length) {
                skipped.add(view);
                return;
            }
            view.dispatchStartTemporaryDetach();
            if (view.hasTransientState()) {
                if (mAdapter != null && mAdapter.hasStableIds()) {
                    if (busyById == null) busyById = new LongSparseArray<>();
                    busyById.put(params.itemId, view);
                } else if (!mDataChanged) {
                    if (busy == null) busy = new SparseArray<>();
                    busy.put(position, view);
                } else {
                    skipped.add(view);
                }
                return;
            }
            heaps[type].add(view);
            if (listener != null) listener.onMovedToScrapHeap(view);
        }

        View find(int position) {
            int type = mAdapter.getItemViewType(position);
            if (busyById != null && busyById.size() > 0) {
                long id = mAdapter.getItemId(position);
                View view = busyById.get(id);
                if (view != null) {
                    busyById.remove(id);
                    if (paramsOf(view).viewType == type) return view;
                    removeDetachedView(view, false);
                }
            }
            if (busy != null && busy.size() > 0) {
                View view = busy.get(position);
                if (view != null) {
                    busy.remove(position);
                    if (paramsOf(view).viewType == type) return view;
                    removeDetachedView(view, false);
                }
            }
            if (type < 0 || type >= heaps.length) return null;
            ArrayList<View> heap = heaps[type];
            int size = heap.size();
            for (int i = 0; i < size; i++) {
                ViewGroup.LayoutParams params = heap.get(i).getLayoutParams();
                // The same place needs the least change.
                if (params instanceof LayoutParams && ((LayoutParams) params).from == position) return heap.remove(i);
            }
            return size > 0 ? heap.remove(size - 1) : null;
        }

        void dropSkipped() {
            for (int i = skipped.size() - 1; i >= 0; i--) removeDetachedView(skipped.get(i), false);
            skipped.clear();
        }

        void clearTransient() {
            if (busy != null) {
                for (int i = busy.size() - 1; i >= 0; i--) removeDetachedView(busy.valueAt(i), false);
                busy.clear();
            }
            if (busyById != null) {
                for (int i = busyById.size() - 1; i >= 0; i--) removeDetachedView(busyById.valueAt(i), false);
                busyById.clear();
            }
        }

        void clear() {
            for (ArrayList<View> heap : heaps) {
                for (int i = heap.size() - 1; i >= 0; i--) removeDetachedView(heap.get(i), false);
                heap.clear();
            }
            clearTransient();
            dropSkipped();
        }

        void giveAll(List<View> views) {
            for (ArrayList<View> heap : heaps) {
                views.addAll(heap);
                heap.clear();
            }
        }
    }

    // ---- What survives the end of an activity

    static class SavedState extends BaseSavedState {
        long selectedId, firstId = INVALID_ROW_ID;
        int viewTop, position, checkedCount;
        String filter;
        boolean inActionMode;
        SparseBooleanArray checks;
        long[] ids;
        int[] places;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            selectedId = in.readLong();
            firstId = in.readLong();
            viewTop = in.readInt();
            position = in.readInt();
            filter = in.readString();
            inActionMode = in.readByte() != 0;
            checkedCount = in.readInt();
            checks = in.readSparseBooleanArray();
            ids = in.createLongArray();
            places = in.createIntArray();
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeLong(selectedId);
            out.writeLong(firstId);
            out.writeInt(viewTop);
            out.writeInt(position);
            out.writeString(filter);
            out.writeByte((byte) (inActionMode ? 1 : 0));
            out.writeInt(checkedCount);
            out.writeSparseBooleanArray(checks);
            out.writeLongArray(ids);
            out.writeIntArray(places);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        boolean full = getChildCount() > 0 && mItemCount > 0;
        out.selectedId = getSelectedItemId();
        if (out.selectedId >= 0 && full) {
            View view = getSelectedView();
            out.viewTop = view == null ? 0 : view.getTop();
            out.position = getSelectedItemPosition();
        } else if (full && mFirstPosition > 0) {
            out.viewTop = getChildAt(0).getTop();
            out.position = Math.min(mFirstPosition, mItemCount - 1);
            out.firstId = mAdapter.getItemId(out.position);
        } else {
            out.selectedId = INVALID_ROW_ID;
            if (full) out.viewTop = getChildAt(0).getTop();
        }
        if (filterText != null) out.filter = filterText.toString();
        out.inActionMode = mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL && choiceAction != null;
        if (mCheckStates != null) out.checks = mCheckStates.clone();
        if (mCheckedIdStates != null) {
            int count = mCheckedIdStates.size();
            out.ids = new long[count];
            out.places = new int[count];
            for (int i = 0; i < count; i++) {
                out.ids[i] = mCheckedIdStates.keyAt(i);
                out.places[i] = mCheckedIdStates.valueAt(i);
            }
        }
        out.checkedCount = checkedCount;
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        mDataChanged = true;
        if (saved.selectedId >= 0) {
            mNeedSync = mSyncSelected = true;
            mSyncRowId = saved.selectedId;
            mSyncPosition = saved.position;
            mSpecificTop = saved.viewTop;
        } else if (saved.firstId != INVALID_ROW_ID || saved.viewTop != 0) {
            setSelectedPositionInt(INVALID_POSITION);
            setNextSelectedPositionInt(INVALID_POSITION);
            mSelectorPosition = INVALID_POSITION;
            mNeedSync = true;
            mSyncSelected = false;
            mSyncRowId = saved.firstId;
            mSyncPosition = saved.position;
            mSpecificTop = saved.viewTop;
        }
        setFilterText(saved.filter);
        if (saved.checks != null) mCheckStates = saved.checks;
        if (saved.ids != null) {
            mCheckedIdStates = new LongSparseArray<>();
            for (int i = 0; i < saved.ids.length; i++) mCheckedIdStates.put(saved.ids[i], saved.places[i]);
        }
        checkedCount = saved.checkedCount;
        if (saved.inActionMode && mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL && multiChoice != null) choiceAction = startActionMode(multiChoice);
        requestLayout();
    }
}
