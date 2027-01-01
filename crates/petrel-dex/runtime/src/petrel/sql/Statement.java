// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteException;
import java.util.ArrayList;
import java.util.Arrays;

/** Something that can be done. What the parser made stays as it is and can be used again and again. */
abstract class Statement {
    String sql;
    ArrayList<String> binds;

    abstract void run(Database.Job job);
    boolean asks() { return false; }
    boolean changes() { return true; }

    static final class Query extends Statement {
        final Select select;

        Query(Select select) {
            this.select = select;
        }

        boolean asks() { return true; }
        boolean changes() { return false; }

        void run(Database.Job job) {
            Select bound = select.bind(job.scope);
            job.names = bound.names;
            job.rows = bound.run(job.env, job.db, job.binds);
        }
    }

    /** What INSERT, UPDATE and DELETE have in common. */
    static abstract class Change extends Statement {
        String table, alias;
        ArrayList<Select.With> with;
        Expr where, limit, offset;
        ArrayList<Select.Order> order;

        /** Each row that is meant: its number, `values` and, for a view, all columns. */
        ArrayList<Object[]> find(Database.Job job, Table target, ArrayList<Expr> values) {
            Select select = Select.all(table);
            select.with = with;
            select.order = order;
            select.limit = limit;
            select.offset = offset;
            Select.Core core = select.cores.get(0);
            core.from.get(0).alias = alias;
            core.where = where;
            ArrayList<Select.Result> all = core.results;
            core.results = new ArrayList<>();
            add(core, target == null ? new Expr.Value(null) : new Place(target));
            for (Expr one : values) add(core, one);
            if (target == null) core.results.addAll(all);
            return select.bind(job.scope).run(job.env, job.db, job.binds);
        }

        private static void add(Select.Core core, Expr expr) {
            Select.Result result = new Select.Result();
            result.expr = expr;
            result.text = "";
            core.results.add(result);
        }

        /** The table, or null if it is a view that a trigger looks after. */
        Table target(Database db, String event) {
            Table out = db.table(table);
            if (out != null) {
                if (out.name.startsWith("sqlite_") && !out.name.equals("sqlite_sequence")) throw Expr.error("table " + out.name + " may not be modified");
                return out;
            }
            if (!db.views.containsKey(Table.low(table))) throw Expr.error("no such table: " + table);
            if (!db.instead(table, event)) throw Expr.error("cannot modify " + table + " because it is a view");
            return null;
        }
    }

    /** The number of a row, whatever its columns are called. */
    private static final class Place extends Expr {
        final Table table;

        Place(Table table) {
            this.table = table;
        }

        Expr bind(Scope scope) { return new Expr.RowId(0, 0, table); }
        Object get(Env env) { return null; }
    }

    static final class Delete extends Change {
        void run(Database.Job job) {
            Table target = target(job.db, "DELETE");
            ArrayList<Object[]> rows = find(job, target, new ArrayList<>());
            long count = 0;
            for (Object[] row : rows) {
                if (target == null) {
                    job.db.fire(job, table, "DELETE", 2, Arrays.copyOfRange(row, 1, row.length), 0, null, 0, null);
                    count++;
                } else if (job.db.delete(job, target, (Long) row[0], true)) {
                    count++;
                }
            }
            job.db.count(count);
        }
    }

    static final class Update extends Change {
        int conflict;
        final ArrayList<String> columns = new ArrayList<>();
        final ArrayList<Expr> values = new ArrayList<>();

        void run(Database.Job job) {
            Database db = job.db;
            Table target = target(db, "UPDATE");
            if (target == null) {
                view(job);
                return;
            }
            int[] places = places(target, columns);
            long count = 0;
            for (Object[] found : find(job, target, values)) {
                long id = (Long) found[0];
                int at = target.find(id);
                if (at < 0) continue;
                Object[] row = target.rows[at].clone();
                Object next = id;
                for (int i = 0; i < places.length; i++) {
                    if (places[i] >= 0) row[places[i]] = found[i + 1];
                    if (places[i] < 0 || places[i] == target.id) next = found[i + 1];
                }
                if (db.update(job, target, id, next, row, columns, conflict)) count++;
            }
            db.count(count);
        }

        static int[] places(Table table, ArrayList<String> columns) {
            int[] out = new int[columns.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = table.column(columns.get(i));
                if (out[i] < 0 && !Scope.isId(columns.get(i))) throw Expr.error("no such column: " + columns.get(i));
            }
            return out;
        }

