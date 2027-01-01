// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.database.Cursor;
import android.os.CancellationSignal;

final class SQLiteDirectCursorDriver implements SQLiteCursorDriver {
    private final SQLiteDatabase db;
    private final String sql, editTable;
    private final CancellationSignal signal;
    private SQLiteQuery query;

    SQLiteDirectCursorDriver(SQLiteDatabase db, String sql, String editTable, CancellationSignal signal) {
        this.db = db;
        this.sql = sql;
        this.editTable = editTable;
        this.signal = signal;
    }

    public Cursor query(SQLiteDatabase.CursorFactory factory, String[] args) {
        SQLiteQuery made = new SQLiteQuery(db, sql, signal);
        made.bindAllArgsAsStrings(args);
        Cursor out = factory == null ? new SQLiteCursor(this, editTable, made) : factory.newCursor(db, this, editTable, made);
        query = made;
        return out;
    }

    public void cursorClosed() {}
    public void cursorDeactivated() {}
    public void cursorRequeried(Cursor cursor) {}
    public void setBindArguments(String[] args) { query.bindAllArgsAsStrings(args); }
    public String toString() { return "SQLiteDirectCursorDriver: " + sql; }
}
