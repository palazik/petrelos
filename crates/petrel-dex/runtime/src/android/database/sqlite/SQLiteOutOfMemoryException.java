// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

public class SQLiteOutOfMemoryException extends SQLiteException {
    public SQLiteOutOfMemoryException() {}
    public SQLiteOutOfMemoryException(String message) { super(message); }
}
