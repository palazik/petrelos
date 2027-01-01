// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;
import java.util.Map;

public class SimpleExpandableListAdapter extends BaseExpandableListAdapter {
    private final List<? extends Map<String, ?>> groups;
    private final List<? extends List<? extends Map<String, ?>>> children;
    private final int openGroup, closedGroup, child, lastChild;
    private final String[] groupFrom, childFrom;
    private final int[] groupTo, childTo;
    private final LayoutInflater inflater;

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData, int groupLayout, String[] groupFrom,
            int[] groupTo, List<? extends List<? extends Map<String, ?>>> childData, int childLayout, String[] childFrom, int[] childTo) {
        this(context, groupData, groupLayout, groupLayout, groupFrom, groupTo, childData, childLayout, childLayout, childFrom, childTo);
    }

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData, int expandedGroupLayout,
            int collapsedGroupLayout, String[] groupFrom, int[] groupTo, List<? extends List<? extends Map<String, ?>>> childData,
            int childLayout, String[] childFrom, int[] childTo) {
        this(context, groupData, expandedGroupLayout, collapsedGroupLayout, groupFrom, groupTo, childData, childLayout, childLayout,
            childFrom, childTo);
    }

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData, int expandedGroupLayout,
            int collapsedGroupLayout, String[] groupFrom, int[] groupTo, List<? extends List<? extends Map<String, ?>>> childData,
            int childLayout, int lastChildLayout, String[] childFrom, int[] childTo) {
        groups = groupData;
        openGroup = expandedGroupLayout;
        closedGroup = collapsedGroupLayout;
        this.groupFrom = groupFrom;
        this.groupTo = groupTo;
        children = childData;
        child = childLayout;
        lastChild = lastChildLayout;
        this.childFrom = childFrom;
        this.childTo = childTo;
        inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
    }

    public Object getChild(int groupPosition, int childPosition) { return children.get(groupPosition).get(childPosition); }
    public long getChildId(int groupPosition, int childPosition) { return childPosition; }
    public int getChildrenCount(int groupPosition) { return children.get(groupPosition).size(); }
    public Object getGroup(int groupPosition) { return groups.get(groupPosition); }
    public int getGroupCount() { return groups.size(); }
    public long getGroupId(int groupPosition) { return groupPosition; }
    public boolean isChildSelectable(int groupPosition, int childPosition) { return true; }
    public boolean hasStableIds() { return true; }

    public View getChildView(int groupPosition, int childPosition, boolean isLastChild, View convertView, ViewGroup parent) {
        View view = convertView == null ? newChildView(isLastChild, parent) : convertView;
        bind(view, children.get(groupPosition).get(childPosition), childFrom, childTo);
        return view;
    }

    public View newChildView(boolean isLastChild, ViewGroup parent) { return inflater.inflate(isLastChild ? lastChild : child, parent, false); }

    public View getGroupView(int groupPosition, boolean isExpanded, View convertView, ViewGroup parent) {
        View view = convertView == null ? newGroupView(isExpanded, parent) : convertView;
        bind(view, groups.get(groupPosition), groupFrom, groupTo);
        return view;
    }

    public View newGroupView(boolean isExpanded, ViewGroup parent) { return inflater.inflate(isExpanded ? openGroup : closedGroup, parent, false); }

    private static void bind(View view, Map<String, ?> data, String[] from, int[] to) {
        for (int i = 0; i < to.length; i++) {
            TextView text = (TextView) view.findViewById(to[i]);
            if (text != null) text.setText((String) data.get(from[i]));
        }
    }

    @Override public int getChildType(int groupPosition, int childPosition) { return childPosition == getChildrenCount(groupPosition) - 1 ? 1 : 0; }
    @Override public int getChildTypeCount() { return 2; }
    @Override public int getGroupType(int groupPosition) { return 0; }
    @Override public int getGroupTypeCount() { return 1; }
}
