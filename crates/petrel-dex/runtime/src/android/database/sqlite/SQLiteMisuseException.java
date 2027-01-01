// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

public class SQLiteMisuseException extends SQLiteException {
    public SQLiteMisuseException() {}
    public SQLiteMisuseException(String message) { super(message); }
}
