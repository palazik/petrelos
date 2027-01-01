// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.DefaultDatabaseErrorHandler;
import android.os.CancellationSignal;
import android.util.Log;
import android.util.Pair;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import petrel.sql.Database;

public final class SQLiteDatabase extends SQLiteClosable {
    public static final int CONFLICT_ROLLBACK = 1, CONFLICT_ABORT = 2, CONFLICT_FAIL = 3, CONFLICT_IGNORE = 4,
        CONFLICT_REPLACE = 5, CONFLICT_NONE = 0, SQLITE_MAX_LIKE_PATTERN_LENGTH = 50000, OPEN_READWRITE = 0,
        OPEN_READONLY = 1, NO_LOCALIZED_COLLATORS = 16, NO_DOUBLE_QUOTED_STRS = 32, CREATE_IF_NECESSARY = 268435456,
        ENABLE_WRITE_AHEAD_LOGGING = 536870912, ENABLE_LEGACY_COMPATIBILITY_WAL = -2147483648, MAX_SQL_CACHE_SIZE = 100;
    public static final String JOURNAL_MODE_WAL = "WAL", JOURNAL_MODE_PERSIST = "PERSIST",
        JOURNAL_MODE_TRUNCATE = "TRUNCATE", JOURNAL_MODE_MEMORY = "MEMORY", JOURNAL_MODE_DELETE = "DELETE",
        JOURNAL_MODE_OFF = "OFF", SYNC_MODE_EXTRA = "EXTRA", SYNC_MODE_FULL = "FULL", SYNC_MODE_NORMAL = "NORMAL",
        SYNC_MODE_OFF = "OFF";

    private static final String[] CONFLICT = {"", " OR ROLLBACK ", " OR ABORT ", " OR FAIL ", " OR IGNORE ", " OR REPLACE "};

    public interface CursorFactory {
        Cursor newCursor(SQLiteDatabase db, SQLiteCursorDriver driver, String editTable, SQLiteQuery query);
    }

    public static final class OpenParams {
        private final Builder from;

        private OpenParams(Builder from) {
            this.from = new Builder(from);
        }

        public int getLookasideSlotSize() { return from.slotSize; }
        public int getLookasideSlotCount() { return from.slots; }
        public int getOpenFlags() { return from.flags; }
        public CursorFactory getCursorFactory() { return from.factory; }
        public DatabaseErrorHandler getErrorHandler() { return from.handler; }
        public long getIdleConnectionTimeout() { return from.timeout; }
        public String getJournalMode() { return from.journal; }
        public String getSynchronousMode() { return from.sync; }
        public Builder toBuilder() { return new Builder(from); }

        public static final class Builder {
            private int slotSize = -1, slots = -1, flags;
            private CursorFactory factory;
            private DatabaseErrorHandler handler;
            private long timeout = -1;
            private String journal, sync;

            public Builder() {}
            public Builder(OpenParams params) { this(params.from); }

            private Builder(Builder other) {
                slotSize = other.slotSize;
                slots = other.slots;
                flags = other.flags;
                factory = other.factory;
                handler = other.handler;
                timeout = other.timeout;
                journal = other.journal;
                sync = other.sync;
            }

            public Builder setLookasideConfig(int size, int count) {
                slotSize = size;
                slots = count;
                return this;
            }

            public boolean isWriteAheadLoggingEnabled() { return (flags & ENABLE_WRITE_AHEAD_LOGGING) != 0; }
            public void setWriteAheadLoggingEnabled(boolean on) { flags = on ? flags | ENABLE_WRITE_AHEAD_LOGGING : flags & ~ENABLE_WRITE_AHEAD_LOGGING; }
            public Builder setOpenFlags(int flags) { this.flags = flags; return this; }
            public Builder addOpenFlags(int flags) { this.flags |= flags; return this; }
            public Builder removeOpenFlags(int flags) { this.flags &= ~flags; return this; }
            public Builder setCursorFactory(CursorFactory factory) { this.factory = factory; return this; }
            public Builder setErrorHandler(DatabaseErrorHandler handler) { this.handler = handler; return this; }
            public Builder setIdleConnectionTimeout(long timeout) { this.timeout = timeout; return this; }
            public Builder setJournalMode(String mode) { journal = mode; return this; }
            public Builder setSynchronousMode(String mode) { sync = mode; return this; }
            public OpenParams build() { return new OpenParams(this); }
        }
    }

