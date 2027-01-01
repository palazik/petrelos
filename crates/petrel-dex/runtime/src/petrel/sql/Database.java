// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatatypeMismatchException;
import android.database.sqlite.SQLiteException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A database in memory that keeps a diary of its changes in a file, see `Store`.
 * Everything here has to be called while `lock` is held; the methods at the top take care of that.
 */
public final class Database {
    /** One statement at work. */
    static final class Job {
        final Database db;
        final Object[] binds;
        final Scope scope;
        final Env env;
        String[] names = {};
        ArrayList<Object[]> rows = new ArrayList<>();

        Job(Database db, Object[] binds, Scope scope, Env env) {
            this.db = db;
            this.binds = binds;
            this.scope = scope;
            this.env = env;
        }
    }

    static final class View {
        String name, sql;
        boolean temporary;
        ArrayList<String> columns;
        Select select;
    }

    static final class Trigger {
        String name, table, event, sql;
        boolean before, instead, temporary, busy;
        ArrayList<String> columns;
        Expr when;
        final ArrayList<Statement> steps = new ArrayList<>();
    }

    private static final class Mark {
        String name;
        int undo, log, late;
        boolean began;
    }

    /** What a statement gave back. */
    public static final class Answer {
        public String[] names;
        public ArrayList<Object[]> rows;
        public long changes, id;
    }

    private static final HashMap<String, Database> OPEN = new HashMap<>();

    public final String path;
    public final ReentrantLock lock = new ReentrantLock(true);
    private int users;

    final LinkedHashMap<String, Table> tables = new LinkedHashMap<>();
    final LinkedHashMap<String, View> views = new LinkedHashMap<>();
    final LinkedHashMap<String, Trigger> triggers = new LinkedHashMap<>();
    private HashMap<String, ArrayList<Trigger>> byTable;
    long changes, allChanges, lastId;
    int userVersion, schemaVersion;
    public boolean foreign;
    boolean allLate;
    /** What a broken rule does to the changes before it, for the statement at work. */
    int how;

    private final ArrayList<Runnable> undo = new ArrayList<>();
    private final ArrayList<Runnable> late = new ArrayList<>(), soon = new ArrayList<>();
    private final ArrayList<Mark> marks = new ArrayList<>();
    private boolean inside;
    final Store store;
    private final LinkedHashMap<String, Statement> parsed = new LinkedHashMap<String, Statement>(16, 0.75f, true) {
        protected boolean removeEldestEntry(java.util.Map.Entry<String, Statement> eldest) { return size() > 100; }
    };

    private Database(String path) {
        this.path = path;
        store = new Store(this, path);
    }

    // ---- From outside

    /** A null path is a database that is gone once it is closed. */
    public static Database open(String path) {
        if (path == null) return new Database(null);
        synchronized (OPEN) {
            Database out = OPEN.get(path);
            if (out == null) {
                out = new Database(path);
                out.store.load();
                OPEN.put(path, out);
            }
            out.users++;
            return out;
        }
    }

    public void close() {
        if (path == null) return;
        synchronized (OPEN) {
            if (--users > 0) return;
            OPEN.remove(path);
            lock.lock();
            try {
                if (inside) rollback();
                store.tidy();
            } finally {
                lock.unlock();
            }
        }
    }

    public boolean inTransaction() { return inside; }

    /** A statement from the file. */
    void repeat(String sql) {
        Object[] none = new Object[0];
        new Parser(sql).next().run(new Job(this, none, new Scope(null, this), new Env(null, this, none, 0)));
    }

    /** What was read from the file cannot be taken back. */
    void forget() {
        undo.clear();
        soon.clear();
        late.clear();
    }

    Statement parse(String sql) {
        Statement out = parsed.get(sql);
        if (out == null) {
            out = new Parser(sql).next();
            if (out == null) out = new Statement.Simple("");
            if (out.binds == null) out.binds = new ArrayList<>();
            parsed.put(sql, out);
        }
        return out;
    }

    /** How many values a statement wants. */
    public int wants(String sql) {
        lock.lock();
        try {
            return parse(sql).binds.size();
        } finally {
            lock.unlock();
        }
    }

    public boolean asks(String sql) {
        lock.lock();
        try {
            return parse(sql).asks();
        } finally {
            lock.unlock();
        }
    }

    public boolean writes(String sql) {
        lock.lock();
        try {
            return parse(sql).changes();
        } finally {
            lock.unlock();
        }
    }

    /** What a question will answer with, without asking it. */
    public String[] names(String sql) {
        lock.lock();
        try {
            Statement one = parse(sql);
            return one instanceof Statement.Query ? ((Statement.Query) one).select.bind(new Scope(null, this)).names : new String[0];
        } finally {
            lock.unlock();
        }
    }

    public Answer run(String sql, Object[] binds) {
        lock.lock();
        try {
            Statement one = parse(sql);
            Job job = new Job(this, binds, new Scope(null, this), new Env(null, this, binds, 0));
            long before = allChanges;
            if (one.changes() || one instanceof Statement.Simple) guarded(one, job);
            else one.run(job);
            Answer out = new Answer();
            out.names = job.names;
            out.rows = job.rows;
            out.changes = allChanges == before ? 0 : changes;
            out.id = lastId;
            return out;
        } finally {
            lock.unlock();
        }
    }

