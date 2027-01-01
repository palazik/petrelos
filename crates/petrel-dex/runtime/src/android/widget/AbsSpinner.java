// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;

public abstract class AbsSpinner extends AdapterView<SpinnerAdapter> {
    private static final int[] LOOK = {android.R.attr.entries};

    SpinnerAdapter mAdapter;
    int mHeightMeasureSpec;
    /** Made while measuring and not laid out yet. */
    final SparseArray<View> made = new SparseArray<>();
    private AdapterDataSetObserver observer;
    private final Rect area = new Rect();

    public AbsSpinner(Context context) { this(context, null); }
    public AbsSpinner(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AbsSpinner(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AbsSpinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setFocusable(true);
        setWillNotDraw(false);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        CharSequence[] entries = a.getTextArray(0);
        a.recycle();
        if (entries == null) return;
        ArrayAdapter<CharSequence> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, entries);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        setAdapter(adapter);
    }

    @Override public void setAdapter(SpinnerAdapter adapter) {
        if (mAdapter != null) {
            mAdapter.unregisterDataSetObserver(observer);
            resetList();
        }
        mAdapter = adapter;
        mOldSelectedPosition = INVALID_POSITION;
        mOldSelectedRowId = INVALID_ROW_ID;
        if (mAdapter != null) {
            mOldItemCount = mItemCount;
            mItemCount = mAdapter.getCount();
            checkFocus();
            observer = new AdapterDataSetObserver();
            mAdapter.registerDataSetObserver(observer);
            int position = mItemCount > 0 ? 0 : INVALID_POSITION;
            setSelectedPositionInt(position);
            setNextSelectedPositionInt(position);
            if (mItemCount == 0) checkSelectionChanged();
        } else {
            checkFocus();
            resetList();
            checkSelectionChanged();
        }
        requestLayout();
    }

    void resetList() {
        mDataChanged = mNeedSync = false;
        removeAllViewsInLayout();
        made.clear();
        mOldSelectedPosition = INVALID_POSITION;
        mOldSelectedRowId = INVALID_ROW_ID;
        setSelectedPositionInt(INVALID_POSITION);
        setNextSelectedPositionInt(INVALID_POSITION);
        invalidate();
    }

    /** The view of a thing: the one on the screen, one that is already measured, or a new one. */
    View viewFor(int position) {
        View view = mDataChanged ? null : getChildAt(position - mFirstPosition);
        if (view != null && position >= mFirstPosition) return view;
        view = made.get(position);
        if (view != null) return view;
        view = mAdapter.getView(position, null, this);
        if (view.getLayoutParams() == null) {
            mBlockLayoutRequests = true;
            view.setLayoutParams(generateDefaultLayoutParams());
            mBlockLayoutRequests = false;
        }
        made.put(position, view);
        return view;
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mDataChanged) {
            made.clear();
            handleDataChanged();
        }
        int position = getSelectedItemPosition(), wide = 0, high = 0;
        if (position >= 0 && mAdapter != null && position < mAdapter.getCount()) {
            View view = viewFor(position);
            measureChild(view, widthMeasureSpec, heightMeasureSpec);
            wide = view.getMeasuredWidth();
            high = view.getMeasuredHeight();
        }
        high = Math.max(high + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight());
        wide = Math.max(wide + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth());
        setMeasuredDimension(resolveSizeAndState(wide, widthMeasureSpec, 0), resolveSizeAndState(high, heightMeasureSpec, 0));
        mHeightMeasureSpec = heightMeasureSpec;
    }

    @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public void setSelection(int position, boolean animate) {
        setSelectionInt(position, animate && mFirstPosition <= position && position <= mFirstPosition + getChildCount() - 1);
    }

    @Override public void setSelection(int position) {
        setNextSelectedPositionInt(position);
        requestLayout();
        invalidate();
    }

    void setSelectionInt(int position, boolean animate) {
        if (position == mOldSelectedPosition) return;
        mBlockLayoutRequests = true;
        int by = position - mSelectedPosition;
        setNextSelectedPositionInt(position);
        layout(by, animate);
        mBlockLayoutRequests = false;
    }

    abstract void layout(int delta, boolean animate);

    @Override public View getSelectedView() {
        return mItemCount > 0 && mSelectedPosition >= 0 ? getChildAt(mSelectedPosition - mFirstPosition) : null;
    }

    @Override public void requestLayout() { if (!mBlockLayoutRequests) super.requestLayout(); }
    @Override public SpinnerAdapter getAdapter() { return mAdapter; }
    @Override public int getCount() { return mItemCount; }

    public int pointToPosition(int x, int y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View child = getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            child.getHitRect(area);
            if (area.contains(x, y)) return mFirstPosition + i;
        }
        return INVALID_POSITION;
    }


    static class SavedState extends BaseSavedState {
        long selectedId;
        int position;

        SavedState(Parcelable superState) { super(superState); }

        SavedState(Parcel in) {
            super(in);
            selectedId = in.readLong();
            position = in.readInt();
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeLong(selectedId);
            out.writeInt(position);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    void save(SavedState out) {
        out.selectedId = getSelectedItemId();
        out.position = out.selectedId == INVALID_ROW_ID ? INVALID_POSITION : getSelectedItemPosition();
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        save(out);
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        if (saved.selectedId == INVALID_ROW_ID) return;
        mDataChanged = mNeedSync = mSyncSelected = true;
        mSyncRowId = saved.selectedId;
        mSyncPosition = saved.position;
        requestLayout();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.AbsSpinner"; }
}