    private static final class Level {
        boolean good, broken;
        SQLiteTransactionListener listener;
    }

    private final String path;
    private final CursorFactory factory;
    private final DatabaseErrorHandler handler;
    private final ArrayList<Level> levels = new ArrayList<>();
    private boolean readOnly;
    private volatile Database engine;

    private SQLiteDatabase(String path, CursorFactory factory, int flags, DatabaseErrorHandler handler) {
        this.path = path;
        this.factory = factory;
        this.handler = handler == null ? new DefaultDatabaseErrorHandler() : handler;
        readOnly = (flags & OPEN_READONLY) != 0;
    }

    // ---- Open and close

    public static SQLiteDatabase openDatabase(String path, CursorFactory factory, int flags) { return openDatabase(path, factory, flags, null); }
    public static SQLiteDatabase openDatabase(File path, OpenParams params) { return openDatabase(path.getPath(), params.getCursorFactory(), params.getOpenFlags(), params.getErrorHandler()); }
    public static SQLiteDatabase openOrCreateDatabase(File file, CursorFactory factory) { return openOrCreateDatabase(file.getPath(), factory); }
    public static SQLiteDatabase openOrCreateDatabase(String path, CursorFactory factory) { return openDatabase(path, factory, CREATE_IF_NECESSARY, null); }
    public static SQLiteDatabase openOrCreateDatabase(String path, CursorFactory factory, DatabaseErrorHandler handler) { return openDatabase(path, factory, CREATE_IF_NECESSARY, handler); }
    public static SQLiteDatabase create(CursorFactory factory) { return openDatabase(":memory:", factory, CREATE_IF_NECESSARY); }
    public static SQLiteDatabase createInMemory(OpenParams params) { return openDatabase(":memory:", params.getCursorFactory(), params.getOpenFlags() | CREATE_IF_NECESSARY, params.getErrorHandler()); }

    public static SQLiteDatabase openDatabase(String path, CursorFactory factory, int flags, DatabaseErrorHandler handler) {
        SQLiteDatabase out = new SQLiteDatabase(path, factory, flags, handler);
        if (!out.isInMemoryDatabase() && !petrel.Files.exists(path) && (flags & CREATE_IF_NECESSARY) == 0) throw new SQLiteCantOpenDatabaseException("unable to open database file: " + path + " (code 14 SQLITE_CANTOPEN)");
        try {
            out.engine = Database.open(out.isInMemoryDatabase() ? null : path);
        } catch (SQLiteDatabaseCorruptException e) {
            // The handler usually puts the broken file away, then a new one can begin.
            out.petrelCorrupt();
            out.engine = Database.open(path);
        }
        return out;
    }

    public static boolean deleteDatabase(File file) { return deleteDatabase(file, true); }

    public static boolean deleteDatabase(File file, boolean check) {
        if (file == null) throw new IllegalArgumentException("file must not be null");
        boolean out = file.delete();
        for (String end : new String[] {"-journal", "-shm", "-wal", "-new"}) out |= new File(file.getPath() + end).delete();
        return out;
    }

    Database engine() {
        Database out = engine;
        if (out == null) throw new IllegalStateException("attempt to re-open an already-closed object: " + this);
        return out;
    }

    void petrelCorrupt() { handler.onCorruption(this); }

    protected void finalize() {}

    protected void onAllReferencesReleased() {
        Database old = engine;
        engine = null;
        if (old == null) return;
        if (!levels.isEmpty() && old.lock.isHeldByCurrentThread()) {
            old.rollback();
            while (!levels.isEmpty()) {
                levels.remove(levels.size() - 1);
                old.lock.unlock();
            }
        }
        old.close();
    }

    public static int releaseMemory() { return 0; }
    public boolean isOpen() { return engine != null; }
    public boolean isReadOnly() { return readOnly; }
    public boolean isInMemoryDatabase() { return path.equals(":memory:"); }
    public void reopenReadWrite() { readOnly = false; }
    public final String getPath() { return path; }
    public String toString() { return "SQLiteDatabase: " + path; }

    // ---- Transactions