    /** All of it happens, or nothing. */
    private void guarded(Statement one, Job job) {
        Mark mark = mark(null);
        how = 0;
        changes = 0;
        boolean done = false;
        try {
            one.run(job);
            check(soon, 0);
            done = true;
            if (!inside) commit();
        } catch (RuntimeException | Error e) {
            soon.clear();
            if (how == Table.ROLLBACK && inside) {
                rollback();
            } else if (how != Table.FAIL || done) {
                // A COMMIT that broke a rule leaves everything as it was before it.
                if (!(one instanceof Statement.Simple)) back(mark);
            } else if (!inside) {
                commit();
            }
            throw e;
        }
    }

    public void begin() {
        if (inside) throw Expr.error("cannot start a transaction within a transaction");
        inside = true;
    }

    public void commit() {
        check(late, 0);
        store.commit();
        undo.clear();
        marks.clear();
        allLate = false;
        inside = false;
    }

    public void rollback() {
        Mark all = new Mark();
        back(all);
        marks.clear();
        allLate = false;
        inside = false;
    }

    private static void check(ArrayList<Runnable> list, int from) {
        // One check may be why there are more.
        for (int i = from; i < list.size(); i++) list.get(i).run();
        list.clear();
    }

    private Mark mark(String name) {
        Mark out = new Mark();
        out.name = name;
        out.undo = undo.size();
        out.log = store.size();
        out.late = late.size();
        return out;
    }

    private void back(Mark mark) {
        for (int i = undo.size() - 1; i >= mark.undo; i--) undo.remove(i).run();
        while (late.size() > mark.late) late.remove(late.size() - 1);
        store.back(mark.log);
        byTable = null;
    }

    void simple(String kind, String name) {
        switch (kind) {
            case "BEGIN": begin(); return;
            case "COMMIT":
                if (!inside) throw Expr.error("cannot commit - no transaction is active");
                commit();
                return;
            case "ROLLBACK":
                if (!inside) throw Expr.error("cannot rollback - no transaction is active");
                rollback();
                return;
            case "SAVEPOINT": {
                Mark mark = mark(name);
                mark.began = !inside;
                inside = true;
                marks.add(mark);
                return;
            }
            case "RELEASE": case "ROLLBACK TO": {
                int at = marks.size() - 1;
                while (at >= 0 && !marks.get(at).name.equalsIgnoreCase(name)) at--;
                if (at < 0) throw Expr.error("no such savepoint: " + name);
                Mark mark = marks.get(at);
                if (kind.equals("ROLLBACK TO")) back(mark);
                while (marks.size() > (kind.equals("RELEASE") ? at : at + 1)) marks.remove(marks.size() - 1);
                if (kind.equals("RELEASE") && mark.began) commit();
                return;
            }
            case "VACUUM":
                if (inside) throw Expr.error("cannot VACUUM from within a transaction");
                store.write();
        }
    }

    // ---- What there is

    static int index(ArrayList<String> names, String name) {
        for (int i = 0; i < names.size(); i++) if (names.get(i).equalsIgnoreCase(name)) return i;
        return -1;
    }

    Table table(String name) {
        String low = Table.low(name);
        Table out = tables.get(low);
        if (out != null) return out;
        switch (low) {
            case "sqlite_master": case "sqlite_schema": return master(false);
            case "sqlite_temp_master": case "sqlite_temp_schema": return master(true);
            case "sqlite_sequence": return sequence();
        }
        return null;
    }

    private static Table made(String name, String... columns) {
        Table out = new Table();
        out.name = name;
        for (String one : columns) {
            Table.Column column = new Table.Column();
            column.name = one;
            column.type = one.equals("rootpage") ? "INT" : "TEXT";
            column.affinity = Values.affinity(column.type);
            out.columns.add(column);
        }
        return out;
    }

    private Table master(boolean temporary) {
        Table out = made(temporary ? "sqlite_temp_master" : "sqlite_master", "type", "name", "tbl_name", "rootpage", "sql");
        long id = 0;
        for (Table one : tables.values()) {
            if (one.temporary != temporary) continue;
            out.put(++id, new Object[] {"table", one.name, one.name, one.search ? 0L : id + 1, one.sql});
            for (Table.Index index : one.indexes) out.put(++id, new Object[] {"index", index.name, one.name, id + 1, index.sql});
        }
        for (View one : views.values()) if (one.temporary == temporary) out.put(++id, new Object[] {"view", one.name, one.name, 0L, one.sql});
        for (Trigger one : triggers.values()) if (one.temporary == temporary) out.put(++id, new Object[] {"trigger", one.name, one.table, 0L, one.sql});
        boolean counts = false;
        for (Table one : tables.values()) counts |= one.counts && one.temporary == temporary;
        if (counts) out.put(++id, new Object[] {"table", "sqlite_sequence", "sqlite_sequence", id + 1, "CREATE TABLE sqlite_sequence(name,seq)"});
        return out;
    }

    /** Changes to this one go to the tables it tells of. */
    private Table sequence() {
        Table out = made("sqlite_sequence", "name", "seq");
        long id = 0;
        for (Table one : tables.values()) if (one.counts && one.last > 0) out.put(++id, new Object[] {one.name, one.last});
        return id == 0 && !hasCounts() ? null : out;
    }

