// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;

/** A question. The parser fills it, `bind` makes one that can be run. */
final class Select {
    static final class Result {
        Expr expr;
        String alias, star, text;
        boolean all;
    }

    static final class From {
        String table, alias;
        Select select;
        boolean left, natural;
        Expr on;
        ArrayList<String> using;
    }

    static final class Order {
        Expr expr;
        boolean down;
        /** -1: as it comes, 0: nulls first, 1: nulls last. */
        int nulls = -1;
        int column = -1;
    }

    static final class With {
        String name;
        ArrayList<String> columns;
        Select select;
        boolean recursive;
    }

    static final class Core {
        boolean distinct;
        ArrayList<Result> results = new ArrayList<>();
        ArrayList<From> from = new ArrayList<>();
        Expr where, having;
        ArrayList<Expr> group;
        ArrayList<ArrayList<Expr>> values;
        // ---- After `bind`
        Scope scope;
        ArrayList<Expr> out;
        ArrayList<Expr.Sum> sums;
        /** What has to be true once a source has its row. */
        ArrayList<Expr>[] on, tests;
        boolean[] left;
        /** How to find the rows of a source by a value: its column and what that has to be. */
        Expr.Column[] column;
        Expr[] value;
        boolean[] byId;
    }

    final ArrayList<Core> cores = new ArrayList<>();
    final ArrayList<String> between = new ArrayList<>();
    ArrayList<Order> order;
    ArrayList<With> with;
    Expr limit, offset;
    // ---- After `bind`
    boolean reachesOut;
    String[] names;
    /** For a `WITH` that asks itself: where it finds its last rows. */
    private Table work;
    private boolean once;

    static Select all(String table) {
        Select out = new Select();
        Core core = new Core();
        Result result = new Result();
        result.all = true;
        core.results.add(result);
        From from = new From();
        from.table = table;
        core.from.add(from);
        out.cores.add(core);
        return out;
    }

    int affinity(int column) { return cores.get(0).values != null ? Values.NONE : cores.get(0).out.get(column).affinity(); }

    // ---- Binding

    Select bind(Scope above) { return bind(above, null, null); }

    private Select bind(Scope above, Table work, String workName) {
        Scope outer = new Scope(above, above.db);
        outer.named = new HashMap<>();
        if (workName != null) outer.named.put(Table.low(workName), work);
        if (with != null) for (With one : with) outer.named.put(Table.low(one.name), one);
        Select out = new Select();
        out.between.addAll(between);
        for (Core core : cores) out.cores.add(bind(core, outer));
        Core first = out.cores.get(0);
        int width = first.values != null ? first.values.get(0).size() : first.out.size();
        for (Core core : out.cores) {
            int own = core.values != null ? core.values.get(0).size() : core.out.size();
            if (own != width) throw Expr.error("SELECTs to the left and right of a compound operator do not have the same number of result columns");
        }
        out.names = new String[width];
        for (int i = 0; i < width; i++) out.names[i] = first.values != null ? "column" + (i + 1) : first.scope.aliases.get(i);
        if (order != null) {
            out.order = new ArrayList<>();
            for (Order one : order) out.order.add(bind(one, out, width));
        }
        Scope none = new Scope(above, above.db);
        out.limit = limit == null ? null : limit.bind(none);
        out.offset = offset == null ? null : offset.bind(none);
        out.reachesOut = outer.reachesOut || none.reachesOut;
        return out;
    }

    private static Order bind(Order one, Select out, int width) {
        Order made = new Order();
        made.down = one.down;
        made.nulls = one.nulls;
        Expr plain = one.expr;
        String collation = null;
        if (plain instanceof Expr.Collate) {
            collation = ((Expr.Collate) plain).name;
            plain = ((Expr.Collate) plain).one;
        }
        if (plain instanceof Expr.Value && ((Expr.Value) plain).value instanceof Long) {
            made.column = (int) (long) (Long) ((Expr.Value) plain).value - 1;
            if (made.column < 0 || made.column >= width) throw Expr.error("ORDER BY term out of range - should be between 1 and " + width);
        } else if (plain instanceof Expr.Name && ((Expr.Name) plain).table == null) {
            for (int i = 0; i < width && made.column < 0; i++) if (((Expr.Name) plain).name.equalsIgnoreCase(out.names[i])) made.column = i;
        }
        Core first = out.cores.get(0);
        if (made.column >= 0) {
            Expr found = first.values != null ? plain : first.out.get(made.column);
            made.expr = collation != null ? new Expr.Collate(found, collation) : found;
        } else if (out.cores.size() > 1 || first.values != null) {
            throw Expr.error("1st ORDER BY term does not match any column in the result set");
        } else {
            first.scope.sums = first.sums;
            made.expr = one.expr.bind(first.scope);
        }
        return made;
    }