    private void begin(SQLiteTransactionListener listener) {
        Database db = engine();
        db.lock.lock();
        boolean done = false;
        try {
            if (levels.isEmpty()) db.begin();
            Level level = new Level();
            level.listener = listener;
            levels.add(level);
            if (listener != null) {
                try {
                    listener.onBegin();
                } catch (RuntimeException e) {
                    levels.remove(level);
                    if (levels.isEmpty()) db.rollback();
                    throw e;
                }
            }
            done = true;
        } finally {
            if (!done) db.lock.unlock();
        }
    }

    public void beginTransaction() { begin(null); }
    public void beginTransactionNonExclusive() { begin(null); }
    public void beginTransactionReadOnly() { begin(null); }
    public void beginTransactionWithListener(SQLiteTransactionListener listener) { begin(listener); }
    public void beginTransactionWithListenerNonExclusive(SQLiteTransactionListener listener) { begin(listener); }
    public void beginTransactionWithListenerReadOnly(SQLiteTransactionListener listener) { begin(listener); }

    private Level level() {
        if (!inTransaction()) throw new IllegalStateException("Cannot perform this operation because there is no current transaction.");
        return levels.get(levels.size() - 1);
    }

    public void setTransactionSuccessful() {
        Level level = level();
        if (level.good) throw new IllegalStateException("Cannot perform this operation because the transaction has already been marked successful.  The only thing you can do now is call endTransaction().");
        level.good = true;
    }

    /** What was done inside counts only if every level wanted it. */
    public void endTransaction() {
        Database db = engine();
        Level level = level();
        boolean good = level.good && !level.broken;
        RuntimeException failed = null;
        try {
            if (level.listener != null) {
                if (good) level.listener.onCommit();
                else level.listener.onRollback();
            }
        } catch (RuntimeException e) {
            failed = e;
            good = false;
        }
        levels.remove(levels.size() - 1);
        try {
            if (!levels.isEmpty()) {
                if (!good) levels.get(levels.size() - 1).broken = true;
            } else if (!good) {
                if (db.inTransaction()) db.rollback();
            } else {
                try {
                    db.commit();
                } catch (RuntimeException e) {
                    db.rollback();
                    throw e;
                }
            }
        } finally {
            db.lock.unlock();
        }
        if (failed != null) throw failed;
    }

    public boolean inTransaction() { return engine().lock.isHeldByCurrentThread() && !levels.isEmpty(); }
    public boolean isDbLockedByCurrentThread() { return engine().lock.isHeldByCurrentThread(); }
    public boolean isDbLockedByOtherThreads() { return false; }
    public boolean yieldIfContended() { return yieldIfContendedSafely(-1); }
    public boolean yieldIfContendedSafely() { return yieldIfContendedSafely(-1); }

