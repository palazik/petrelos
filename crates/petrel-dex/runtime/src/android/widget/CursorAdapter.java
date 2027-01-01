// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.database.Cursor;
import android.database.DataSetObserver;
import android.os.Handler;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;

public abstract class CursorAdapter extends BaseAdapter implements Filterable, CursorFilter.CursorFilterClient, ThemedSpinnerAdapter {
    @Deprecated
    public static final int FLAG_AUTO_REQUERY = 1;
    public static final int FLAG_REGISTER_CONTENT_OBSERVER = 2;

    protected boolean mDataValid, mAutoRequery;
    protected Cursor mCursor;
    protected Context mContext, mDropDownContext;
    protected int mRowIDColumn;
    protected ChangeObserver mChangeObserver;
    protected DataSetObserver mDataSetObserver;
    protected CursorFilter mCursorFilter;
    protected FilterQueryProvider mFilterQueryProvider;

    @Deprecated
    public CursorAdapter(Context context, Cursor c) { start(context, c, FLAG_AUTO_REQUERY); }
    public CursorAdapter(Context context, Cursor c, boolean autoRequery) {
        start(context, c, autoRequery ? FLAG_AUTO_REQUERY : FLAG_REGISTER_CONTENT_OBSERVER);
    }
    public CursorAdapter(Context context, Cursor c, int flags) { start(context, c, flags); }

    @Deprecated
    protected void init(Context context, Cursor c, boolean autoRequery) {
        start(context, c, autoRequery ? FLAG_AUTO_REQUERY : FLAG_REGISTER_CONTENT_OBSERVER);
    }

    private void start(Context context, Cursor c, int flags) {
        mAutoRequery = (flags & FLAG_AUTO_REQUERY) != 0;
        if (mAutoRequery) flags |= FLAG_REGISTER_CONTENT_OBSERVER;
        mCursor = c;
        mDataValid = c != null;
        mContext = context;
        mRowIDColumn = c != null ? c.getColumnIndexOrThrow("_id") : -1;
        if ((flags & FLAG_REGISTER_CONTENT_OBSERVER) != 0) {
            mChangeObserver = new ChangeObserver();
            mDataSetObserver = new DataObserver();
            watch(c);
        }
    }

    private void watch(Cursor c) {
        if (c == null) return;
        if (mChangeObserver != null) c.registerContentObserver(mChangeObserver);
        if (mDataSetObserver != null) c.registerDataSetObserver(mDataSetObserver);
    }

    public void setDropDownViewTheme(Resources.Theme theme) {
        if (theme == null) mDropDownContext = null;
        else mDropDownContext = theme == mContext.getTheme() ? mContext : new ContextThemeWrapper(mContext, theme);
    }

    public Resources.Theme getDropDownViewTheme() { return mDropDownContext == null ? null : mDropDownContext.getTheme(); }
    public Cursor getCursor() { return mCursor; }
    public int getCount() { return mDataValid && mCursor != null ? mCursor.getCount() : 0; }

    public Object getItem(int position) {
        if (!mDataValid || mCursor == null) return null;
        mCursor.moveToPosition(position);
        return mCursor;
    }

    public long getItemId(int position) {
        return mDataValid && mCursor != null && mCursor.moveToPosition(position) ? mCursor.getLong(mRowIDColumn) : 0;
    }

    @Override public boolean hasStableIds() { return true; }

    public View getView(int position, View convertView, ViewGroup parent) {
        if (!mDataValid) throw new IllegalStateException("this should only be called when the cursor is valid");
        if (!mCursor.moveToPosition(position)) throw new IllegalStateException("couldn't move cursor to position " + position);
        View view = convertView != null ? convertView : newView(mContext, mCursor, parent);
        bindView(view, mContext, mCursor);
        return view;
    }

    @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
        if (!mDataValid) return null;
        Context context = mDropDownContext == null ? mContext : mDropDownContext;
        mCursor.moveToPosition(position);
        View view = convertView != null ? convertView : newDropDownView(context, mCursor, parent);
        bindView(view, context, mCursor);
        return view;
    }

    public abstract View newView(Context context, Cursor cursor, ViewGroup parent);
    public View newDropDownView(Context context, Cursor cursor, ViewGroup parent) { return newView(context, cursor, parent); }
    public abstract void bindView(View view, Context context, Cursor cursor);

    public void changeCursor(Cursor cursor) {
        Cursor old = swapCursor(cursor);
        if (old != null) old.close();
    }

    public Cursor swapCursor(Cursor newCursor) {
        if (newCursor == mCursor) return null;
        Cursor old = mCursor;
        if (old != null) {
            if (mChangeObserver != null) old.unregisterContentObserver(mChangeObserver);
            if (mDataSetObserver != null) old.unregisterDataSetObserver(mDataSetObserver);
        }
        mCursor = newCursor;
        if (newCursor != null) {
            watch(newCursor);
            mRowIDColumn = newCursor.getColumnIndexOrThrow("_id");
            mDataValid = true;
            notifyDataSetChanged();
        } else {
            mRowIDColumn = -1;
            mDataValid = false;
            notifyDataSetInvalidated();
        }
        return old;
    }

    public CharSequence convertToString(Cursor cursor) { return cursor == null ? "" : cursor.toString(); }

    public Cursor runQueryOnBackgroundThread(CharSequence constraint) {
        return mFilterQueryProvider != null ? mFilterQueryProvider.runQuery(constraint) : mCursor;
    }

    public Filter getFilter() {
        if (mCursorFilter == null) mCursorFilter = new CursorFilter(this);
        return mCursorFilter;
    }

    public FilterQueryProvider getFilterQueryProvider() { return mFilterQueryProvider; }
    public void setFilterQueryProvider(FilterQueryProvider filterQueryProvider) { mFilterQueryProvider = filterQueryProvider; }

    protected void onContentChanged() {
        if (mAutoRequery && mCursor != null && !mCursor.isClosed()) mDataValid = mCursor.requery();
    }

    class ChangeObserver extends ContentObserver {
        public ChangeObserver() { super(new Handler()); }

        @Override public boolean deliverSelfNotifications() { return true; }
        @Override public void onChange(boolean selfChange) { onContentChanged(); }
    }

    private class DataObserver extends DataSetObserver {
        @Override public void onChanged() {
            mDataValid = true;
            notifyDataSetChanged();
        }

        @Override public void onInvalidated() {
            mDataValid = false;
            notifyDataSetInvalidated();
        }
    }
}
