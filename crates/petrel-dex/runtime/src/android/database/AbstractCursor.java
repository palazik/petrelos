// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

public abstract class AbstractCursor implements CrossProcessCursor {
    protected int mPos = -1;
    protected boolean mClosed;
    protected ContentResolver mContentResolver;
    private final ContentObservable contents = new ContentObservable();
    private final DataSetObservable rows = new DataSetObservable();
    private Uri uri;
    private ContentObserver own;
    private Bundle extras = Bundle.EMPTY;

    public abstract int getCount();
    public abstract String[] getColumnNames();
    public abstract String getString(int column);
    public abstract short getShort(int column);
    public abstract int getInt(int column);
    public abstract long getLong(int column);
    public abstract float getFloat(int column);
    public abstract double getDouble(int column);
    public abstract boolean isNull(int column);

    public int getType(int column) { return FIELD_TYPE_STRING; }
    public byte[] getBlob(int column) { throw new UnsupportedOperationException("getBlob is not supported"); }
    public CursorWindow getWindow() { return null; }
    public int getColumnCount() { return getColumnNames().length; }
    public void deactivate() { onDeactivateOrClose(); }

    protected void onDeactivateOrClose() {
        if (own != null) {
            mContentResolver.unregisterContentObserver(own);
            own = null;
        }
        rows.notifyInvalidated();
    }

    public boolean requery() {
        if (uri != null && own == null) watch();
        rows.notifyChanged();
        return true;
    }

    public boolean isClosed() { return mClosed; }

    public void close() {
        if (mClosed) return;
        mClosed = true;
        contents.unregisterAll();
        onDeactivateOrClose();
    }

    public boolean onMove(int oldPosition, int newPosition) { return true; }

    public void copyStringToBuffer(int column, CharArrayBuffer buffer) {
        String text = getString(column);
        buffer.sizeCopied = text == null ? 0 : text.length();
        if (text == null) return;
        if (buffer.data == null || buffer.data.length < text.length()) buffer.data = text.toCharArray();
        else text.getChars(0, text.length(), buffer.data, 0);
    }

    public final int getPosition() { return mPos; }

    public final boolean moveToPosition(int position) {
        int count = getCount();
        if (position >= count) {
            mPos = count;
            return false;
        }
        if (position < 0) {
            mPos = -1;
            return false;
        }
        if (position == mPos) return true;
        boolean moved = onMove(mPos, position);
        mPos = moved ? position : -1;
        return moved;
    }

    public void fillWindow(int position, CursorWindow window) { DatabaseUtils.cursorFillWindow(this, position, window); }
    public final boolean move(int offset) { return moveToPosition(mPos + offset); }
    public final boolean moveToFirst() { return moveToPosition(0); }
    public final boolean moveToLast() { return moveToPosition(getCount() - 1); }
    public final boolean moveToNext() { return moveToPosition(mPos + 1); }
    public final boolean moveToPrevious() { return moveToPosition(mPos - 1); }
    public final boolean isFirst() { return mPos == 0 && getCount() != 0; }
    public final boolean isLast() { return mPos == getCount() - 1 && getCount() != 0; }
    public final boolean isBeforeFirst() { return getCount() == 0 || mPos == -1; }
    public final boolean isAfterLast() { return getCount() == 0 || mPos == getCount(); }

    public int getColumnIndex(String name) {
        int dot = name.lastIndexOf('.');
        if (dot != -1) name = name.substring(dot + 1);
        String[] names = getColumnNames();
        for (int i = 0; i < names.length; i++) if (names[i].equalsIgnoreCase(name)) return i;
        return -1;
    }

    public int getColumnIndexOrThrow(String name) {
        int out = getColumnIndex(name);
        if (out < 0) throw new IllegalArgumentException("column '" + name + "' does not exist. Available columns: " + java.util.Arrays.toString(getColumnNames()));
        return out;
    }

    public String getColumnName(int column) { return getColumnNames()[column]; }
    public void registerContentObserver(ContentObserver observer) { contents.registerObserver(observer); }
    public void unregisterContentObserver(ContentObserver observer) { if (!mClosed) contents.unregisterObserver(observer); }
    public void registerDataSetObserver(DataSetObserver observer) { rows.registerObserver(observer); }
    public void unregisterDataSetObserver(DataSetObserver observer) { rows.unregisterObserver(observer); }
    protected void onChange(boolean self) { contents.dispatchChange(self, uri); }

    public void setNotificationUri(ContentResolver resolver, Uri uri) {
        this.uri = uri;
        if (own != null) mContentResolver.unregisterContentObserver(own);
        mContentResolver = resolver;
        watch();
    }

    private void watch() {
        own = new ContentObserver(new Handler(Looper.getMainLooper())) {
            public void onChange(boolean self) { AbstractCursor.this.onChange(false); }
        };
        mContentResolver.registerContentObserver(uri, true, own);
    }

    public Uri getNotificationUri() { return uri; }
    public boolean getWantsAllOnMoveCalls() { return false; }
    public void setExtras(Bundle extras) { this.extras = extras == null ? Bundle.EMPTY : extras; }
    public Bundle getExtras() { return extras; }
    public Bundle respond(Bundle extras) { return Bundle.EMPTY; }

    protected void checkPosition() { if (mPos == -1 || mPos == getCount()) throw new CursorIndexOutOfBoundsException("Index " + mPos + " requested, with a size of " + getCount()); }
    protected void finalize() {}
}