    private boolean hasCounts() {
        for (Table one : tables.values()) if (one.counts) return true;
        return false;
    }

    private void sequence(Object name, Object value) {
        Table table = name == null ? null : tables.get(Table.low(Values.text(name)));
        if (table == null || !table.counts) return;
        long old = table.last;
        undo.add(() -> table.last = old);
        table.last = value == null ? 0 : Values.number(value).longValue();
        if (!table.temporary) store.last(table);
    }

    ArrayList<String> viewNames(String name) {
        View view = views.get(Table.low(name));
        return view.columns != null ? view.columns : new ArrayList<>(Arrays.asList(view.select.bind(new Scope(null, this)).names));
    }

    // ---- Rows

    private void put(Table table, long id, Object[] row) {
        int at = table.find(id);
        Object[] old = at >= 0 ? table.rows[at] : null;
        long last = table.last;
        undo.add(() -> {
            if (old == null) table.remove(id);
            else table.put(id, old);
            table.last = last;
        });
        table.put(id, row);
        if (!table.temporary) store.put(table, id, row);
    }

    private void remove(Table table, long id) {
        int at = table.find(id);
        if (at < 0) return;
        Object[] old = table.rows[at];
        undo.add(() -> table.put(id, old));
        table.remove(id);
        if (!table.temporary) store.remove(table, id);
    }

    void count(long count) {
        changes = count;
        allChanges += count;
    }

    private SQLiteException broken(int how, String text, String code) {
        this.how = how;
        return new SQLiteConstraintException(text + " (code " + code + ")");
    }

    /** Values as the columns want them. False if the row is to be left out. */
    private boolean ready(Table table, Object[] row, long id, int conflict) {
        for (int i = 0; i < row.length; i++) {
            Table.Column column = table.columns.get(i);
            row[i] = Values.apply(column.affinity, row[i]);
            if (row[i] != null || column.notNull == 0 || i == table.id) continue;
            int how = conflict != 0 ? conflict : column.notNull;
            if (how == Table.REPLACE && column.otherwise != null) row[i] = Values.apply(column.affinity, column.otherwise.get(new Env(null, this, new Object[0], 0)));
            if (row[i] != null) continue;
            if (how == Table.IGNORE) return false;
            throw broken(how, "NOT NULL constraint failed: " + table.name + "." + column.name, "1299 SQLITE_CONSTRAINT_NOTNULL");
        }
        if (table.checks.isEmpty()) return true;
        Scope scope = new Scope(null, this);
        scope.sources.add(table.source(null));
        Env env = new Env(null, this, new Object[0], 1);
        env.rows[0] = row;
        env.ids[0] = id;
        for (Table.Check one : table.checks) {
            if (!Boolean.FALSE.equals(Values.truth(one.expr.bind(scope).get(env)))) continue;
            if (conflict == Table.IGNORE) return false;
            throw broken(conflict, "CHECK constraint failed: " + one.name, "275 SQLITE_CONSTRAINT_CHECK");
        }
        return true;
    }

    private static Long id(Table table, Object value) {
        value = Values.apply(Values.INTEGER, value);
        if (value == null || value instanceof Long) return (Long) value;
        throw new SQLiteDatatypeMismatchException("datatype mismatch (code 20 SQLITE_MISMATCH)");
    }

    boolean insert(Job job, Table table, Object given, Object[] row, int conflict, ArrayList<Statement.Upsert> upserts) {
        if (table.name.equals("sqlite_sequence")) {
            sequence(row[0], row[1]);
            return true;
        }
        Long wanted = id(table, table.id >= 0 && given == null ? row[table.id] : given);
        if (!fire(job, table.name, "INSERT", 0, null, 0, row, wanted == null ? -1 : wanted, null)) return false;
        long id = wanted != null ? wanted : Math.max(table.size == 0 ? 0 : table.ids[table.size - 1], table.counts ? table.last : 0) + 1;
        if (wanted == null && id == Long.MIN_VALUE) throw new android.database.sqlite.SQLiteFullException("database or disk is full (code 13 SQLITE_FULL)");
        if (table.id >= 0) row[table.id] = id;
        if (!ready(table, row, id, conflict)) return false;
        // A number is used up even if the row is left out in the end.
        if (table.counts && wanted == null) sequence(table.name, id);
        if (table.find(id) >= 0) {
            Statement.Upsert upsert = upsert(upserts, table, null);
            if (upsert != null) return upsert(job, table, id, id, row, upsert);
            if (!clash(job, table, id, conflict != 0 ? conflict : table.idConflict, table.id < 0 ? table.name + ".rowid" : table.name + "." + table.columns.get(table.id).name, "1555 SQLITE_CONSTRAINT_PRIMARYKEY")) return false;
        }
        for (Table.Index one : table.indexes) {
            Long other = one.unique ? table.same(one, id, row) : null;
            if (other == null) continue;
            Statement.Upsert upsert = upsert(upserts, table, one);
            if (upsert != null) return upsert(job, table, other, id, row, upsert);
            if (!clash(job, table, other, conflict != 0 ? conflict : one.conflict, table.text(one), code(one))) return false;
        }
        put(table, id, row);
        lastId = id;
        if (foreign) child(table, id, row);
        fire(job, table.name, "INSERT", 1, null, 0, row, id, null);
        return true;
    }

