// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.os.ParcelFileDescriptor;

public final class SQLiteStatement extends SQLiteProgram {
    SQLiteStatement(SQLiteDatabase db, String sql, Object[] args) {
        super(db, sql, args);
    }

    public void execute() { run(); }
    public int executeUpdateDelete() { return (int) run().changes; }

    public long executeInsert() {
        petrel.sql.Database.Answer out = run();
        return out.changes > 0 ? out.id : -1;
    }

    private Object first() {
        petrel.sql.Database.Answer out = run();
        if (out.rows.isEmpty()) throw new SQLiteDoneException("query returned no rows (code 101 SQLITE_DONE)");
        return out.rows.get(0)[0];
    }

    public long simpleQueryForLong() { return android.database.CursorWindow.petrelNumber(first()).longValue(); }
    public String simpleQueryForString() { return android.database.CursorWindow.petrelText(first()); }
    public ParcelFileDescriptor simpleQueryForBlobFileDescriptor() { throw new petrel.Missing("SQLiteStatement.simpleQueryForBlobFileDescriptor"); }
    public String toString() { return "SQLiteProgram: " + sql; }
}
