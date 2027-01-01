// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;

public class CursorWrapper implements Cursor {
    protected final Cursor mCursor;

    public CursorWrapper(Cursor cursor) {
        mCursor = cursor;
    }

    public Cursor getWrappedCursor() { return mCursor; }
    public void close() { mCursor.close(); }
    public boolean isClosed() { return mCursor.isClosed(); }
    public int getCount() { return mCursor.getCount(); }
    public void deactivate() { mCursor.deactivate(); }
    public boolean moveToFirst() { return mCursor.moveToFirst(); }
    public int getColumnCount() { return mCursor.getColumnCount(); }
    public int getColumnIndex(String name) { return mCursor.getColumnIndex(name); }
    public int getColumnIndexOrThrow(String name) { return mCursor.getColumnIndexOrThrow(name); }
    public String getColumnName(int column) { return mCursor.getColumnName(column); }
    public String[] getColumnNames() { return mCursor.getColumnNames(); }
    public double getDouble(int column) { return mCursor.getDouble(column); }
    public void setExtras(Bundle extras) { mCursor.setExtras(extras); }
    public Bundle getExtras() { return mCursor.getExtras(); }
    public float getFloat(int column) { return mCursor.getFloat(column); }
    public int getInt(int column) { return mCursor.getInt(column); }
    public long getLong(int column) { return mCursor.getLong(column); }
    public short getShort(int column) { return mCursor.getShort(column); }
    public String getString(int column) { return mCursor.getString(column); }
    public void copyStringToBuffer(int column, CharArrayBuffer buffer) { mCursor.copyStringToBuffer(column, buffer); }
    public byte[] getBlob(int column) { return mCursor.getBlob(column); }
    public boolean getWantsAllOnMoveCalls() { return mCursor.getWantsAllOnMoveCalls(); }
    public boolean isAfterLast() { return mCursor.isAfterLast(); }
    public boolean isBeforeFirst() { return mCursor.isBeforeFirst(); }
    public boolean isFirst() { return mCursor.isFirst(); }
    public boolean isLast() { return mCursor.isLast(); }
    public int getType(int column) { return mCursor.getType(column); }
    public boolean isNull(int column) { return mCursor.isNull(column); }
    public boolean moveToLast() { return mCursor.moveToLast(); }
    public boolean move(int offset) { return mCursor.move(offset); }
    public boolean moveToPosition(int position) { return mCursor.moveToPosition(position); }
    public boolean moveToNext() { return mCursor.moveToNext(); }
    public int getPosition() { return mCursor.getPosition(); }
    public boolean moveToPrevious() { return mCursor.moveToPrevious(); }
    public void registerContentObserver(ContentObserver observer) { mCursor.registerContentObserver(observer); }
    public void registerDataSetObserver(DataSetObserver observer) { mCursor.registerDataSetObserver(observer); }
    public boolean requery() { return mCursor.requery(); }
    public Bundle respond(Bundle extras) { return mCursor.respond(extras); }
    public void setNotificationUri(ContentResolver resolver, Uri uri) { mCursor.setNotificationUri(resolver, uri); }
    public Uri getNotificationUri() { return mCursor.getNotificationUri(); }
    public void unregisterContentObserver(ContentObserver observer) { mCursor.unregisterContentObserver(observer); }
    public void unregisterDataSetObserver(DataSetObserver observer) { mCursor.unregisterDataSetObserver(observer); }
}