    private static String code(Table.Index one) { return one.origin.equals("pk") ? "1555 SQLITE_CONSTRAINT_PRIMARYKEY" : "2067 SQLITE_CONSTRAINT_UNIQUE"; }

    /** A value is there already. True if the other row had to go, false if this one is left out. */
    private boolean clash(Job job, Table table, long other, int how, String what, String code) {
        if (how == Table.IGNORE) return false;
        if (how != Table.REPLACE) throw broken(how, "UNIQUE constraint failed: " + what, code);
        delete(job, table, other, false);
        return true;
    }

    private static Statement.Upsert upsert(ArrayList<Statement.Upsert> all, Table table, Table.Index index) {
        if (all == null) return null;
        for (Statement.Upsert one : all) {
            if (one.on == null) return one;
            int count = index == null ? 1 : index.columns.length, same = 0;
            for (int i = 0; i < count; i++) {
                int column = index == null ? table.id : index.columns[i];
                if (column >= 0 && index(one.on, table.columns.get(column).name) >= 0) same++;
            }
            if (same == count && one.on.size() == count) return one;
        }
        return null;
    }

    private boolean upsert(Job job, Table table, long id, long newId, Object[] excluded, Statement.Upsert one) {
        if (!one.update) return false;
        Scope scope = new Scope(job.scope, this);
        scope.sources.add(table.source(null));
        Scope.Source other = table.source("excluded");
        other.hidden = new boolean[other.names.length];
        Arrays.fill(other.hidden, true);
        scope.sources.add(other);
        Env env = new Env(job.env, this, job.binds, 2);
        env.rows[0] = table.rows[table.find(id)];
        env.ids[0] = id;
        env.rows[1] = excluded;
        env.ids[1] = newId;
        if (one.where != null && !Boolean.TRUE.equals(Values.truth(one.where.bind(scope).get(env)))) return false;
        Object[] row = env.rows[0].clone();
        int[] places = Statement.Update.places(table, one.columns);
        Object next = id;
        for (int i = 0; i < places.length; i++) {
            Object value = one.values.get(i).bind(scope).get(env);
            if (places[i] >= 0) row[places[i]] = value;
            if (places[i] < 0 || places[i] == table.id) next = value;
        }
        return update(job, table, id, next, row, one.columns, 0);
    }

    boolean update(Job job, Table table, long id, Object given, Object[] row, ArrayList<String> columns, int conflict) {
        int at = table.find(id);
        Object[] old = table.rows[at];
        if (table.name.equals("sqlite_sequence")) {
            sequence(row[0], row[1]);
            return true;
        }
        Long next = id(table, given);
        if (next == null) throw table.id < 0 ? new SQLiteDatatypeMismatchException("datatype mismatch (code 20 SQLITE_MISMATCH)") : broken(conflict, "NOT NULL constraint failed: " + table.name + "." + table.columns.get(table.id).name, "1299 SQLITE_CONSTRAINT_NOTNULL");
        if (table.id >= 0) row[table.id] = next;
        if (!fire(job, table.name, "UPDATE", 0, old, id, row, next, columns) || table.find(id) < 0) return false;
        if (!ready(table, row, next, conflict)) return false;
        if (next != id && table.find(next) >= 0 && !clash(job, table, next, conflict != 0 ? conflict : table.idConflict, table.name + "." + (table.id < 0 ? "rowid" : table.columns.get(table.id).name), "1555 SQLITE_CONSTRAINT_PRIMARYKEY")) return false;
        for (Table.Index one : table.indexes) {
            Long other = one.unique ? table.same(one, next, row) : null;
            if (other != null && other != id && !clash(job, table, other, conflict != 0 ? conflict : one.conflict, table.text(one), code(one))) return false;
        }
        if (next != id) remove(table, id);
        put(table, next, row);
        if (foreign) {
            child(table, next, row);
            parent(job, table, old, row);
        }
        fire(job, table.name, "UPDATE", 1, old, id, row, next, columns);
        return true;
    }

    boolean delete(Job job, Table table, long id, boolean fires) {
        int at = table.find(id);
        if (at < 0) return false;
        Object[] old = table.rows[at];
        if (table.name.equals("sqlite_sequence")) {
            sequence(old[0], null);
            return true;
        }
        if (fires && !fire(job, table.name, "DELETE", 0, old, id, null, 0, null)) return false;
        remove(table, id);
        if (foreign) parent(job, table, old, null);
        if (fires) fire(job, table.name, "DELETE", 1, old, id, null, 0, null);
        return true;
    }

    // ---- Foreign keys

    private static SQLiteException foreignKey() { return new SQLiteConstraintException("FOREIGN KEY constraint failed (code 787 SQLITE_CONSTRAINT_FOREIGNKEY)"); }

    /** Which columns of the parent are meant. */
    private static int[] parents(Table parent, Table.Foreign key) {
        int[] out = new int[key.columns.length];
        int found = 0;
        for (int i = 0; i < out.length; i++) {
            if (key.names != null) {
                out[i] = parent.column(key.names.get(i));
                if (out[i] >= 0) found++;
                continue;
            }
            for (int j = 0; j < parent.columns.size(); j++) {
                if (parent.columns.get(j).primary != i + 1) continue;
                out[i] = j;
                found++;
            }
        }
        if (found != out.length) throw Expr.error("foreign key mismatch - \"" + parent.name + "\"");
        return out;
    }

