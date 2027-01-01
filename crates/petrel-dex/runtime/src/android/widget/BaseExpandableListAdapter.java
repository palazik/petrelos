// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.DataSetObservable;
import android.database.DataSetObserver;

public abstract class BaseExpandableListAdapter implements ExpandableListAdapter, HeterogeneousExpandableList {
    private final DataSetObservable watchers = new DataSetObservable();

    public BaseExpandableListAdapter() {}

    public void registerDataSetObserver(DataSetObserver observer) { watchers.registerObserver(observer); }
    public void unregisterDataSetObserver(DataSetObserver observer) { watchers.unregisterObserver(observer); }
    public void notifyDataSetInvalidated() { watchers.notifyInvalidated(); }
    public void notifyDataSetChanged() { watchers.notifyChanged(); }
    public boolean areAllItemsEnabled() { return true; }
    public void onGroupCollapsed(int groupPosition) {}
    public void onGroupExpanded(int groupPosition) {}
    /** The first bit tells children from groups. 31 bits are for the group, 32 for the child. */
    public long getCombinedChildId(long groupId, long childId) { return 1L << 63 | (groupId & 0x7fffffffL) << 32 | childId & 0xffffffffL; }
    public long getCombinedGroupId(long groupId) { return (groupId & 0x7fffffffL) << 32; }
    public boolean isEmpty() { return getGroupCount() == 0; }
    public int getChildType(int groupPosition, int childPosition) { return 0; }
    public int getChildTypeCount() { return 1; }
    public int getGroupType(int groupPosition) { return 0; }
    public int getGroupTypeCount() { return 1; }
}
