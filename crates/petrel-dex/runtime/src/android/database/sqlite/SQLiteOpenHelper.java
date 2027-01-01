// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.content.Context;
import android.database.DatabaseErrorHandler;
import android.util.Log;

public abstract class SQLiteOpenHelper implements AutoCloseable {
    private final Context context;
    private final String name;
    private final int version, oldest;
    private SQLiteDatabase.OpenParams params;
    private SQLiteDatabase db;
    private boolean busy;

    public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version) {
        this(context, name, factory, version, null);
    }

    public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version, DatabaseErrorHandler handler) {
        this(context, name, factory, version, 0, handler);
    }

    public SQLiteOpenHelper(Context context, String name, int version, SQLiteDatabase.OpenParams params) {
        this(context, name, version, 0, params);
    }

    public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version, int oldest, DatabaseErrorHandler handler) {
        this(context, name, version, oldest, new SQLiteDatabase.OpenParams.Builder().setCursorFactory(factory).setErrorHandler(handler).build());
    }

    private SQLiteOpenHelper(Context context, String name, int version, int oldest, SQLiteDatabase.OpenParams params) {
        if (version < 1) throw new IllegalArgumentException("Version must be >= 1, was " + version);
        if (params == null) throw new NullPointerException("openParams");
        this.context = context;
        this.name = name;
        this.version = version;
        this.oldest = Math.max(0, oldest);
        this.params = params;
    }

    public String getDatabaseName() { return name; }
    /** There is only one way to keep changes here, see SQLiteDatabase. */
    public void setWriteAheadLoggingEnabled(boolean on) {}
    public void setLookasideConfig(int size, int count) {}
    public void setIdleConnectionTimeout(long timeout) {}

    public void setOpenParams(SQLiteDatabase.OpenParams params) {
        if (params == null) throw new NullPointerException("openParams");
        synchronized (this) {
            if (db != null && db.isOpen()) throw new IllegalStateException("OpenParams cannot be set after opening the database");
            this.params = params;
        }
    }

    public SQLiteDatabase getWritableDatabase() {
        synchronized (this) {
            return open(true);
        }
    }

    public SQLiteDatabase getReadableDatabase() {
        synchronized (this) {
            return open(false);
        }
    }

    private SQLiteDatabase open(boolean writable) {
        if (db != null) {
            if (!db.isOpen()) db = null;
            else if (!writable || !db.isReadOnly()) return db;
        }
        if (busy) throw new IllegalStateException("getDatabase called recursively");
        SQLiteDatabase made = db;
        try {
            busy = true;
            if (made != null) {
                made.reopenReadWrite();
            } else if (name == null) {
                made = SQLiteDatabase.createInMemory(params);
            } else {
                java.io.File file = context.getDatabasePath(name);
                if (file.getParentFile() != null) file.getParentFile().mkdirs();
                made = SQLiteDatabase.openDatabase(file.getPath(), params.getCursorFactory(), params.getOpenFlags() | SQLiteDatabase.CREATE_IF_NECESSARY, params.getErrorHandler());
            }
            onConfigure(made);
            int old = made.getVersion();
            if (old != version) {
                if (old > 0 && old < oldest) {
                    java.io.File file = new java.io.File(made.getPath());
                    onBeforeDelete(made);
                    made.close();
                    if (!SQLiteDatabase.deleteDatabase(file)) throw new IllegalStateException("Unable to delete obsolete database " + name + " with version " + old);
                    busy = false;
                    return open(writable);
                }
                made.beginTransaction();
                try {
                    if (old == 0) onCreate(made);
                    else if (old > version) onDowngrade(made, old, version);
                    else onUpgrade(made, old, version);
                    made.setVersion(version);
                    made.setTransactionSuccessful();
                } finally {
                    made.endTransaction();
                }
            }
            onOpen(made);
            if (made.isReadOnly()) Log.w("SQLiteOpenHelper", "Opened " + name + " in read-only mode");
            db = made;
            return made;
        } finally {
            busy = false;
            if (made != null && made != db) made.close();
        }
    }

    public synchronized void close() {
        if (busy) throw new IllegalStateException("Closed during initialization");
        if (db != null && db.isOpen()) {
            db.close();
            db = null;
        }
    }

    public void onConfigure(SQLiteDatabase db) {}
    public void onBeforeDelete(SQLiteDatabase db) {}
    public abstract void onCreate(SQLiteDatabase db);
    public abstract void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion);
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) { throw new SQLiteException("Can't downgrade database from version " + oldVersion + " to " + newVersion); }
    public void onOpen(SQLiteDatabase db) {}
}
