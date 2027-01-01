// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

public class SQLiteReadOnlyDatabaseException extends SQLiteException {
    public SQLiteReadOnlyDatabaseException() {}
    public SQLiteReadOnlyDatabaseException(String message) { super(message); }
}