    private static Scope.Source inner(Select bound, String alias, ArrayList<String> names) {
        Scope.Source out = new Scope.Source();
        out.alias = alias;
        out.inner = bound;
        out.names = names == null ? bound.names : names.toArray(new String[0]);
        int n = out.names.length;
        if (n != bound.names.length) throw Expr.error("table " + alias + " has " + bound.names.length + " values for " + n + " columns");
        out.affinities = new int[n];
        out.collations = new String[n];
        out.types = new String[n];
        Core first = bound.cores.get(0);
        for (int i = 0; i < n && first.values == null; i++) {
            out.affinities[i] = first.out.get(i).affinity();
            out.collations[i] = first.out.get(i).collation();
        }
        return out;
    }

    private static Scope.Source source(From from, Scope outer) {
        if (from.select != null) return inner(from.select.bind(outer), from.alias, null);
        Object named = outer.named(from.table);
        String alias = from.alias != null ? from.alias : from.table;
        if (named instanceof Table) {
            ((Table) named).used = true;
            return ((Table) named).source(alias);
        }
        if (named instanceof With) {
            With with = (With) named;
            Select inner = with.select;
            Select again = with.recursive && inner.cores.size() > 1 ? recursive(with, outer) : null;
            if (again != null) return inner(again, alias, with.columns);
            // It does not see its own name, or it would never end.
            outer.named.put(Table.low(with.name), NOBODY);
            Scope.Source out = inner(inner.bind(outer), alias, with.columns);
            outer.named.put(Table.low(with.name), with);
            return out;
        }
        Table table = outer.db.table(from.table);
        if (table != null) return table.source(alias);
        Database.View view = outer.db.views.get(Table.low(from.table));
        if (view != null) return inner(view.select.bind(new Scope(null, outer.db)), alias, view.columns);
        throw Expr.error("no such table: " + from.table);
    }

    private static final Object NOBODY = new Object();

    private static Select recursive(With with, Scope outer) {
        Select first = new Select(), rest = new Select();
        first.cores.add(with.select.cores.get(0));
        rest.cores.addAll(with.select.cores.subList(1, with.select.cores.size()));
        for (int i = 1; i < rest.cores.size(); i++) rest.between.add("UNION ALL");
        Select start = first.bind(outer);
        Table work = new Table();
        work.name = with.name;
        for (int i = 0; i < start.names.length; i++) {
            Table.Column column = new Table.Column();
            column.name = with.columns == null ? start.names[i] : with.columns.get(i);
            column.affinity = start.affinity(i);
            work.columns.add(column);
        }
        Select next = rest.bind(outer, work, with.name);
        if (!work.used) return null;
        Select out = new Select();
        out.cores.addAll(start.cores);
        out.names = start.names;
        out.work = work;
        out.once = with.select.between.get(0).equals("UNION");
        out.reachesOut = start.reachesOut | next.reachesOut;
        out.next = next;
        // The rows go on coming until somebody has enough.
        out.limit = with.select.limit == null ? null : with.select.limit.bind(new Scope(outer, outer.db));
        return out;
    }

    private Select next;

    private static void split(Expr one, ArrayList<Expr> out) {
        if (one instanceof Expr.Binary && ((Expr.Binary) one).sign.equals("AND")) {
            split(((Expr.Binary) one).left, out);
            split(((Expr.Binary) one).right, out);
        } else if (one != null) {
            out.add(one);
        }
    }