    boolean hasParent(Table.Foreign key, Object[] row) {
        Table parent = table(key.parent);
        if (parent == null) throw Expr.error("no such table: main." + key.parent);
        int[] columns = parents(parent, key);
        if (columns.length == 1 && columns[0] == parent.id) {
            Object value = Values.apply(Values.INTEGER, row[key.columns[0]]);
            return value instanceof Long && parent.find((Long) value) >= 0;
        }
        Object[] wanted = new Object[parent.columns.size()];
        for (int i = 0; i < columns.length; i++) wanted[columns[i]] = Values.apply(parent.columns.get(columns[i]).affinity, row[key.columns[i]]);
        int[] sorted = columns.clone();
        Arrays.sort(sorted);
        for (Table.Index one : parent.indexes) {
            if (!one.unique || one.where != null) continue;
            int[] own = one.columns.clone();
            Arrays.sort(own);
            if (Arrays.equals(own, sorted)) return parent.same(one, 0, wanted) != null;
        }
        throw Expr.error("foreign key mismatch - \"" + parent.name + "\"");
    }

    private static boolean full(Table.Foreign key, Object[] row) {
        for (int one : key.columns) if (row[one] == null) return false;
        return true;
    }

    private void child(Table table, long id, Object[] row) {
        for (Table.Foreign key : table.foreign) {
            if (!full(key, row)) continue;
            (key.late || allLate ? late : soon).add(() -> {
                int at = table.find(id);
                if (at >= 0 && table.rows[at] == row && !hasParent(key, row)) throw foreignKey();
            });
        }
    }

    /** A row went or changed. What becomes of those that point to it? */
    private void parent(Job job, Table table, Object[] old, Object[] now) {
        for (Table child : new ArrayList<>(tables.values())) {
            for (Table.Foreign key : child.foreign) {
                if (!key.parent.equalsIgnoreCase(table.name)) continue;
                int[] columns = parents(table, key);
                boolean same = now != null, empty = false;
                for (int one : columns) {
                    same = same && Values.compare(old[one], now[one], null) == 0;
                    empty |= old[one] == null;
                }
                if (same || empty) continue;
                for (long id : children(child, key, columns, old)) child(job, child, key, columns, id, now);
            }
        }
    }

    private static ArrayList<Long> children(Table child, Table.Foreign key, int[] columns, Object[] old) {
        ArrayList<Long> out = new ArrayList<>();
        Table.Column first = child.columns.get(key.columns[0]);
        int[] places = child.places(key.columns[0], first.collation, Values.key(Values.apply(first.affinity, old[columns[0]]), first.collation), false);
        int count = places == null ? child.size : places[0];
        for (int i = 0; i < count; i++) {
            int at = places == null ? i : places[i + 1];
            boolean fits = true;
            for (int j = 0; j < columns.length && fits; j++) {
                Table.Column column = child.columns.get(key.columns[j]);
                fits = Values.compare(child.rows[at][key.columns[j]], Values.apply(column.affinity, old[columns[j]]), column.collation) == 0;
            }
            if (fits) out.add(child.ids[at]);
        }
        return out;
    }

    private void child(Job job, Table child, Table.Foreign key, int[] columns, long id, Object[] now) {
        int at = child.find(id);
        if (at < 0) return;
        Object[] row = child.rows[at];
        String action = now == null ? key.remove : key.update;
        switch (action) {
            case "RESTRICT": throw foreignKey();
            case "NO ACTION":
                (key.late || allLate ? late : soon).add(() -> {
                    int then = child.find(id);
                    if (then >= 0 && child.rows[then] == row && !hasParent(key, row)) throw foreignKey();
                });
                return;
            case "CASCADE":
                if (now == null) {
                    delete(job, child, id, true);
                    return;
                }
        }
        Object[] next = row.clone();
        ArrayList<String> names = new ArrayList<>();
        Object nextId = id;
        for (int i = 0; i < columns.length; i++) {
            Table.Column column = child.columns.get(key.columns[i]);
            names.add(column.name);
            next[key.columns[i]] = action.equals("CASCADE") ? now[columns[i]] : action.equals("SET DEFAULT") && column.otherwise != null ? column.otherwise.get(job.env) : null;
            if (key.columns[i] == child.id) nextId = next[key.columns[i]];
        }
        update(job, child, id, nextId, next, names, 0);
    }

    // ---- Triggers

    private ArrayList<Trigger> triggers(String table) {
        if (byTable == null) {
            byTable = new HashMap<>();
            for (Trigger one : triggers.values()) byTable.computeIfAbsent(Table.low(one.table), key -> new ArrayList<>()).add(one);
        }
        return byTable.isEmpty() ? null : byTable.get(Table.low(table));
    }

    boolean instead(String table, String event) {
        ArrayList<Trigger> all = triggers(table);
        if (all != null) for (Trigger one : all) if (one.instead && one.event.equals(event)) return true;
        return false;
    }

