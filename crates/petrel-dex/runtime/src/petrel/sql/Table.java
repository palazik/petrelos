// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;

/** The rows of a table, ordered by their number. */
final class Table {
    static final int ROLLBACK = 1, ABORT = 2, FAIL = 3, IGNORE = 4, REPLACE = 5;

    static final class Column {
        String name, type = "", collation;
        int affinity, notNull;
        Expr otherwise;
        String otherwiseText;
        int primary;
    }

    /** An index. Only unique ones do something: their values are never twice in the table. */
    static final class Index {
        String name, sql;
        /** c: made by CREATE INDEX, u: by UNIQUE, pk: by PRIMARY KEY. */
        String origin;
        boolean unique, temporary;
        /** -1 where it is no column but a part. */
        int[] columns;
        Expr[] parts;
        boolean[] down;
        String[] collations;
        int conflict;
        Expr where;
        HashMap<Object, Long> map;
    }

    static final class Foreign {
        int[] columns;
        String parent, remove = "NO ACTION", update = "NO ACTION";
        ArrayList<String> names;
        boolean late;
    }

    static final class Check {
        String name;
        Expr expr;
    }

    String name, sql;
    /** What the parser made of `sql`. */
    Parser.Create made;
    /** `counts`: numbers are never used again. `search`: made for full text search. */
    boolean temporary, counts, search, used;
    final ArrayList<Column> columns = new ArrayList<>();
    final ArrayList<Index> indexes = new ArrayList<>();
    final ArrayList<Foreign> foreign = new ArrayList<>();
    final ArrayList<Check> checks = new ArrayList<>();
    /** The column that is the number of the row, or -1. */
    int id = -1, idConflict;
    int size;
    long[] ids = new long[8];
    Object[][] rows = new Object[8][];
    /** The greatest number so far, for AUTOINCREMENT. */
    long last;
    /** Grows with each change. */
    int version;

    String[] names() {
        String[] out = new String[columns.size()];
        for (int i = 0; i < out.length; i++) out[i] = columns.get(i).name;
        return out;
    }

    int column(String name) {
        for (int i = 0; i < columns.size(); i++) if (columns.get(i).name.equalsIgnoreCase(name)) return i;
        return -1;
    }

    int need(String name) {
        int out = column(name);
        if (out < 0) throw Expr.error("table " + this.name + " has no column named " + name);
        return out;
    }

    Scope.Source source(String alias) {
        Scope.Source out = new Scope.Source();
        int n = columns.size();
        out.alias = alias == null ? name : alias;
        out.table = this;
        out.names = names();
        out.collations = new String[n];
        out.types = new String[n];
        out.affinities = new int[n];
        for (int i = 0; i < n; i++) {
            out.collations[i] = columns.get(i).collation;
            out.types[i] = columns.get(i).type;
            out.affinities[i] = columns.get(i).affinity;
        }
        return out;
    }

    int find(long id) {
        // Most rows come at the end.
        if (size == 0 || id > ids[size - 1]) return -size - 1;
        return Arrays.binarySearch(ids, 0, size, id);
    }

    void put(long id, Object[] row) {
        int at = find(id);
        version++;
        last = Math.max(last, id);
        if (at >= 0) {
            forget(at);
            rows[at] = row;
        } else {
            at = -at - 1;
            if (size == ids.length) {
                ids = Arrays.copyOf(ids, size * 2);
                rows = Arrays.copyOf(rows, size * 2);
            }
            System.arraycopy(ids, at, ids, at + 1, size - at);
            System.arraycopy(rows, at, rows, at + 1, size - at);
            ids[at] = id;
            rows[at] = row;
            size++;
        }
        for (Index one : indexes) {
            Object key = one.map == null ? null : key(one, id, row);
            if (key != null) one.map.put(key, id);
        }
    }

    void remove(long id) {
        int at = find(id);
        if (at < 0) return;
        version++;
        forget(at);
        size--;
        System.arraycopy(ids, at + 1, ids, at, size - at);
        System.arraycopy(rows, at + 1, rows, at, size - at);
        rows[size] = null;
    }

    private void forget(int at) {
        for (Index one : indexes) {
            Object key = one.map == null ? null : key(one, ids[at], rows[at]);
            if (key != null) one.map.remove(key);
        }
    }

    /** Null if the row does not count here. */
    Object key(Index one, long id, Object[] row) {
        if (one.where != null) {
            Env env = new Env(null, null, new Object[0], 1);
            env.rows[0] = row;
            env.ids[0] = id;
            if (!Boolean.TRUE.equals(Values.truth(one.where.get(env)))) return null;
        }
        Object[] out = new Object[one.columns.length];
        for (int i = 0; i < out.length; i++) {
            Object value = null;
            if (one.columns[i] >= 0) {
                value = row[one.columns[i]];
            } else {
                Env env = new Env(null, null, new Object[0], 1);
                env.rows[0] = row;
                env.ids[0] = id;
                value = one.parts[i].get(env);
            }
            out[i] = Values.key(value, one.collations[i]);
            if (out[i] == null) return null;
        }
        return out.length == 1 ? out[0] : Arrays.asList(out);
    }

    /** The row that already has these values, or -1 as its place. */
    Long same(Index one, long id, Object[] row) {
        if (one.map == null) {
            one.map = new HashMap<>();
            for (int i = 0; i < size; i++) {
                Object key = key(one, ids[i], rows[i]);
                if (key != null && one.map.put(key, ids[i]) != null) {
                    one.map = null;
                    throw new android.database.sqlite.SQLiteConstraintException("UNIQUE constraint failed: " + text(one) + " (code 2067 SQLITE_CONSTRAINT_UNIQUE)");
                }
            }
        }
        Object key = key(one, id, row);
        return key == null ? null : one.map.get(key);
    }

    String text(Index one) {
        StringBuilder out = new StringBuilder();
        for (int column : one.columns) {
            if (column < 0) return "index '" + one.name + "'";
            out.append(out.length() > 0 ? ", " : "").append(name).append('.').append(columns.get(column).name);
        }
        return out.toString();
    }

    /** Rows by the values of one column, for as long as nothing changes. */
    private static final class Lookup {
        int version = -1, asked;
        HashMap<Object, int[]> map;
    }

    private final HashMap<String, Lookup> lookups = new HashMap<>();

    /** The places of the rows with a value in a column. Null means that it is not worth it: go through all. */
    int[] places(int column, String collation, Object key, boolean often) {
        String name = column + "/" + collation;
        Lookup one = lookups.get(name);
        if (one == null) lookups.put(name, one = new Lookup());
        if (one.version != version) {
            one.asked = 0;
            one.version = version;
            one.map = null;
        }
        if (one.map == null) {
            if (!often && one.asked++ < 2 || size < 16) return null;
            one.map = group(rows, size, column, collation);
        }
        int[] out = one.map.get(key);
        return out == null ? NOTHING : out;
    }

    static final int[] NOTHING = {0};

    /** Lists of places. The first number of each says how long it is. */
    static HashMap<Object, int[]> group(Object[][] rows, int size, int column, String collation) {
        HashMap<Object, int[]> out = new HashMap<>();
        for (int i = 0; i < size; i++) {
            Object key = Values.key(rows[i][column], collation);
            if (key == null) continue;
            int[] old = out.get(key);
            if (old == null) old = new int[2];
            else if (old[0] + 1 == old.length) old = Arrays.copyOf(old, old.length * 2);
            old[++old[0]] = i;
            out.put(key, old);
        }
        return out;
    }

    static String low(String name) { return name.toLowerCase(Locale.ROOT); }
}
