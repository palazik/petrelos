// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.database.sqlite.SQLiteDatabase;

public interface DatabaseErrorHandler {
    void onCorruption(SQLiteDatabase database);
}
