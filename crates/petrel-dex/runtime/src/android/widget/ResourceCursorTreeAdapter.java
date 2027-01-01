// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.database.Cursor;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

public abstract class ResourceCursorTreeAdapter extends CursorTreeAdapter {
    private final int closedGroup, openGroup, child, lastChild;
    private final LayoutInflater inflater;

    public ResourceCursorTreeAdapter(Context context, Cursor cursor, int collapsedGroupLayout, int expandedGroupLayout, int childLayout,
            int lastChildLayout) {
        super(cursor, context);
        closedGroup = collapsedGroupLayout;
        openGroup = expandedGroupLayout;
        child = childLayout;
        lastChild = lastChildLayout;
        inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
    }

    public ResourceCursorTreeAdapter(Context context, Cursor cursor, int collapsedGroupLayout, int expandedGroupLayout, int childLayout) {
        this(context, cursor, collapsedGroupLayout, expandedGroupLayout, childLayout, childLayout);
    }

    public ResourceCursorTreeAdapter(Context context, Cursor cursor, int groupLayout, int childLayout) {
        this(context, cursor, groupLayout, groupLayout, childLayout, childLayout);
    }

    @Override public View newChildView(Context context, Cursor cursor, boolean isLastChild, ViewGroup parent) {
        return inflater.inflate(isLastChild ? lastChild : child, parent, false);
    }

    @Override public View newGroupView(Context context, Cursor cursor, boolean isExpanded, ViewGroup parent) {
        return inflater.inflate(isExpanded ? openGroup : closedGroup, parent, false);
    }
}
