// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import java.util.Arrays;
import petrel.sql.Database;

public abstract class SQLiteProgram extends SQLiteClosable {
    final SQLiteDatabase db;
    final String sql;
    final Object[] args;

    SQLiteProgram(SQLiteDatabase db, String sql, Object[] args) {
        this.db = db;
        this.sql = sql.trim();
        int count = db.engine().wants(this.sql);
        if (args != null && args.length > count) throw new IllegalArgumentException("Too many bind arguments.  " + args.length + " arguments were provided but the statement needs " + count + " arguments.");
        this.args = new Object[count];
        if (args != null) for (int i = 0; i < args.length; i++) this.args[i] = plain(args[i]);
    }

    private static Object plain(Object value) {
        if (value == null || value instanceof byte[] || value instanceof Long || value instanceof Double || value instanceof String) return value;
        if (value instanceof Float) return ((Float) value).doubleValue();
        if (value instanceof Number) return ((Number) value).longValue();
        return value instanceof Boolean ? (Object) ((Boolean) value ? 1L : 0L) : value.toString();
    }

    /** Runs it. Questions may run on a database that is only for reading. */
    Database.Answer run() {
        acquireReference();
        try {
            return db.run(sql, args);
        } finally {
            releaseReference();
        }
    }

    protected void onCorruption() { db.petrelCorrupt(); }
    public final int getUniqueId() { return -1; }

    private void bind(int index, Object value) {
        if (index < 1 || index > args.length) throw new IllegalArgumentException("Cannot bind argument at index " + index + " because the index is out of range.  The statement has " + args.length + " parameters.");
        args[index - 1] = value;
    }

    public void bindNull(int index) { bind(index, null); }
    public void bindLong(int index, long value) { bind(index, value); }
    public void bindDouble(int index, double value) { bind(index, Double.isNaN(value) ? null : (Object) value); }

    public void bindString(int index, String value) {
        if (value == null) throw new IllegalArgumentException("the bind value at index " + index + " is null");
        bind(index, value);
    }

    public void bindBlob(int index, byte[] value) {
        if (value == null) throw new IllegalArgumentException("the bind value at index " + index + " is null");
        bind(index, value);
    }

    public void clearBindings() { Arrays.fill(args, null); }
    public void bindAllArgsAsStrings(String[] values) { if (values != null) for (int i = values.length; i != 0; i--) bindString(i, values[i - 1]); }
    protected void onAllReferencesReleased() { clearBindings(); }
}
