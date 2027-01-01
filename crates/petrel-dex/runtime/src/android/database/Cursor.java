// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;

public interface Cursor extends java.io.Closeable {
    int FIELD_TYPE_NULL = 0, FIELD_TYPE_INTEGER = 1, FIELD_TYPE_FLOAT = 2, FIELD_TYPE_STRING = 3, FIELD_TYPE_BLOB = 4;

    int getCount();
    int getPosition();
    boolean move(int offset);
    boolean moveToPosition(int position);
    boolean moveToFirst();
    boolean moveToLast();
    boolean moveToNext();
    boolean moveToPrevious();
    boolean isFirst();
    boolean isLast();
    boolean isBeforeFirst();
    boolean isAfterLast();
    int getColumnIndex(String name);
    int getColumnIndexOrThrow(String name) throws IllegalArgumentException;
    String getColumnName(int index);
    String[] getColumnNames();
    int getColumnCount();
    byte[] getBlob(int index);
    String getString(int index);
    void copyStringToBuffer(int index, CharArrayBuffer buffer);
    short getShort(int index);
    int getInt(int index);
    long getLong(int index);
    float getFloat(int index);
    double getDouble(int index);
    int getType(int index);
    boolean isNull(int index);
    void deactivate();
    boolean requery();
    void close();
    boolean isClosed();
    void registerContentObserver(ContentObserver observer);
    void unregisterContentObserver(ContentObserver observer);
    void registerDataSetObserver(DataSetObserver observer);
    void unregisterDataSetObserver(DataSetObserver observer);
    void setNotificationUri(ContentResolver resolver, Uri uri);
    default void setNotificationUris(ContentResolver resolver, java.util.List<Uri> uris) { setNotificationUri(resolver, uris.get(0)); }
    Uri getNotificationUri();
    default java.util.List<Uri> getNotificationUris() { return getNotificationUri() == null ? null : java.util.Collections.singletonList(getNotificationUri()); }
    boolean getWantsAllOnMoveCalls();
    void setExtras(Bundle extras);
    Bundle getExtras();
    Bundle respond(Bundle extras);
}
