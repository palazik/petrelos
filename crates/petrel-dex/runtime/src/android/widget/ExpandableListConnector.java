// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.DataSetObserver;
import android.os.Parcel;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/** Makes one flat list of groups and the children of those groups that are open. */
class ExpandableListConnector extends BaseAdapter implements Filterable {
    /** An open group, as it is kept in saved states too. */
    static final class Open implements Parcelable {
        int group, flat, children;
        long id;

        Open(int group, long id) {
            this.group = group;
            this.id = id;
        }

        @Override public int describeContents() { return 0; }

        @Override public void writeToParcel(Parcel out, int flags) {
            out.writeInt(group);
            out.writeLong(id);
        }

        public static final Parcelable.Creator<Open> CREATOR = new Parcelable.Creator<Open>() {
            @Override public Open createFromParcel(Parcel in) { return new Open(in.readInt(), in.readLong()); }
            @Override public Open[] newArray(int size) { return new Open[size]; }
        };
    }

    final ExpandableListAdapter adapter;
    private ArrayList<Open> open = new ArrayList<>();
    private int children, most = Integer.MAX_VALUE;
    private final DataSetObserver observer = new DataSetObserver() {
        @Override public void onChanged() {
            renew(true);
            notifyDataSetChanged();
        }

        @Override public void onInvalidated() {
            renew(true);
            notifyDataSetInvalidated();
        }
    };

    ExpandableListConnector(ExpandableListAdapter adapter) {
        this.adapter = adapter;
        adapter.registerDataSetObserver(observer);
    }

    void leave() { adapter.unregisterDataSetObserver(observer); }

    /** Counts again. After a change of the data the open groups are found by their numbers. */
    private void renew(boolean find) {
        int groups = adapter.getGroupCount();
        if (find) {
            for (int i = open.size() - 1; i >= 0; i--) {
                Open one = open.get(i);
                if (one.group < groups && adapter.getGroupId(one.group) == one.id) continue;
                int place = find(one.id, one.group, groups);
                if (place < 0) open.remove(i);
                else one.group = place;
            }
            java.util.Collections.sort(open, (a, b) -> a.group - b.group);
        }
        children = 0;
        for (int i = 0; i < open.size(); i++) {
            Open one = open.get(i);
            one.flat = one.group + children;
            one.children = adapter.getChildrenCount(one.group);
            children += one.children;
        }
    }

    private int find(long id, int near, int groups) {
        for (int away = 1; away < groups; away++) {
            if (near + away < groups && adapter.getGroupId(near + away) == id) return near + away;
            if (near - away >= 0 && near - away < groups && adapter.getGroupId(near - away) == id) return near - away;
        }
        return near < groups && adapter.getGroupId(near) == id ? near : -1;
    }