    /** `when` is 0 before, 1 after and 2 instead. False if the row is to be left alone. */
    boolean fire(Job job, String table, String event, int when, Object[] old, long oldId, Object[] now, long id, ArrayList<String> columns) {
        ArrayList<Trigger> all = triggers(table);
        if (all == null) return true;
        for (Trigger one : all) {
            if (one.busy || !one.event.equals(event) || when != (one.instead ? 2 : one.before ? 0 : 1)) continue;
            if (one.columns != null && columns != null) {
                boolean any = false;
                for (String name : one.columns) any |= index(columns, name) >= 0;
                if (!any) continue;
            }
            Scope scope = new Scope(null, this);
            Env env = new Env(null, this, new Object[0], (old == null ? 0 : 1) + (now == null ? 0 : 1));
            int at = 0;
            if (old != null) {
                scope.sources.add(source(table, "old"));
                env.rows[at] = old;
                env.ids[at++] = oldId;
            }
            if (now != null) {
                scope.sources.add(source(table, "new"));
                env.rows[at] = now;
                env.ids[at] = id;
            }
            long count = changes, last = lastId;
            one.busy = true;
            try {
                if (one.when != null && !Boolean.TRUE.equals(Values.truth(one.when.bind(scope).get(env)))) continue;
                for (Statement step : one.steps) step.run(new Job(this, env.binds, scope, env));
            } catch (Statement.Skip e) {
                return false;
            } finally {
                one.busy = false;
                changes = count;
                lastId = last;
            }
        }
        return true;
    }

    private Scope.Source source(String name, String alias) {
        Table table = table(name);
        if (table != null) return table.source(alias);
        ArrayList<String> names = viewNames(name);
        return made(name, names.toArray(new String[0])).source(alias);
    }

    // ---- Tables and the rest

    /** Remembers a change of what there is, and how to take it back. */
    private void changed(boolean temporary, String sql, Runnable back) {
        undo.add(back);
        schemaVersion++;
        byTable = null;
        if (!temporary) store.statement(sql);
    }

    private <T> void set(LinkedHashMap<String, T> map, String name, T value, boolean temporary, String sql) {
        LinkedHashMap<String, T> before = new LinkedHashMap<>(map);
        if (value == null) map.remove(Table.low(name));
        else map.put(Table.low(name), value);
        changed(temporary, sql, () -> {
            map.clear();
            map.putAll(before);
        });
    }

    private boolean there(String name) { return table(name) != null || views.containsKey(Table.low(name)); }

    void create(Parser.Create one, Job job) {
        Table made = one.table;
        if (there(made.name)) {
            if (one.ifNot) return;
            throw Expr.error("table " + made.name + " already exists");
        }
        if (made.name.toLowerCase(java.util.Locale.ROOT).startsWith("sqlite_")) throw Expr.error("object name reserved for internal use: " + made.name);
        ArrayList<Object[]> rows = null;
        String sql = made.sql;
        if (one.select != null) {
            Select select = one.select.bind(job.scope);
            StringBuilder text = new StringBuilder("CREATE ").append(made.temporary ? "TEMP " : "").append("TABLE ").append(quote(made.name)).append("(");
            String[] types = {"", " TEXT", " NUM", " INT", " REAL"};
            for (int i = 0; i < select.names.length; i++) text.append(i > 0 ? "," : "").append(quote(select.names[i])).append(types[Math.max(0, select.affinity(i))]);
            sql = text.append(")").toString();
            rows = select.run(job.env, this, job.binds);
        }
        // The statement may run again, so the table has to be a new one.
        Table table = ((Parser.Create) new Parser(sql).next()).table;
        ready(table);
        set(tables, table.name, table, table.temporary, sql);
        long id = 0;
        if (rows != null) {
            for (Object[] row : rows) {
                ready(table, row, ++id, 0);
                put(table, id, row);
            }
        }
    }

    private void ready(Table table) {
        for (Table.Column one : table.columns) if (one.otherwise != null) one.otherwise = one.otherwise.bind(new Scope(null, this));
    }

    static String quote(String name) { return "\"" + name.replace("\"", "\"\"") + "\""; }

    /** An index for a table, made from its text. */
    private Table.Index index(Statement.Make one, Table table) {
        Table.Index out = new Table.Index();
        out.name = one.name;
        out.sql = one.text;
        out.origin = "c";
        out.unique = one.index.unique;
        int n = one.parts.size();
        out.columns = new int[n];
        out.parts = new Expr[n];
        out.down = new boolean[n];
        out.collations = new String[n];
        Scope scope = new Scope(null, this);
        scope.sources.add(table.source(null));
        for (int i = 0; i < n; i++) {
            Expr part = one.parts.get(i);
            Expr plain = part instanceof Expr.Collate ? ((Expr.Collate) part).one : part;
            // Here "name" is a column even in quotes.
            out.columns[i] = plain instanceof Expr.Name ? table.column(((Expr.Name) plain).name) : plain instanceof Expr.Value ? table.column(Values.text(((Expr.Value) plain).value)) : -1;
            if (out.columns[i] < 0 && (plain instanceof Expr.Name || plain instanceof Expr.Value)) throw Expr.error("table " + table.name + " has no column named " + (plain instanceof Expr.Name ? ((Expr.Name) plain).name : Values.text(((Expr.Value) plain).value)));
            if (out.columns[i] < 0) out.parts[i] = part.bind(scope);
            out.collations[i] = part instanceof Expr.Collate ? part.collation() : out.columns[i] < 0 ? null : table.columns.get(out.columns[i]).collation;
            out.down[i] = one.downs.get(i);
        }
        out.where = one.index.where == null ? null : one.index.where.bind(scope);
        return out;
    }