    private static Core bind(Core core, Scope outer) {
        Core out = new Core();
        Scope scope = out.scope = new Scope(outer, outer.db);
        out.distinct = core.distinct;
        if (core.values != null) {
            out.values = new ArrayList<>();
            for (ArrayList<Expr> row : core.values) {
                if (row.size() != core.values.get(0).size()) throw Expr.error("all VALUES must have the same number of terms");
                out.values.add(Expr.bind(row, scope));
            }
            return out;
        }
        int n = core.from.size();
        out.left = new boolean[n];
        out.on = new ArrayList[n];
        out.tests = new ArrayList[Math.max(1, n)];
        Arrays.setAll(out.tests, i -> new ArrayList<>());
        for (int i = 0; i < n; i++) {
            From from = core.from.get(i);
            Scope.Source source = source(from, outer);
            out.left[i] = from.left;
            out.on[i] = new ArrayList<>();
            ArrayList<String> using = from.using;
            if (from.natural) {
                using = new ArrayList<>();
                for (String name : source.names) if (has(scope, name)) using.add(name);
            }
            Expr[] old = using == null ? null : new Expr[using.size()];
            for (int j = 0; old != null && j < old.length; j++) old[j] = scope.find(null, using.get(j));
            scope.sources.add(source);
            for (int j = 0; old != null && j < old.length; j++) {
                int column = Arrays.asList(low(source.names)).indexOf(Table.low(using.get(j)));
                if (old[j] == null || column < 0) throw Expr.error("cannot join using column " + using.get(j) + " - column not present in both tables");
                if (source.hidden == null) source.hidden = new boolean[source.names.length];
                source.hidden[column] = true;
                out.on[i].add(new Expr.Binary("=", old[j], new Expr.Column(0, i, column, source.affinities[column], source.collations[column], source.names[column], source.table)));
            }
        }
        for (int i = 0; i < n; i++) {
            ArrayList<Expr> parts = new ArrayList<>();
            split(core.from.get(i).on, parts);
            for (Expr one : parts) {
                Expr bound = one.bind(scope);
                // Where nothing may be missing, it does not matter when this is asked.
                if (out.left[i]) out.on[i].add(bound);
                else out.tests[Math.max(i, Math.min(bound.level(), n - 1))].add(bound);
            }
        }
        scope.aliases = new ArrayList<>();
        scope.results = new ArrayList<>();
        ArrayList<Expr> parts = new ArrayList<>();
        out.sums = new ArrayList<>();
        scope.sums = out.sums;
        ArrayList<Expr> results = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>();
        for (Result one : core.results) {
            if (!one.all) {
                Expr bound = one.expr.bind(scope);
                results.add(bound);
                names.add(one.alias != null ? one.alias : bound instanceof Expr.Column ? ((Expr.Column) bound).name : bound instanceof Expr.RowId ? ((Expr.RowId) bound).name(one.text) : one.text);
                continue;
            }
            boolean any = false;
            for (int i = 0; i < n; i++) {
                Scope.Source source = scope.sources.get(i);
                if (one.star != null && !one.star.equalsIgnoreCase(source.alias)) continue;
                any = true;
                for (int j = 0; j < source.names.length; j++) {
                    if (one.star == null && source.hidden != null && source.hidden[j]) continue;
                    results.add(new Expr.Column(0, i, j, source.affinities[j], source.collations[j], source.names[j], source.table));
                    names.add(source.names[j]);
                }
            }
            if (!any) throw Expr.error(one.star == null ? "no tables specified" : "no such table: " + one.star);
        }
        out.out = results;
        scope.aliases = names;
        scope.results = results;
        scope.sums = null;
        split(core.where, parts);
        for (Expr one : parts) {
            Expr bound = one.bind(scope);
            out.tests[Math.max(0, Math.min(bound.level(), n - 1))].add(bound);
        }
        if (core.group != null) {
            out.group = new ArrayList<>();
            for (Expr one : core.group) {
                boolean place = one instanceof Expr.Value && ((Expr.Value) one).value instanceof Long;
                out.group.add(place ? results.get((int) (long) (Long) ((Expr.Value) one).value - 1) : one.bind(scope));
            }
        }
        scope.sums = out.sums;
        out.having = core.having == null ? null : core.having.bind(scope);
        ways(out, n);
        return out;
    }