    /** The last open group that is at or before a flat position, or null. */
    private Open before(int flat) {
        int low = 0, high = open.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (open.get(middle).flat <= flat) low = middle + 1;
            else high = middle;
        }
        return low == 0 ? null : open.get(low - 1);
    }

    /** What is at a flat position: a packed position as `ExpandableListView` has them. */
    long packed(int flat) {
        Open one = before(flat);
        if (one == null) return ExpandableListView.getPackedPositionForGroup(flat);
        int after = flat - one.flat;
        if (after == 0) return ExpandableListView.getPackedPositionForGroup(one.group);
        if (after <= one.children) return ExpandableListView.getPackedPositionForChild(one.group, after - 1);
        return ExpandableListView.getPackedPositionForGroup(one.group + after - one.children);
    }

    /** The flat position of a group. Inside of an open one it is that of a child. */
    int flat(int group, int child) {
        int before = 0;
        for (int i = 0; i < open.size(); i++) {
            Open one = open.get(i);
            if (one.group == group) return one.flat + 1 + child;
            if (one.group > group) break;
            before += one.children;
        }
        return group + before;
    }

    boolean isOpen(int group) { return index(group) >= 0; }

    private int index(int group) {
        for (int i = open.size() - 1; i >= 0; i--) if (open.get(i).group == group) return i;
        return -1;
    }

    boolean expand(int group) {
        if (group < 0 || group >= adapter.getGroupCount() || isOpen(group) || most <= 0) return false;
        if (open.size() >= most) collapse(open.get(0).group);
        Open one = new Open(group, adapter.getGroupId(group));
        int at = 0;
        while (at < open.size() && open.get(at).group < group) at++;
        open.add(at, one);
        renew(false);
        notifyDataSetChanged();
        adapter.onGroupExpanded(group);
        return true;
    }

    boolean collapse(int group) {
        int at = index(group);
        if (at < 0) return false;
        open.remove(at);
        renew(false);
        notifyDataSetChanged();
        adapter.onGroupCollapsed(group);
        return true;
    }

    ArrayList<Open> openGroups() { return open; }

    void setOpenGroups(ArrayList<Open> groups) {
        if (groups == null) return;
        int count = adapter.getGroupCount();
        open = new ArrayList<>();
        for (Open one : (List<Open>) groups) if (one.group < count) open.add(one);
        renew(true);
    }

    /** Whether nothing is inside of a group. */
    boolean isEmptyGroup(int group) { return adapter.getChildrenCount(group) == 0; }

    @Override public boolean areAllItemsEnabled() { return adapter.areAllItemsEnabled(); }

    @Override public boolean isEnabled(int position) {
        long place = packed(position);
        int child = ExpandableListView.getPackedPositionChild(place);
        return child < 0 || adapter.isChildSelectable(ExpandableListView.getPackedPositionGroup(place), child);
    }

    @Override public int getCount() { return adapter.getGroupCount() + children; }

    @Override public Object getItem(int position) {
        long place = packed(position);
        int group = ExpandableListView.getPackedPositionGroup(place), child = ExpandableListView.getPackedPositionChild(place);
        return child < 0 ? adapter.getGroup(group) : adapter.getChild(group, child);
    }

    @Override public long getItemId(int position) {
        long place = packed(position);
        int group = ExpandableListView.getPackedPositionGroup(place), child = ExpandableListView.getPackedPositionChild(place);
        long id = adapter.getGroupId(group);
        return child < 0 ? adapter.getCombinedGroupId(id) : adapter.getCombinedChildId(id, adapter.getChildId(group, child));
    }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        long place = packed(position);
        int group = ExpandableListView.getPackedPositionGroup(place), child = ExpandableListView.getPackedPositionChild(place);
        if (child < 0) return adapter.getGroupView(group, isOpen(group), convertView, parent);
        return adapter.getChildView(group, child, child == open.get(index(group)).children - 1, convertView, parent);
    }

    @Override public int getItemViewType(int position) {
        long place = packed(position);
        int group = ExpandableListView.getPackedPositionGroup(place), child = ExpandableListView.getPackedPositionChild(place);
        if (!(adapter instanceof HeterogeneousExpandableList)) return child < 0 ? 0 : 1;
        HeterogeneousExpandableList kinds = (HeterogeneousExpandableList) adapter;
        return child < 0 ? kinds.getGroupType(group) : kinds.getChildType(group, child) + kinds.getGroupTypeCount();
    }

    @Override public int getViewTypeCount() {
        if (!(adapter instanceof HeterogeneousExpandableList)) return 2;
        HeterogeneousExpandableList kinds = (HeterogeneousExpandableList) adapter;
        return kinds.getGroupTypeCount() + kinds.getChildTypeCount();
    }

    @Override public boolean hasStableIds() { return adapter.hasStableIds(); }
    @Override public boolean isEmpty() { return adapter == null || adapter.isEmpty(); }
    @Override public Filter getFilter() { return adapter instanceof Filterable ? ((Filterable) adapter).getFilter() : null; }
}