    private Table ownerOf(String index) {
        for (Table one : tables.values()) for (Table.Index each : one.indexes) if (each.name.equalsIgnoreCase(index)) return one;
        return null;
    }

    void make(Statement.Make one, Job job) {
        switch (one.kind) {
            case "INDEX": {
                if (ownerOf(one.name) != null) {
                    if (one.ifNot) return;
                    throw Expr.error("index " + one.name + " already exists");
                }
                Table table = tables.get(Table.low(one.table));
                if (table == null) throw Expr.error("no such table: main." + one.table);
                Table.Index index = index(one, table);
                // Looks through what is there already.
                if (index.unique) table.same(index, 0, table.size == 0 ? new Object[table.columns.size()] : table.rows[0]);
                table.indexes.add(index);
                changed(table.temporary, one.text, () -> table.indexes.remove(index));
                return;
            }
            case "VIEW": {
                if (there(one.name)) {
                    if (one.ifNot) return;
                    throw Expr.error("table " + one.name + " already exists");
                }
                View view = new View();
                view.name = one.name;
                view.sql = one.text;
                view.columns = one.columns;
                view.select = one.select;
                view.temporary = one.temporary;
                set(views, one.name, view, one.temporary, one.text);
                return;
            }
            default: {
                if (triggers.containsKey(Table.low(one.name))) {
                    if (one.ifNot) return;
                    throw Expr.error("trigger " + one.name + " already exists");
                }
                if (!there(one.table)) throw Expr.error("no such table: main." + one.table);
                Table table = tables.get(Table.low(one.table));
                one.trigger.sql = one.text;
                one.trigger.temporary = one.temporary || table != null && table.temporary;
                set(triggers, one.name, one.trigger, one.trigger.temporary, one.text);
            }
        }
    }

    void drop(Statement.Drop one, Job job) {
        String low = Table.low(one.name), sql = "DROP " + one.kind + " " + quote(one.name);
        switch (one.kind) {
            case "TABLE": {
                Table table = tables.get(low);
                if (table == null) break;
                if (foreign) for (int i = table.size - 1; i >= 0; i--) delete(job, table, table.ids[i], false);
                dropTriggers(table.name);
                set(tables, table.name, null, table.temporary, sql);
                return;
            }
            case "INDEX": {
                Table table = ownerOf(one.name);
                if (table == null) break;
                ArrayList<Table.Index> before = new ArrayList<>(table.indexes);
                for (Table.Index index : before) {
                    if (!index.name.equalsIgnoreCase(one.name)) continue;
                    if (index.sql == null) throw Expr.error("index associated with UNIQUE or PRIMARY KEY constraint cannot be dropped");
                    table.indexes.remove(index);
                }
                changed(table.temporary, sql, () -> {
                    for (Table.Index index : before) index.map = null;
                    table.indexes.clear();
                    table.indexes.addAll(before);
                });
                return;
            }
            case "VIEW": {
                View view = views.get(low);
                if (view == null) break;
                dropTriggers(view.name);
                set(views, view.name, null, view.temporary, sql);
                return;
            }
            default: {
                Trigger trigger = triggers.get(low);
                if (trigger == null) break;
                set(triggers, trigger.name, null, trigger.temporary, sql);
                return;
            }
        }
        if (!one.ifThere) throw Expr.error("no such " + one.kind.toLowerCase(java.util.Locale.ROOT) + ": " + one.name);
    }

    private void dropTriggers(String table) {
        for (Trigger one : new ArrayList<>(triggers.values())) {
            if (one.table.equalsIgnoreCase(table)) set(triggers, one.name, null, one.temporary, "DROP TRIGGER " + quote(one.name));
        }
    }

    /** The same text with another name in it. Only names are looked at, not what is in quotes as text. */
    private static String renamed(String sql, String from, String to, int most) {
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (Lexer.Token one : Lexer.cut(sql)) {
            if (one.kind != Lexer.NAME && one.kind != Lexer.QUOTED || !one.text.equalsIgnoreCase(from) || most-- <= 0) continue;
            out.append(sql, at, one.from).append(quote(to));
            at = one.to;
        }
        return out.append(sql.substring(at)).toString();
    }

