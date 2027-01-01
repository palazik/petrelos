// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.database.Cursor;

public interface SQLiteCursorDriver {
    Cursor query(SQLiteDatabase.CursorFactory factory, String[] args);
    void cursorDeactivated();
    void cursorRequeried(Cursor cursor);
    void cursorClosed();
    void setBindArguments(String[] args);
}