    private static boolean has(Scope scope, String name) {
        for (Scope.Source one : scope.sources) if (Arrays.asList(low(one.names)).contains(Table.low(name))) return true;
        return false;
    }

    private static String[] low(String[] names) {
        String[] out = new String[names.length];
        for (int i = 0; i < out.length; i++) out[i] = Table.low(names[i]);
        return out;
    }

    /** Looks for conditions by which the rows of a source can be found without going through all. */
    private static void ways(Core core, int n) {
        core.column = new Expr.Column[n];
        core.value = new Expr[n];
        core.byId = new boolean[n];
        for (int i = 0; i < n; i++) {
            ArrayList<Expr> all = new ArrayList<>(core.on[i]);
            if (!core.left[i]) all.addAll(core.tests[i]);
            for (Expr one : all) {
                if (!(one instanceof Expr.Binary) || !((Expr.Binary) one).sign.equals("=") || core.byId[i]) continue;
                Expr.Binary equal = (Expr.Binary) one;
                if (!way(core, i, equal.left, equal.right)) way(core, i, equal.right, equal.left);
            }
        }
    }

    private static boolean way(Core core, int i, Expr column, Expr value) {
        if (value.level() >= i) return false;
        if (column instanceof Expr.RowId && ((Expr.RowId) column).depth == 0 && ((Expr.RowId) column).source == i) {
            core.byId[i] = true;
            core.value[i] = value;
            return true;
        }
        if (!(column instanceof Expr.Column)) return false;
        Expr.Column own = (Expr.Column) column;
        if (own.depth != 0 || own.source != i) return false;
        if (own.table != null && own.table.id == own.column) {
            core.byId[i] = true;
            core.value[i] = value;
            return true;
        }
        int other = value.affinity();
        if (!Expr.numeric(own.affinity) && (Expr.numeric(other) || own.affinity == Values.NONE && other == Values.TEXT) || own.affinity == Values.TEXT && other == Values.BLOB) return false;
        if (own.collation == null && value.collation() != null || "LOCALIZED".equals(own.collation) || "UNICODE".equals(own.collation)) return false;
        core.column[i] = own;
        core.value[i] = value;
        return true;
    }

    // ---- Running

    private static final class Found {
        Object[] row, keys;
    }

    private final class Run {
        final Core core;
        final Env env;
        final ArrayList<Found> out;
        final int enough;
        final Object[][][] rows;
        final long[][] ids;
        final int[] sizes;
        final HashMap<Object, int[]>[] maps;
        final HashSet<Object> seen;
        LinkedHashMap<Object, Group> groups;
        boolean full;

        Run(Core core, Env above, Database db, Object[] binds, ArrayList<Found> out, int enough) {
            this.core = core;
            int n = core.scope.sources.size();
            // The scope in between has no rows, but it counts.
            env = new Env(new Env(above, db, binds, 0), db, binds, n);
            this.out = out;
            this.enough = enough;
            rows = new Object[n][][];
            ids = new long[n][];
            sizes = new int[n];
            maps = new HashMap[n];
            seen = core.distinct ? new HashSet<>() : null;
            for (int i = 0; i < n; i++) {
                Scope.Source source = core.scope.sources.get(i);
                if (source.table != null) {
                    rows[i] = source.table.rows;
                    ids[i] = source.table.ids;
                    sizes[i] = source.table.size;
                } else {
                    ArrayList<Object[]> all = source.inner.run(env.above, db, binds);
                    rows[i] = all.toArray(new Object[0][]);
                    sizes[i] = all.size();
                }
            }
            if (core.group != null || !core.sums.isEmpty()) groups = new LinkedHashMap<>();
        }

        void go() {
            if (core.scope.sources.isEmpty()) {
                if (all(core.tests[0])) emit();
            } else {
                loop(0);
            }
            if (groups == null) return;
            if (groups.isEmpty() && core.group == null) groups.put("", new Group(null, null));
            for (Group one : groups.values()) {
                env.rows = one.rows == null ? new Object[env.ids.length][] : one.rows;
                env.ids = one.ids == null ? new long[env.ids.length] : one.ids;
                env.sums = new Object[core.sums.size()];
                for (int i = 0; i < env.sums.length; i++) env.sums[i] = one.states[i].get();
                if (core.having == null || Boolean.TRUE.equals(Values.truth(core.having.get(env)))) add();
                if (full) return;
            }
        }

