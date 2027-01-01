// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.os.CancellationSignal;

public final class SQLiteQuery extends SQLiteProgram {
    private final CancellationSignal signal;

    SQLiteQuery(SQLiteDatabase db, String sql, CancellationSignal signal) {
        super(db, sql, null);
        this.signal = signal;
    }

    petrel.sql.Database.Answer ask() {
        if (signal != null) signal.throwIfCanceled();
        return run();
    }

    public String toString() { return "SQLiteQuery: " + sql; }
}