        private void view(Database.Job job) {
            ArrayList<String> names = job.db.viewNames(table);
            long count = 0;
            for (Object[] found : find(job, null, values)) {
                Object[] old = Arrays.copyOfRange(found, 1 + values.size(), found.length), row = old.clone();
                for (int i = 0; i < columns.size(); i++) {
                    int place = Database.index(names, columns.get(i));
                    if (place < 0) throw Expr.error("no such column: " + columns.get(i));
                    row[place] = found[i + 1];
                }
                job.db.fire(job, table, "UPDATE", 2, old, 0, row, 0, columns);
                count++;
            }
            job.db.count(count);
        }
    }

    static final class Upsert {
        ArrayList<String> on;
        final ArrayList<String> columns = new ArrayList<>();
        final ArrayList<Expr> values = new ArrayList<>();
        Expr where;
        boolean update;
    }

    static final class Insert extends Change {
        int conflict;
        ArrayList<String> columns;
        Select select;
        final ArrayList<Upsert> upserts = new ArrayList<>();

        void run(Database.Job job) {
            Database db = job.db;
            Table target = target(db, "INSERT");
            ArrayList<String> names = target == null ? db.viewNames(table) : new ArrayList<>(Arrays.asList(target.names()));
            int[] places = new int[columns == null ? names.size() : columns.size()];
            for (int i = 0; i < places.length; i++) {
                places[i] = columns == null ? i : Database.index(names, columns.get(i));
                if (places[i] < 0 && !(target != null && (Scope.isId(columns.get(i)) || target.search && columns.get(i).equalsIgnoreCase("docid")))) throw Expr.error("table " + table + " has no column named " + columns.get(i));
            }
            ArrayList<Object[]> rows;
            if (select == null) {
                rows = new ArrayList<>();
                rows.add(new Object[0]);
                places = new int[0];
            } else {
                Select from = select;
                if (with != null) {
                    from = new Select();
                    from.cores.addAll(select.cores);
                    from.between.addAll(select.between);
                    from.order = select.order;
                    from.limit = select.limit;
                    from.offset = select.offset;
                    from.with = new ArrayList<>(with);
                    if (select.with != null) from.with.addAll(select.with);
                }
                Select bound = from.bind(job.scope);
                if (bound.names.length != places.length) throw Expr.error(columns == null ? "table " + table + " has " + names.size() + " columns but " + bound.names.length + " values were supplied" : bound.names.length + " values for " + places.length + " columns");
                rows = bound.run(job.env, db, job.binds);
            }
            long count = 0;
            for (Object[] values : rows) {
                Object[] row = new Object[names.size()];
                Object id = null;
                if (target != null) for (int i = 0; i < row.length; i++) row[i] = target.columns.get(i).otherwise == null ? null : target.columns.get(i).otherwise.get(job.env);
                for (int i = 0; i < places.length; i++) {
                    if (places[i] < 0) id = values[i];
                    else row[places[i]] = values[i];
                }
                if (target == null) {
                    db.fire(job, table, "INSERT", 2, null, 0, row, 0, null);
                    count++;
                } else if (db.insert(job, target, id, row, conflict, upserts)) {
                    count++;
                }
            }
            db.count(count);
        }
    }

    /** INDEX, VIEW and TRIGGER. */
    static final class Make extends Statement {
        String kind, name, table, text;
        boolean ifNot, temporary;
        Table.Index index;
        ArrayList<Expr> parts;
        ArrayList<Boolean> downs;
        ArrayList<String> columns;
        Select select;
        Database.Trigger trigger;

        void run(Database.Job job) { job.db.make(this, job); }
    }

    static final class Drop extends Statement {
        String kind, name;
        boolean ifThere;

        void run(Database.Job job) { job.db.drop(this, job); }
    }

    static final class Alter extends Statement {
        String kind, table, from, to;

        void run(Database.Job job) { job.db.alter(this, job); }
    }

    static final class Pragma extends Statement {
        String name, value;

        boolean asks() { return true; }
        boolean changes() { return value != null && (name.equals("user_version") || name.equals("schema_version")); }
        void run(Database.Job job) { new Pragmas(job).run(name, value); }
    }

    static final class Simple extends Statement {
        String kind, name;

        Simple(String kind) {
            this.kind = kind;
        }

        boolean changes() { return false; }
        void run(Database.Job job) { job.db.simple(kind, name); }
    }

    static final class Raise extends Expr {
        final int how;
        final String text;

        Raise(int how, String text) {
            this.how = how;
            this.text = text;
        }

        Object get(Env env) {
            if (how == Table.IGNORE) throw new Skip();
            env.db.how = how;
            throw new SQLiteConstraintException(text + " (code 1811 SQLITE_CONSTRAINT_TRIGGER)");
        }
    }

    /** A trigger wants this row to be left alone. */
    static final class Skip extends SQLiteException {
        Skip() {
            super("RAISE(IGNORE)");
        }
    }
}