        private final class Group {
            Object[][] rows;
            long[] ids;
            final Expr.Sum.State[] states = new Expr.Sum.State[core.sums.size()];

            Group(Object[][] rows, long[] ids) {
                this.rows = rows;
                this.ids = ids;
                for (int i = 0; i < states.length; i++) states[i] = core.sums.get(i).new State();
            }
        }

        private boolean all(ArrayList<Expr> tests) {
            for (int i = 0; i < tests.size(); i++) if (!Boolean.TRUE.equals(Values.truth(tests.get(i).get(env)))) return false;
            return true;
        }

        private void loop(int i) {
            boolean any = false;
            int[] places = null;
            int from = 0, to = sizes[i];
            Table table = core.scope.sources.get(i).table;
            if (core.byId[i]) {
                Object value = Values.apply(Values.INTEGER, core.value[i].get(env));
                int at = value instanceof Long ? table.find((Long) value) : -1;
                from = at < 0 ? 0 : at;
                to = at < 0 ? 0 : at + 1;
            } else if (core.column[i] != null) {
                Expr.Column column = core.column[i];
                Object key = Values.key(Values.apply(Expr.numeric(column.affinity) ? Values.NUMERIC : column.affinity, core.value[i].get(env)), column.collation);
                if (key == null) {
                    to = 0;
                } else if (table != null) {
                    places = table.places(column.column, column.collation, key, i > 0);
                } else if (i > 0) {
                    if (maps[i] == null) maps[i] = Table.group(rows[i], sizes[i], column.column, column.collation);
                    places = maps[i].get(key);
                    if (places == null) places = Table.NOTHING;
                }
                if (places != null) {
                    from = 1;
                    to = places[0] + 1;
                }
            }
            for (int j = from; j < to && !full; j++) {
                int at = places == null ? j : places[j];
                env.rows[i] = rows[i][at];
                env.ids[i] = ids[i] == null ? at : ids[i][at];
                if (!all(core.on[i])) continue;
                any = true;
                if (!core.tests[i].isEmpty() && !all(core.tests[i])) continue;
                if (i + 1 < rows.length) loop(i + 1);
                else emit();
            }
            if (any || !core.left[i] || full) return;
            env.rows[i] = null;
            if (!all(core.tests[i])) return;
            if (i + 1 < rows.length) loop(i + 1);
            else emit();
        }

        private void emit() {
            if (groups == null) {
                add();
                return;
            }
            Object key = "";
            if (core.group != null) {
                Object[] parts = new Object[core.group.size()];
                for (int i = 0; i < parts.length; i++) parts[i] = Values.key(core.group.get(i).get(env), core.group.get(i).collation());
                key = Arrays.asList(parts);
            }
            Group group = groups.get(key);
            if (group == null) groups.put(key, group = new Group(env.rows.clone(), env.ids.clone()));
            boolean best = false;
            for (Expr.Sum.State one : group.states) best |= one.add(env);
            if (!best) return;
            // Plain columns beside min() or max() come from the row that has it.
            group.rows = env.rows.clone();
            group.ids = env.ids.clone();
        }

        private void add() {
            Found found = new Found();
            found.row = new Object[core.out.size()];
            for (int i = 0; i < found.row.length; i++) found.row[i] = core.out.get(i).get(env);
            if (seen != null && !seen.add(rowKey(found.row, core))) return;
            if (order != null && cores.size() == 1) {
                found.keys = new Object[order.size()];
                for (int i = 0; i < found.keys.length; i++) found.keys[i] = order.get(i).column >= 0 ? found.row[order.get(i).column] : order.get(i).expr.get(env);
            }
            out.add(found);
            full = out.size() >= enough;
        }
    }

    private static Object rowKey(Object[] row, Core core) {
        Object[] out = new Object[row.length];
        for (int i = 0; i < out.length; i++) out[i] = Values.key(row[i], core.values != null ? null : core.out.get(i).collation());
        return Arrays.asList(out);
    }

