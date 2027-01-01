// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.ContextMenu;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import petrel.Glyph;
import petrel.Looks;

public class ExpandableListView extends ListView {
    public static final int PACKED_POSITION_TYPE_GROUP = 0, PACKED_POSITION_TYPE_CHILD = 1, PACKED_POSITION_TYPE_NULL = 2;
    public static final long PACKED_POSITION_VALUE_NULL = 0xffffffffL;
    public static final int CHILD_INDICATOR_INHERIT = -1;

    public interface OnGroupCollapseListener {
        void onGroupCollapse(int groupPosition);
    }

    public interface OnGroupExpandListener {
        void onGroupExpand(int groupPosition);
    }

    public interface OnGroupClickListener {
        boolean onGroupClick(ExpandableListView parent, View v, int groupPosition, long id);
    }

    public interface OnChildClickListener {
        boolean onChildClick(ExpandableListView parent, View v, int groupPosition, int childPosition, long id);
    }

    public static class ExpandableListContextMenuInfo implements ContextMenu.ContextMenuInfo {
        public View targetView;
        public long packedPosition;
        public long id;

        public ExpandableListContextMenuInfo(View targetView, long packedPosition, long id) {
            this.targetView = targetView;
            this.packedPosition = packedPosition;
            this.id = id;
        }
    }

    private static final int[] LOOK = {android.R.attr.groupIndicator, android.R.attr.childIndicator, android.R.attr.indicatorLeft,
        android.R.attr.indicatorRight, android.R.attr.childIndicatorLeft, android.R.attr.childIndicatorRight, android.R.attr.childDivider,
        android.R.attr.indicatorStart, android.R.attr.indicatorEnd, android.R.attr.childIndicatorStart, android.R.attr.childIndicatorEnd};
    /** Of a group: nothing, open, empty, both. */
    private static final int[][] STATES = {{}, {android.R.attr.state_expanded}, {android.R.attr.state_empty},
        {android.R.attr.state_expanded, android.R.attr.state_empty}};
    private static final int[] LAST = {android.R.attr.state_last};

    private ExpandableListConnector connector;
    private ExpandableListAdapter groups;
    private Drawable groupIndicator, childIndicator, childDivider;
    private int left, right, childLeft, childRight;
    private final Rect box = new Rect();
    private OnGroupCollapseListener collapsed;
    private OnGroupExpandListener expanded;
    private OnGroupClickListener groupClick;
    private OnChildClickListener childClick;

