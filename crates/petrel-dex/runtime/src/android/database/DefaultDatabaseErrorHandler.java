// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.database.sqlite.SQLiteDatabase;

public final class DefaultDatabaseErrorHandler implements DatabaseErrorHandler {
    public void onCorruption(SQLiteDatabase database) {
        String path = database.getPath();
        if (database.isOpen()) database.close();
        if (path != null && !path.equals(":memory:")) SQLiteDatabase.deleteDatabase(new java.io.File(path));
    }
}