    private ArrayList<Found> run(Core core, Env above, Database db, Object[] binds, int enough) {
        ArrayList<Found> out = new ArrayList<>();
        if (core.values == null) {
            new Run(core, above, db, binds, out, enough).go();
            return out;
        }
        Env env = new Env(new Env(above, db, binds, 0), db, binds, 0);
        for (ArrayList<Expr> row : core.values) {
            Found found = new Found();
            found.row = new Object[row.size()];
            for (int i = 0; i < found.row.length; i++) found.row[i] = row.get(i).get(env);
            out.add(found);
        }
        return out;
    }

    ArrayList<Object[]> run(Env above, Database db, Object[] binds) {
        Env plain = new Env(above, db, binds, 0);
        long most = limit == null ? -1 : whole(limit.get(plain)), skip = offset == null ? 0 : Math.max(0, whole(offset.get(plain)));
        if (next != null) return repeat(above, db, binds, most);
        int enough = most < 0 || order != null || cores.size() > 1 ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, most + skip);
        ArrayList<Found> all = enough == 0 ? new ArrayList<>() : run(cores.get(0), above, db, binds, enough);
        for (int i = 1; i < cores.size(); i++) all = join(all, run(cores.get(i), above, db, binds, Integer.MAX_VALUE), between.get(i - 1));
        if (order != null) sort(all);
        ArrayList<Object[]> out = new ArrayList<>();
        long end = most < 0 ? all.size() : Math.min(all.size(), skip + most);
        for (long i = skip; i < end; i++) out.add(all.get((int) i).row);
        return out;
    }

    private static long whole(Object value) { return value == null ? -1 : Values.number(value).longValue(); }

    private ArrayList<Found> join(ArrayList<Found> a, ArrayList<Found> b, String how) {
        ArrayList<Found> out = new ArrayList<>();
        if (how.equals("UNION ALL")) {
            a.addAll(b);
            return a;
        }
        Core first = cores.get(0);
        HashSet<Object> seen = new HashSet<>(), other = new HashSet<>();
        if (!how.equals("UNION")) for (Found one : b) other.add(rowKey(one.row, first));
        else a.addAll(b);
        for (Found one : a) {
            Object key = rowKey(one.row, first);
            if (how.equals("INTERSECT") && !other.contains(key) || how.equals("EXCEPT") && other.contains(key)) continue;
            if (seen.add(key)) out.add(one);
        }
        return out;
    }

    private void sort(ArrayList<Found> all) {
        int n = order.size();
        String[] collations = new String[n];
        for (int i = 0; i < n; i++) collations[i] = order.get(i).expr.collation();
        if (cores.size() > 1 || cores.get(0).values != null) {
            for (Found one : all) {
                one.keys = new Object[n];
                for (int i = 0; i < n; i++) one.keys[i] = one.row[order.get(i).column];
            }
        }
        all.sort((a, b) -> {
            for (int i = 0; i < n; i++) {
                Order one = order.get(i);
                Object x = a.keys[i], y = b.keys[i];
                if (one.nulls >= 0 && (x == null) != (y == null)) return (x == null) == (one.nulls == 0) ? -1 : 1;
                int out = Values.compare(x, y, collations[i]);
                if (out != 0) return one.down ? -out : out;
            }
            return 0;
        });
    }

    private ArrayList<Object[]> repeat(Env above, Database db, Object[] binds, long most) {
        ArrayList<Object[]> out = new ArrayList<>(), now = new ArrayList<>();
        HashSet<Object> seen = new HashSet<>();
        for (Found one : run(cores.get(0), above, db, binds, Integer.MAX_VALUE)) if (!once || seen.add(rowKey(one.row, cores.get(0)))) now.add(one.row);
        while (!now.isEmpty() && (most < 0 || out.size() < most)) {
            out.addAll(now);
            work.rows = now.toArray(new Object[0][]);
            work.size = now.size();
            work.ids = new long[work.size];
            work.version++;
            ArrayList<Object[]> more = new ArrayList<>();
            for (Object[] row : next.run(above, db, binds)) if (!once || seen.add(rowKey(row, cores.get(0)))) more.add(row);
            now = more;
        }
        return most >= 0 && out.size() > most ? new ArrayList<>(out.subList(0, (int) most)) : out;
    }
}
