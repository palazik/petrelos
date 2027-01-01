// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

public class SQLiteDoneException extends SQLiteException {
    public SQLiteDoneException() {}
    public SQLiteDoneException(String message) { super(message); }
}