    public ExpandableListView(Context context) { this(context, null); }
    public ExpandableListView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.expandableListViewStyle); }
    public ExpandableListView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ExpandableListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        groupIndicator = a.getDrawable(0);
        if (groupIndicator == null && !Looks.said(attrs, android.R.attr.groupIndicator)) {
            groupIndicator = new Glyph(Glyph.OPENS, 24, Looks.color(context, android.R.attr.colorControlNormal, 0xff808080));
        }
        childIndicator = a.getDrawable(1);
        left = a.getDimensionPixelSize(a.hasValue(7) ? 7 : 2, a.hasValue(7) || a.hasValue(2) ? 0 : Looks.dp(6));
        right = a.getDimensionPixelSize(a.hasValue(8) ? 8 : 3, 0);
        if (right == 0 && groupIndicator != null) right = left + groupIndicator.getIntrinsicWidth();
        childLeft = a.getDimensionPixelSize(a.hasValue(9) ? 9 : 4, CHILD_INDICATOR_INHERIT);
        childRight = a.getDimensionPixelSize(a.hasValue(10) ? 10 : 5, CHILD_INDICATOR_INHERIT);
        childDivider = a.getDrawable(6);
        a.recycle();
    }

    // ---- The adapter

    @Override public void setAdapter(ListAdapter adapter) {
        throw new RuntimeException("For ExpandableListView, use setAdapter(ExpandableListAdapter) instead of setAdapter(ListAdapter)");
    }

    @Override public ListAdapter getAdapter() { return super.getAdapter(); }

    public void setAdapter(ExpandableListAdapter adapter) {
        if (connector != null) connector.leave();
        groups = adapter;
        connector = adapter == null ? null : new ExpandableListConnector(adapter);
        super.setAdapter(connector);
    }

    public ExpandableListAdapter getExpandableListAdapter() { return groups; }

    private boolean fixed(int position) { return position < getHeaderViewsCount() || position >= mItemCount - getFooterViewsCount(); }

    // ---- Opening and closing

    public boolean expandGroup(int groupPos) { return expandGroup(groupPos, false); }

    public boolean expandGroup(int groupPos, boolean animate) {
        if (connector == null || !connector.expand(groupPos)) return false;
        if (expanded != null) expanded.onGroupExpand(groupPos);
        if (animate) {
            int header = getHeaderViewsCount(), at = connector.flat(groupPos, -1) + header;
            smoothScrollToPosition(at + groups.getChildrenCount(groupPos), at);
        }
        return true;
    }

    public boolean collapseGroup(int groupPos) {
        if (connector == null || !connector.collapse(groupPos)) return false;
        if (collapsed != null) collapsed.onGroupCollapse(groupPos);
        return true;
    }

    public boolean isGroupExpanded(int groupPosition) { return connector != null && connector.isOpen(groupPosition); }

    @Override public boolean performItemClick(View v, int position, long id) {
        if (fixed(position)) return super.performItemClick(v, position, id);
        long place = connector.packed(position - getHeaderViewsCount());
        int group = getPackedPositionGroup(place), child = getPackedPositionChild(place);
        long own = childOrGroupId(group, child);
        if (child < 0) {
            if (groupClick != null && groupClick.onGroupClick(this, v, group, own)) return true;
            playSoundEffect(SoundEffectConstants.CLICK);
            if (isGroupExpanded(group)) collapseGroup(group);
            else expandGroup(group, true);
            return true;
        }
        if (childClick == null) return false;
        playSoundEffect(SoundEffectConstants.CLICK);
        return childClick.onChildClick(this, v, group, child, own);
    }

    private long childOrGroupId(int group, int child) { return child < 0 ? groups.getGroupId(group) : groups.getChildId(group, child); }

    /** Lists of groups tell of clicks in their own way. */
    @Override public void setOnItemClickListener(OnItemClickListener l) { super.setOnItemClickListener(l); }
    public void setOnGroupCollapseListener(OnGroupCollapseListener listener) { collapsed = listener; }
    public void setOnGroupExpandListener(OnGroupExpandListener listener) { expanded = listener; }
    public void setOnGroupClickListener(OnGroupClickListener listener) { groupClick = listener; }
    public void setOnChildClickListener(OnChildClickListener listener) { childClick = listener; }

    // ---- Positions

    public static int getPackedPositionType(long packedPosition) {
        if (packedPosition == PACKED_POSITION_VALUE_NULL) return PACKED_POSITION_TYPE_NULL;
        return packedPosition < 0 ? PACKED_POSITION_TYPE_CHILD : PACKED_POSITION_TYPE_GROUP;
    }

    public static int getPackedPositionGroup(long packedPosition) {
        return packedPosition == PACKED_POSITION_VALUE_NULL ? -1 : (int) ((packedPosition & 0x7fffffffffffffffL) >> 32);
    }

    public static int getPackedPositionChild(long packedPosition) {
        return packedPosition == PACKED_POSITION_VALUE_NULL || packedPosition >= 0 ? -1 : (int) packedPosition;
    }

    public static long getPackedPositionForChild(int groupPosition, int childPosition) {
        return 1L << 63 | (groupPosition & 0x7fffffffL) << 32 | childPosition & 0xffffffffL;
    }

    public static long getPackedPositionForGroup(int groupPosition) { return (groupPosition & 0x7fffffffL) << 32; }

    public long getExpandableListPosition(int flatListPosition) {
        return connector == null || fixed(flatListPosition) ? PACKED_POSITION_VALUE_NULL : connector.packed(flatListPosition - getHeaderViewsCount());
    }

    public int getFlatListPosition(long packedPosition) {
        int group = getPackedPositionGroup(packedPosition), child = getPackedPositionChild(packedPosition);
        return connector.flat(group, child) + getHeaderViewsCount();
    }

    public long getSelectedPosition() { return getExpandableListPosition(getSelectedItemPosition()); }

    public long getSelectedId() {
        long place = getSelectedPosition();
        return place == PACKED_POSITION_VALUE_NULL ? -1 : childOrGroupId(getPackedPositionGroup(place), getPackedPositionChild(place));
    }

    public void setSelectedGroup(int groupPosition) { setSelection(connector.flat(groupPosition, -1) + getHeaderViewsCount()); }

    public boolean setSelectedChild(int groupPosition, int childPosition, boolean shouldExpandGroup) {
        if (!isGroupExpanded(groupPosition)) {
            if (!shouldExpandGroup) return false;
            expandGroup(groupPosition);
        }
        setSelection(connector.flat(groupPosition, childPosition) + getHeaderViewsCount());
        return true;
    }

    @Override ContextMenu.ContextMenuInfo createContextMenuInfo(View view, int flat, long id) {
        if (fixed(flat)) return new AdapterContextMenuInfo(view, flat, id);
        long place = connector.packed(flat - getHeaderViewsCount());
        return new ExpandableListContextMenuInfo(view, place, childOrGroupId(getPackedPositionGroup(place), getPackedPositionChild(place)));
    }

    // ---- Drawing

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (groupIndicator == null && childIndicator == null || connector == null) return;
        int headers = getHeaderViewsCount(), saved = 0, high = getHeight();
        boolean clip = getClipToPadding(), mirror = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        if (clip) {
            saved = canvas.save();
            canvas.clipRect(getPaddingLeft(), getScrollY() + getPaddingTop(), getWidth() - getPaddingRight(), getScrollY() + high - getPaddingBottom());
        }
        for (int i = 0, count = getChildCount(); i < count; i++) {
            int flat = mFirstPosition + i;
            if (fixed(flat)) continue;
            View item = getChildAt(i);
            if (item.getBottom() < 0 || item.getTop() > high) continue;
            long place = connector.packed(flat - headers);
            int group = getPackedPositionGroup(place), child = getPackedPositionChild(place);
            Drawable sign = child < 0 ? groupIndicator : childIndicator;
            if (sign == null) continue;
            int from = child < 0 || childLeft == CHILD_INDICATOR_INHERIT ? left : childLeft;
            int to = child < 0 || childRight == CHILD_INDICATOR_INHERIT ? right : childRight;
            if (from >= to) continue;
            if (sign.isStateful()) {
                if (child < 0) sign.setState(STATES[(isGroupExpanded(group) ? 1 : 0) + (connector.isEmptyGroup(group) ? 2 : 0)]);
                else sign.setState(child == groups.getChildrenCount(group) - 1 ? LAST : STATES[0]);
            }
            from += getPaddingLeft();
            to += getPaddingLeft();
            if (mirror) {
                int width = getWidth(), keep = from;
                from = width - to;
                to = width - keep;
            }
            box.set(from, item.getTop(), to, item.getBottom());
            sign.setBounds(box);
            sign.draw(canvas);
        }
        if (clip) canvas.restoreToCount(saved);
    }

    /** Between two children the line may be another one. */
    @Override void drawDivider(Canvas canvas, Drawable divider, int position) {
        if (childDivider != null && connector != null && !fixed(position)) {
            long place = connector.packed(position - getHeaderViewsCount());
            int group = getPackedPositionGroup(place), child = getPackedPositionChild(place);
            if (child >= 0 && child < groups.getChildrenCount(group) - 1 || child < 0 && isGroupExpanded(group) && !connector.isEmptyGroup(group)) {
                childDivider.setBounds(divider.getBounds());
                childDivider.draw(canvas);
                return;
            }
        }
        super.drawDivider(canvas, divider, position);
    }

    public void setChildDivider(Drawable childDivider) { this.childDivider = childDivider; }

    public void setChildIndicator(Drawable childIndicator) {
        this.childIndicator = childIndicator;
        invalidate();
    }

    public void setChildIndicatorBounds(int left, int right) {
        childLeft = left;
        childRight = right;
        invalidate();
    }

    public void setChildIndicatorBoundsRelative(int start, int end) { setChildIndicatorBounds(start, end); }

    public void setGroupIndicator(Drawable groupIndicator) {
        this.groupIndicator = groupIndicator;
        if (right == 0 && groupIndicator != null) right = left + groupIndicator.getIntrinsicWidth();
        invalidate();
    }

    public void setIndicatorBounds(int left, int right) {
        this.left = left;
        this.right = right;
        invalidate();
    }

    public void setIndicatorBoundsRelative(int start, int end) { setIndicatorBounds(start, end); }

    // ---- State

    static class SavedState extends BaseSavedState {
        ArrayList<ExpandableListConnector.Open> open;

        SavedState(Parcelable superState, ArrayList<ExpandableListConnector.Open> open) {
            super(superState);
            this.open = open;
        }

        private SavedState(Parcel in) {
            super(in);
            open = new ArrayList<>();
            in.readTypedList(open, ExpandableListConnector.Open.CREATOR);
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeTypedList(open);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        return new SavedState(super.onSaveInstanceState(), connector == null ? null : new ArrayList<>(connector.openGroups()));
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        if (connector != null) connector.setOpenGroups(saved.open);
    }

    @Override public CharSequence getAccessibilityClassName() { return ExpandableListView.class.getName(); }

    @Override public void onInitializeAccessibilityNodeInfoForItem(View view, int position, AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfoForItem(view, position, info);
        if (connector == null || fixed(position)) return;
        long place = connector.packed(position - getHeaderViewsCount());
        int group = getPackedPositionGroup(place);
        if (getPackedPositionChild(place) >= 0 || connector.isEmptyGroup(group)) return;
        info.addAction(isGroupExpanded(group) ? AccessibilityNodeInfo.ACTION_COLLAPSE : AccessibilityNodeInfo.ACTION_EXPAND);
    }
}