    void alter(Statement.Alter one, Job job) {
        Table table = tables.get(Table.low(one.table));
        if (table == null) throw Expr.error("no such table: " + one.table);
        if (table.search && !one.kind.equals("NAME")) throw Expr.error("virtual tables may not be altered");
        boolean name = one.kind.equals("NAME");
        int gone = -1;
        String sql = table.sql, log = "ALTER TABLE " + quote(table.name) + " ";
        if (name) {
            if (there(one.to) && !one.to.equalsIgnoreCase(table.name)) throw Expr.error("there is already another table or index with this name: " + one.to);
            sql = renamed(sql, table.name, one.to, 1);
            log += "RENAME TO " + quote(one.to);
        } else if (one.kind.equals("ADD")) {
            if (table.column(one.from) >= 0) throw Expr.error("duplicate column name: " + one.from);
            // Rules for the whole table stand after the columns.
            int at = table.made.places.get(table.made.places.size() - 1)[1];
            sql = table.sql.substring(0, at) + ", " + one.to + table.sql.substring(at);
            log += "ADD COLUMN " + one.to;
        } else {
            gone = table.column(one.from);
            if (gone < 0) throw Expr.error("no such column: \"" + one.from + "\"");
            if (one.kind.equals("COLUMN")) {
                gone = -1;
                if (table.column(one.to) >= 0 && !one.to.equalsIgnoreCase(one.from)) throw Expr.error("duplicate column name: " + one.to);
                sql = renamed(sql, one.from, one.to, Integer.MAX_VALUE);
                log += "RENAME COLUMN " + quote(one.from) + " TO " + quote(one.to);
            } else {
                if (table.columns.get(gone).primary > 0) throw Expr.error("cannot drop PRIMARY KEY column: \"" + one.from + "\"");
                for (Table.Index index : table.indexes) for (int column : index.columns) if (column == gone) throw Expr.error("error in index " + index.name + ": cannot drop column \"" + one.from + "\"");
                int[] place = table.made.places.get(gone);
                if (table.columns.size() == 1) throw Expr.error("cannot drop column \"" + one.from + "\": no other columns exist");
                int from = gone == 0 ? place[0] : table.made.places.get(gone - 1)[1], to = gone == 0 ? table.made.places.get(1)[0] : place[1];
                sql = sql.substring(0, from) + sql.substring(to);
                log += "DROP COLUMN " + quote(one.from);
            }
        }
        Table made = ((Parser.Create) new Parser(sql).next()).table;
        ready(made);
        made.temporary = table.temporary;
        made.last = table.last;
        int width = made.columns.size();
        Table.Column added = width > table.columns.size() ? made.columns.get(width - 1) : null;
        if (added != null) {
            if (added.primary > 0) throw Expr.error("Cannot add a PRIMARY KEY column");
            for (Table.Index index : made.indexes) if (index.columns.length == 1 && index.columns[0] == width - 1) throw Expr.error("Cannot add a UNIQUE column");
            if (added.notNull != 0 && (added.otherwise == null || added.otherwise.get(job.env) == null)) throw Expr.error("Cannot add a NOT NULL column with default value NULL");
        }
        Object otherwise = added == null || added.otherwise == null ? null : Values.apply(added.affinity, added.otherwise.get(job.env));
        made.size = table.size;
        made.ids = table.ids.clone();
        made.rows = new Object[table.rows.length][];
        for (int i = 0; i < table.size; i++) {
            Object[] row = table.rows[i];
            if (added != null) {
                row = Arrays.copyOf(row, width);
                row[width - 1] = otherwise;
            } else if (gone >= 0) {
                row = new Object[width];
                for (int j = 0; j < width; j++) row[j] = table.rows[i][j < gone ? j : j + 1];
            }
            made.rows[i] = row;
        }
        for (Table.Index index : table.indexes) {
            if (index.sql == null) continue;
            String text = index.sql;
            if (name) {
                // The name of the index comes first and may be the same.
                int on = on(text);
                text = text.substring(0, on) + renamed(text.substring(on), table.name, one.to, 1);
            } else if (one.kind.equals("COLUMN")) {
                int on = on(text);
                int bracket = text.indexOf('(', on);
                text = text.substring(0, bracket) + renamed(text.substring(bracket), one.from, one.to, Integer.MAX_VALUE);
            }
            made.indexes.add(index((Statement.Make) new Parser(text).next(), made));
        }
        LinkedHashMap<String, Table> before = new LinkedHashMap<>(tables);
        LinkedHashMap<String, Table> after = new LinkedHashMap<>();
        for (Table each : tables.values()) after.put(Table.low(each == table ? made.name : each.name), each == table ? made : each);
        tables.clear();
        tables.putAll(after);
        changed(table.temporary, log, () -> {
            tables.clear();
            tables.putAll(before);
        });
        if (!name) return;
        for (Trigger each : new ArrayList<>(triggers.values())) {
            if (!each.table.equalsIgnoreCase(table.name)) continue;
            String old = each.table, text = each.sql;
            undo.add(() -> {
                each.table = old;
                each.sql = text;
            });
            each.table = made.name;
            each.sql = renamed(text, table.name, made.name, 1);
        }
        for (Table child : tables.values()) {
            for (Table.Foreign key : child.foreign) {
                if (!foreign || !key.parent.equalsIgnoreCase(table.name)) continue;
                String old = key.parent, text = child.sql;
                undo.add(() -> {
                    key.parent = old;
                    child.sql = text;
                });
                key.parent = made.name;
                child.sql = renamed(text, table.name, made.name, Integer.MAX_VALUE);
            }
        }
    }

    private static int on(String sql) {
        for (Lexer.Token one : Lexer.cut(sql)) if (one.kind == Lexer.NAME && one.text.equalsIgnoreCase("ON")) return one.to;
        return 0;
    }

    void version(int version) {
        int old = userVersion;
        undo.add(() -> userVersion = old);
        userVersion = version;
        store.version(version);
    }
}
