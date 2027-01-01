// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.database.DataSetObserver;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.ContextMenu;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public abstract class AdapterView<T extends Adapter> extends ViewGroup {
    public interface OnItemClickListener {
        void onItemClick(AdapterView<?> parent, View view, int position, long id);
    }

    public interface OnItemLongClickListener {
        boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id);
    }

    public interface OnItemSelectedListener {
        void onItemSelected(AdapterView<?> parent, View view, int position, long id);
        void onNothingSelected(AdapterView<?> parent);
    }

    public static class AdapterContextMenuInfo implements ContextMenu.ContextMenuInfo {
        public View targetView;
        public int position;
        public long id;

        public AdapterContextMenuInfo(View targetView, int position, long id) {
            this.targetView = targetView;
            this.position = position;
            this.id = id;
        }
    }

    public static final int ITEM_VIEW_TYPE_IGNORE = -1, ITEM_VIEW_TYPE_HEADER_OR_FOOTER = -2;
    public static final int INVALID_POSITION = -1;
    public static final long INVALID_ROW_ID = Long.MIN_VALUE;

    /** What the things on the screen are, and what is chosen. The names are Android's, as libraries look for some of them. */
    int mFirstPosition, mItemCount, mOldItemCount;
    int mSelectedPosition = INVALID_POSITION, mNextSelectedPosition = INVALID_POSITION;
    long mSelectedRowId = INVALID_ROW_ID, mNextSelectedRowId = INVALID_ROW_ID;
    int mOldSelectedPosition = INVALID_POSITION;
    long mOldSelectedRowId = INVALID_ROW_ID;
    boolean mDataChanged, mInLayout, mBlockLayoutRequests;
    /** What to find again after the data has changed: the place, its number in the data and where it was. */
    boolean mNeedSync, mSyncSelected;
    int mSyncPosition, mSpecificTop;
    long mSyncRowId = INVALID_ROW_ID;

    OnItemSelectedListener mOnItemSelectedListener;
    OnItemClickListener mOnItemClickListener;
    OnItemLongClickListener mOnItemLongClickListener;
    private View empty;
    private boolean wantsFocus, wantsFocusInTouchMode;
    private Runnable telling;

    public AdapterView(Context context) { this(context, null); }
    public AdapterView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AdapterView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AdapterView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        wantsFocus = isFocusable();
        wantsFocusInTouchMode = isFocusableInTouchMode();
    }

    public void setOnItemClickListener(OnItemClickListener listener) { mOnItemClickListener = listener; }
    public final OnItemClickListener getOnItemClickListener() { return mOnItemClickListener; }

    public boolean performItemClick(View view, int position, long id) {
        boolean done = false;
        if (mOnItemClickListener != null) {
            playSoundEffect(SoundEffectConstants.CLICK);
            mOnItemClickListener.onItemClick(this, view, position, id);
            done = true;
        }
        if (view != null) view.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED);
        return done;
    }

    public void setOnItemLongClickListener(OnItemLongClickListener listener) {
        if (!isLongClickable()) setLongClickable(true);
        mOnItemLongClickListener = listener;
    }

    public final OnItemLongClickListener getOnItemLongClickListener() { return mOnItemLongClickListener; }
    public void setOnItemSelectedListener(OnItemSelectedListener listener) { mOnItemSelectedListener = listener; }
    public final OnItemSelectedListener getOnItemSelectedListener() { return mOnItemSelectedListener; }

    public abstract T getAdapter();
    public abstract void setAdapter(T adapter);

    private static UnsupportedOperationException not(String what) {
        return new UnsupportedOperationException(what + " is not supported in AdapterView");
    }

    @Override public void addView(View child) { throw not("addView(View)"); }
    @Override public void addView(View child, int index) { throw not("addView(View, int)"); }
    @Override public void addView(View child, LayoutParams params) { throw not("addView(View, LayoutParams)"); }
    @Override public void addView(View child, int index, LayoutParams params) { throw not("addView(View, int, LayoutParams)"); }
    @Override public void removeView(View child) { throw not("removeView(View)"); }
    @Override public void removeViewAt(int index) { throw not("removeViewAt(int)"); }
    @Override public void removeAllViews() { throw not("removeAllViews()"); }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}

    public int getSelectedItemPosition() { return mNextSelectedPosition; }
    public long getSelectedItemId() { return mNextSelectedRowId; }
    public abstract View getSelectedView();

    public Object getSelectedItem() {
        T adapter = getAdapter();
        int selection = getSelectedItemPosition();
        return adapter != null && adapter.getCount() > 0 && selection >= 0 ? adapter.getItem(selection) : null;
    }

    public int getCount() { return mItemCount; }

    public int getPositionForView(View view) {
        View item = view;
        try {
            for (View up = (View) item.getParent(); up != null && up != this; up = (View) item.getParent()) item = up;
        } catch (ClassCastException e) {
            return INVALID_POSITION;
        }
        for (int i = getChildCount() - 1; i >= 0; i--) {
            if (getChildAt(i) == item) return mFirstPosition + i;
        }
        return INVALID_POSITION;
    }

    public int getFirstVisiblePosition() { return mFirstPosition; }
    public int getLastVisiblePosition() { return mFirstPosition + getChildCount() - 1; }
    public abstract void setSelection(int position);

    public void setEmptyView(View emptyView) {
        empty = emptyView;
        T adapter = getAdapter();
        showEmpty(adapter == null || adapter.isEmpty());
    }

    public View getEmptyView() { return empty; }
    boolean isInFilterMode() { return false; }

    @Override public void setFocusable(boolean focusable) {
        T adapter = getAdapter();
        boolean nothing = adapter == null || adapter.getCount() == 0;
        wantsFocus = focusable;
        if (!focusable) wantsFocusInTouchMode = false;
        super.setFocusable(focusable && (!nothing || isInFilterMode()));
    }

    @Override public void setFocusableInTouchMode(boolean focusable) {
        T adapter = getAdapter();
        boolean nothing = adapter == null || adapter.getCount() == 0;
        wantsFocusInTouchMode = focusable;
        if (focusable) wantsFocus = true;
        super.setFocusableInTouchMode(focusable && (!nothing || isInFilterMode()));
    }

    /** An empty list takes no focus and makes room for its "nothing here" view. */
    void checkFocus() {
        T adapter = getAdapter();
        boolean focusable = adapter != null && adapter.getCount() > 0 || isInFilterMode();
        super.setFocusableInTouchMode(focusable && wantsFocusInTouchMode);
        super.setFocusable(focusable && wantsFocus);
        if (empty != null) showEmpty(adapter == null || adapter.isEmpty());
    }

    private void showEmpty(boolean nothing) {
        if (isInFilterMode()) nothing = false;
        if (!nothing) {
            if (empty != null) empty.setVisibility(GONE);
            setVisibility(VISIBLE);
            return;
        }
        if (empty != null) {
            empty.setVisibility(VISIBLE);
            setVisibility(GONE);
        } else {
            setVisibility(VISIBLE);
        }
        // Nobody lays out what is gone, and the old things have to go too.
        if (mDataChanged) onLayout(false, getLeft(), getTop(), getRight(), getBottom());
    }

    public Object getItemAtPosition(int position) {
        T adapter = getAdapter();
        return adapter == null || position < 0 ? null : adapter.getItem(position);
    }

    public long getItemIdAtPosition(int position) {
        T adapter = getAdapter();
        return adapter == null || position < 0 ? INVALID_ROW_ID : adapter.getItemId(position);
    }

    @Override public void setOnClickListener(OnClickListener l) {
        throw new RuntimeException("Don't call setOnClickListener for an AdapterView. You probably want setOnItemClickListener instead");
    }

    @Override protected void dispatchSaveInstanceState(SparseArray<Parcelable> container) { dispatchFreezeSelfOnly(container); }
    @Override protected void dispatchRestoreInstanceState(SparseArray<Parcelable> container) { dispatchThawSelfOnly(container); }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (telling != null) removeCallbacks(telling);
        telling = null;
    }

    @Override protected boolean canAnimate() { return super.canAnimate() && mItemCount > 0; }

    class AdapterDataSetObserver extends DataSetObserver {
        private Parcelable saved;

        @Override public void onChanged() {
            mDataChanged = true;
            mOldItemCount = mItemCount;
            mItemCount = getAdapter().getCount();
            if (getAdapter().hasStableIds() && saved != null && mOldItemCount == 0 && mItemCount > 0) {
                // The same data is back after it was gone for a moment.
                AdapterView.this.onRestoreInstanceState(saved);
                saved = null;
            } else {
                rememberSyncState();
            }
            checkFocus();
            requestLayout();
        }

        @Override public void onInvalidated() {
            mDataChanged = true;
            if (getAdapter().hasStableIds()) saved = AdapterView.this.onSaveInstanceState();
            mOldItemCount = mItemCount;
            mItemCount = 0;
            mSelectedPosition = mNextSelectedPosition = INVALID_POSITION;
            mSelectedRowId = mNextSelectedRowId = INVALID_ROW_ID;
            mNeedSync = false;
            checkFocus();
            requestLayout();
        }

        public void clearSavedState() { saved = null; }
    }

    /** Tells of another selection, if there is one. During a layout it waits until that is over. */
    void selectionChanged() {
        if (mOnItemSelectedListener == null) return;
        if (!mInLayout && !mBlockLayoutRequests) {
            tell();
            return;
        }
        if (telling == null) {
            telling = new Runnable() {
                @Override public void run() {
                    if (mDataChanged) {
                        // The next layout brings another one.
                        if (getAdapter() != null) post(this);
                        return;
                    }
                    tell();
                }
            };
        } else {
            removeCallbacks(telling);
        }
        post(telling);
    }

    private void tell() {
        if (mOnItemSelectedListener == null) return;
        int selection = getSelectedItemPosition();
        if (selection >= 0 && selection < mItemCount) {
            mOnItemSelectedListener.onItemSelected(this, getSelectedView(), selection, getAdapter().getItemId(selection));
        } else {
            mOnItemSelectedListener.onNothingSelected(this);
        }
    }

    void checkSelectionChanged() {
        if (mSelectedPosition == mOldSelectedPosition && mSelectedRowId == mOldSelectedRowId) return;
        selectionChanged();
        mOldSelectedPosition = mSelectedPosition;
        mOldSelectedRowId = mSelectedRowId;
    }

    /** Finds a place for the selection in the changed data, or none. */
    void handleDataChanged() {
        boolean found = false;
        if (mItemCount > 0) {
            if (mNeedSync) {
                mNeedSync = false;
                int place = findSyncPosition();
                if (place >= 0 && lookForSelectablePosition(place, true) == place) {
                    setNextSelectedPositionInt(place);
                    found = true;
                }
            }
            if (!found) {
                int place = Math.max(0, Math.min(mItemCount - 1, getSelectedItemPosition()));
                int selectable = lookForSelectablePosition(place, true);
                if (selectable < 0) selectable = lookForSelectablePosition(place, false);
                if (selectable >= 0) {
                    setNextSelectedPositionInt(selectable);
                    checkSelectionChanged();
                    found = true;
                }
            }
        }
        if (!found) {
            mSelectedPosition = mNextSelectedPosition = INVALID_POSITION;
            mSelectedRowId = mNextSelectedRowId = INVALID_ROW_ID;
            mNeedSync = false;
            checkSelectionChanged();
        }
    }

    /** Looks for the wanted thing around its old place. */
    int findSyncPosition() {
        int count = mItemCount;
        T adapter = getAdapter();
        if (count == 0 || adapter == null || mSyncRowId == INVALID_ROW_ID) return INVALID_POSITION;
        int seed = Math.max(0, Math.min(count - 1, mSyncPosition));
        long until = android.os.SystemClock.uptimeMillis() + 100;
        for (int away = 0; away < count; away++) {
            int down = seed + away, up = seed - away;
            if (down >= count && up < 0) break;
            if (down < count && adapter.getItemId(down) == mSyncRowId) return down;
            if (away > 0 && up >= 0 && adapter.getItemId(up) == mSyncRowId) return up;
            if ((away & 63) == 63 && android.os.SystemClock.uptimeMillis() > until) break;
        }
        return INVALID_POSITION;
    }

    int lookForSelectablePosition(int position, boolean lookDown) { return position; }

    void setSelectedPositionInt(int position) {
        mSelectedPosition = position;
        mSelectedRowId = getItemIdAtPosition(position);
    }

    void setNextSelectedPositionInt(int position) {
        mNextSelectedPosition = position;
        mNextSelectedRowId = getItemIdAtPosition(position);
        // A wish from before must not win against this one.
        if (mNeedSync && mSyncSelected && position >= 0) {
            mSyncPosition = position;
            mSyncRowId = mNextSelectedRowId;
        }
    }

    void rememberSyncState() {
        if (getChildCount() == 0) return;
        mNeedSync = true;
        mSyncSelected = mSelectedPosition >= 0;
        if (mSyncSelected) {
            View view = getChildAt(mSelectedPosition - mFirstPosition);
            mSyncRowId = mNextSelectedRowId;
            mSyncPosition = mNextSelectedPosition;
            if (view != null) mSpecificTop = view.getTop();
        } else {
            T adapter = getAdapter();
            mSyncRowId = mFirstPosition >= 0 && mFirstPosition < adapter.getCount() ? adapter.getItemId(mFirstPosition) : NO_ID;
            mSyncPosition = mFirstPosition;
            mSpecificTop = getChildAt(0).getTop();
        }
    }

    @Override public CharSequence getAccessibilityClassName() { return AdapterView.class.getName(); }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        View selected = getSelectedView();
        info.setScrollable(getCount() > getChildCount());
        if (selected != null) info.setEnabled(selected.isEnabled());
    }

    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setCurrentItemIndex(getSelectedItemPosition());
        event.setFromIndex(getFirstVisiblePosition());
        event.setToIndex(getLastVisiblePosition());
        event.setItemCount(getCount());
    }
}