    public boolean yieldIfContendedSafely(long sleep) {
        Database db = engine();
        Level level = level();
        if (!db.lock.hasQueuedThreads()) return false;
        if (levels.size() > 1) throw new IllegalStateException("Cannot perform this operation because a nested transaction is in progress.");
        SQLiteTransactionListener listener = level.listener;
        level.good = true;
        endTransaction();
        try {
            if (sleep > 0) Thread.sleep(sleep);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        begin(listener);
        return true;
    }

    @Deprecated public void setLockingEnabled(boolean on) {}
    @Deprecated public Map<String, String> getSyncedTables() { return new HashMap<>(0); }
    @Deprecated public void markTableSyncable(String table, String deleted) {}
    @Deprecated public void markTableSyncable(String table, String key, String update) {}

    // ---- Statements

    private static String first(String sql) {
        int from = 0;
        while (from < sql.length() && sql.charAt(from) <= ' ') from++;
        int to = from;
        while (to < sql.length() && Character.isLetter(sql.charAt(to))) to++;
        return sql.substring(from, to).toUpperCase(Locale.ROOT);
    }

    Database.Answer run(String sql, Object[] args) {
        Database db = engine();
        switch (first(sql)) {
            case "BEGIN":
                beginTransaction();
                return new Database.Answer();
            case "COMMIT": case "END":
                setTransactionSuccessful();
                endTransaction();
                return new Database.Answer();
            case "ROLLBACK":
                if (sql.toUpperCase(Locale.ROOT).contains(" TO ")) break;
                endTransaction();
                return new Database.Answer();
        }
        if (readOnly && db.writes(sql)) throw new SQLiteReadOnlyDatabaseException("attempt to write a readonly database (code 8 SQLITE_READONLY)");
        return db.run(sql, args);
    }

    public SQLiteStatement compileStatement(String sql) { return new SQLiteStatement(this, sql, null); }

    public void execSQL(String sql) {
        if (sql == null) throw new IllegalArgumentException("sql must not be null");
        execute(sql, null);
    }

    public void execSQL(String sql, Object[] args) {
        if (args == null) throw new IllegalArgumentException("Empty bindArgs");
        execute(sql, args);
    }

    public void execPerConnectionSQL(String sql, Object[] args) { execute(sql, args); }

    private Database.Answer execute(String sql, Object[] args) {
        try (SQLiteStatement one = new SQLiteStatement(this, sql, args)) {
            return one.run();
        }
    }

    public void validateSql(String sql, CancellationSignal signal) { engine().names(sql); }
    public long getLastInsertRowId() { return android.database.DatabaseUtils.longForQuery(this, "SELECT last_insert_rowid()", null); }
    public long getLastChangedRowCount() { return android.database.DatabaseUtils.longForQuery(this, "SELECT changes()", null); }
    public long getTotalChangedRowCount() { return android.database.DatabaseUtils.longForQuery(this, "SELECT total_changes()", null); }

    public Cursor query(boolean distinct, String table, String[] columns, String where, String[] args, String group, String having, String order, String limit) { return queryWithFactory(null, distinct, table, columns, where, args, group, having, order, limit, null); }
    public Cursor query(boolean distinct, String table, String[] columns, String where, String[] args, String group, String having, String order, String limit, CancellationSignal signal) { return queryWithFactory(null, distinct, table, columns, where, args, group, having, order, limit, signal); }
    public Cursor query(String table, String[] columns, String where, String[] args, String group, String having, String order) { return query(false, table, columns, where, args, group, having, order, null); }
    public Cursor query(String table, String[] columns, String where, String[] args, String group, String having, String order, String limit) { return query(false, table, columns, where, args, group, having, order, limit); }
    public Cursor queryWithFactory(CursorFactory factory, boolean distinct, String table, String[] columns, String where, String[] args, String group, String having, String order, String limit) { return queryWithFactory(factory, distinct, table, columns, where, args, group, having, order, limit, null); }

    public Cursor queryWithFactory(CursorFactory factory, boolean distinct, String table, String[] columns, String where, String[] args, String group, String having, String order, String limit, CancellationSignal signal) {
        return rawQueryWithFactory(factory, SQLiteQueryBuilder.buildQueryString(distinct, table, columns, where, group, having, order, limit), args, findEditTable(table), signal);
    }

    public Cursor rawQuery(String sql, String[] args) { return rawQueryWithFactory(null, sql, args, null, null); }
    public Cursor rawQuery(String sql, String[] args, CancellationSignal signal) { return rawQueryWithFactory(null, sql, args, null, signal); }
    public Cursor rawQueryWithFactory(CursorFactory factory, String sql, String[] args, String editTable) { return rawQueryWithFactory(factory, sql, args, editTable, null); }
    public Cursor rawQueryWithFactory(CursorFactory factory, String sql, String[] args, String editTable, CancellationSignal signal) { return new SQLiteDirectCursorDriver(this, sql, editTable, signal).query(factory != null ? factory : this.factory, args); }

    public static String findEditTable(String tables) {
        if (tables == null || tables.isEmpty()) throw new IllegalStateException("Invalid tables");
        for (int i = 0; i < tables.length(); i++) if (tables.charAt(i) == ' ' || tables.charAt(i) == ',') return tables.substring(0, i);
        return tables;
    }

    // ---- Rows

    public long insert(String table, String nullColumn, ContentValues values) {
        try {
            return insertWithOnConflict(table, nullColumn, values, CONFLICT_NONE);
        } catch (android.database.SQLException e) {
            Log.e("SQLiteDatabase", "Error inserting " + values, e);
            return -1;
        }
    }

    public long replace(String table, String nullColumn, ContentValues values) {
        try {
            return insertWithOnConflict(table, nullColumn, values, CONFLICT_REPLACE);
        } catch (android.database.SQLException e) {
            Log.e("SQLiteDatabase", "Error inserting " + values, e);
            return -1;
        }
    }

    public long insertOrThrow(String table, String nullColumn, ContentValues values) { return insertWithOnConflict(table, nullColumn, values, CONFLICT_NONE); }
    public long replaceOrThrow(String table, String nullColumn, ContentValues values) { return insertWithOnConflict(table, nullColumn, values, CONFLICT_REPLACE); }

    public long insertWithOnConflict(String table, String nullColumn, ContentValues values, int conflict) {
        StringBuilder sql = new StringBuilder("INSERT").append(CONFLICT[conflict]).append(conflict == 0 ? " INTO " : "INTO ").append(table).append('(');
        int count = values == null ? 0 : values.size();
        Object[] args = new Object[count];
        if (count > 0) {
            StringBuilder marks = new StringBuilder();
            int at = 0;
            for (String name : values.keySet()) {
                sql.append(at > 0 ? "," : "").append(name);
                marks.append(at > 0 ? ",?" : "?");
                args[at++] = values.get(name);
            }
            sql.append(") VALUES (").append(marks);
        } else {
            sql.append(nullColumn).append(") VALUES (NULL");
        }
        try (SQLiteStatement one = new SQLiteStatement(this, sql.append(')').toString(), args)) {
            return one.executeInsert();
        }
    }

    private static String where(String where) { return where == null || where.isEmpty() ? "" : " WHERE " + where; }
    public int delete(String table, String where, String[] args) { return (int) execute("DELETE FROM " + table + where(where), args).changes; }
    public int update(String table, ContentValues values, String where, String[] args) { return updateWithOnConflict(table, values, where, args, CONFLICT_NONE); }

    public int updateWithOnConflict(String table, ContentValues values, String where, String[] args, int conflict) {
        if (values == null || values.isEmpty()) throw new IllegalArgumentException("Empty values");
        StringBuilder sql = new StringBuilder("UPDATE").append(conflict == 0 ? " " : CONFLICT[conflict]).append(table).append(" SET ");
        ArrayList<Object> all = new ArrayList<>();
        for (String name : values.keySet()) {
            sql.append(all.isEmpty() ? "" : ",").append(name).append("=?");
            all.add(values.get(name));
        }
        if (args != null) all.addAll(Arrays.asList(args));
        return (int) execute(sql + where(where), all.toArray()).changes;
    }

    // ---- About the database

    public int getVersion() { return (int) android.database.DatabaseUtils.longForQuery(this, "PRAGMA user_version", null); }
    public void setVersion(int version) { execSQL("PRAGMA user_version = " + version); }
    public boolean needUpgrade(int version) { return version > getVersion(); }
    public long getMaximumSize() { return petrel.Files.ROOM; }
    public long setMaximumSize(long size) { return petrel.Files.ROOM; }
    public long getPageSize() { return 4096; }
    public void setPageSize(long size) {}

    /** All languages sort alike here. */
    public void setLocale(Locale locale) { if (locale == null) throw new IllegalArgumentException("locale must not be null."); }
    public void setMaxSqlCacheSize(int size) { if (size > MAX_SQL_CACHE_SIZE || size < 0) throw new IllegalStateException("expected value between 0 and " + MAX_SQL_CACHE_SIZE); }

    public void setForeignKeyConstraintsEnabled(boolean on) {
        if (inTransaction()) throw new IllegalStateException("Foreign key constraints may not be changed while in a transaction");
        engine().foreign = on;
    }

    /** Readers and writers take turns here, so there is nothing to turn on. */
    public boolean enableWriteAheadLogging() { return false; }
    public void disableWriteAheadLogging() {}
    public boolean isWriteAheadLoggingEnabled() { return false; }

    public List<Pair<String, String>> getAttachedDbs() {
        if (!isOpen()) return null;
        ArrayList<Pair<String, String>> out = new ArrayList<>();
        out.add(new Pair<>("main", path));
        return out;
    }

    public boolean isDatabaseIntegrityOk() { return true; }
    public void setCustomScalarFunction(String name, java.util.function.UnaryOperator<String> function) { throw new petrel.Missing("SQLiteDatabase.setCustomScalarFunction"); }
    public void setCustomAggregateFunction(String name, java.util.function.BinaryOperator<String> function) { throw new petrel.Missing("SQLiteDatabase.setCustomAggregateFunction"); }
}
