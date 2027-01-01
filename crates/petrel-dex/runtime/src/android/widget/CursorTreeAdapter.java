// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.database.DataSetObserver;
import android.os.Handler;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;

public abstract class CursorTreeAdapter extends BaseExpandableListAdapter implements Filterable, CursorFilter.CursorFilterClient {
    private final Context context;
    private final Handler handler = new Handler();
    private final boolean again;
    private final SparseArray<Rows> children = new SparseArray<>();
    private Rows groups;
    private CursorFilter filter;
    private FilterQueryProvider provider;

    public CursorTreeAdapter(Cursor cursor, Context context) { this(cursor, context, true); }

    public CursorTreeAdapter(Cursor cursor, Context context, boolean autoRequery) {
        this.context = context;
        again = autoRequery;
        groups = new Rows(cursor);
    }

    protected abstract Cursor getChildrenCursor(Cursor groupCursor);

    /** The rows of one cursor. */
    private final class Rows {
        private Cursor cursor;
        private boolean valid;
        private int id;
        private final ContentObserver change = new ContentObserver(handler) {
            @Override public boolean deliverSelfNotifications() { return true; }
            @Override public void onChange(boolean selfChange) { if (again && cursor != null && !cursor.isClosed()) valid = cursor.requery(); }
        };
        private final DataSetObserver data = new DataSetObserver() {
            @Override public void onChanged() {
                valid = true;
                notifyDataSetChanged();
            }

            @Override public void onInvalidated() {
                valid = false;
                notifyDataSetInvalidated();
            }
        };

        Rows(Cursor cursor) { take(cursor); }

        private void take(Cursor next) {
            cursor = next;
            valid = next != null;
            id = next == null ? -1 : next.getColumnIndex("_id");
            if (next != null) {
                next.registerContentObserver(change);
                next.registerDataSetObserver(data);
            }
        }

        void leave() {
            if (cursor == null) return;
            cursor.unregisterContentObserver(change);
            cursor.unregisterDataSetObserver(data);
            cursor.close();
            cursor = null;
        }

        void change(Cursor next, boolean release) {
            if (next == cursor) return;
            leave();
            take(next);
            if (next != null) CursorTreeAdapter.this.notifyDataSetChanged(release);
            else notifyDataSetInvalidated();
        }

        int count() { return valid && cursor != null ? cursor.getCount() : 0; }
        long id(int position) { return valid && cursor != null && cursor.moveToPosition(position) ? cursor.getLong(id) : 0; }
        Cursor at(int position) { return valid && cursor != null && cursor.moveToPosition(position) ? cursor : null; }
    }

    private synchronized Rows childrenOf(int group, boolean ask) {
        Rows rows = children.get(group);
        if (rows == null) {
            if (groups.at(group) == null) return null;
            rows = new Rows(ask ? getChildrenCursor(groups.cursor) : null);
            children.put(group, rows);
        }
        return rows;
    }

    private synchronized void forget() {
        for (int i = children.size() - 1; i >= 0; i--) children.valueAt(i).leave();
        children.clear();
    }

    public void setGroupCursor(Cursor cursor) { groups.change(cursor, false); }

    public void setChildrenCursor(int groupPosition, Cursor childrenCursor) {
        Rows rows = childrenOf(groupPosition, false);
        if (rows != null) rows.change(childrenCursor, false);
    }

    public Cursor getChild(int groupPosition, int childPosition) {
        Rows rows = childrenOf(groupPosition, true);
        return rows == null ? null : rows.at(childPosition);
    }

    public long getChildId(int groupPosition, int childPosition) {
        Rows rows = childrenOf(groupPosition, true);
        return rows == null ? 0 : rows.id(childPosition);
    }

    public int getChildrenCount(int groupPosition) {
        Rows rows = childrenOf(groupPosition, true);
        return rows == null ? 0 : rows.count();
    }

    public Cursor getGroup(int groupPosition) { return groups.at(groupPosition); }
    public int getGroupCount() { return groups.count(); }
    public long getGroupId(int groupPosition) { return groups.id(groupPosition); }

    public View getGroupView(int groupPosition, boolean isExpanded, View convertView, ViewGroup parent) {
        Cursor cursor = groups.at(groupPosition);
        if (cursor == null) throw new IllegalStateException("this should only be called when the cursor is valid");
        View view = convertView == null ? newGroupView(context, cursor, isExpanded, parent) : convertView;
        bindGroupView(view, context, cursor, isExpanded);
        return view;
    }

    protected abstract View newGroupView(Context context, Cursor cursor, boolean isExpanded, ViewGroup parent);
    protected abstract void bindGroupView(View view, Context context, Cursor cursor, boolean isExpanded);

    public View getChildView(int groupPosition, int childPosition, boolean isLastChild, View convertView, ViewGroup parent) {
        Cursor cursor = getChild(groupPosition, childPosition);
        if (cursor == null) throw new IllegalStateException("this should only be called when the cursor is valid");
        View view = convertView == null ? newChildView(context, cursor, isLastChild, parent) : convertView;
        bindChildView(view, context, cursor, isLastChild);
        return view;
    }

    protected abstract View newChildView(Context context, Cursor cursor, boolean isLastChild, ViewGroup parent);
    protected abstract void bindChildView(View view, Context context, Cursor cursor, boolean isLastChild);

    public boolean isChildSelectable(int groupPosition, int childPosition) { return true; }
    public boolean hasStableIds() { return true; }

    @Override public void notifyDataSetChanged() { notifyDataSetChanged(true); }

    public void notifyDataSetChanged(boolean releaseCursors) {
        if (releaseCursors) forget();
        super.notifyDataSetChanged();
    }

    @Override public void notifyDataSetInvalidated() {
        forget();
        super.notifyDataSetInvalidated();
    }

    @Override public void onGroupCollapsed(int groupPosition) {
        Rows rows = childrenOf(groupPosition, true);
        children.remove(groupPosition);
        if (rows != null) rows.leave();
    }

    public String convertToString(Cursor cursor) { return cursor == null ? "" : cursor.toString(); }
    public Cursor runQueryOnBackgroundThread(CharSequence constraint) { return provider != null ? provider.runQuery(constraint) : groups.cursor; }

    public Filter getFilter() {
        if (filter == null) filter = new CursorFilter(this);
        return filter;
    }

    public FilterQueryProvider getFilterQueryProvider() { return provider; }
    public void setFilterQueryProvider(FilterQueryProvider filterQueryProvider) { provider = filterQueryProvider; }
    public void changeCursor(Cursor cursor) { groups.change(cursor, true); }
    public Cursor getCursor() { return groups.cursor; }
}
