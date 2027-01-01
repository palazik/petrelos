// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.util.ArrayList;
import java.util.HashSet;

/** One part of a statement that has a value. `bind` finds out what its names mean. */
abstract class Expr {
    abstract Object get(Env env);
    Expr bind(Scope scope) { return this; }
    int affinity() { return Values.NONE; }
    String collation() { return null; }
    /** The last of the sources here that it looks at, -1 for none. */
    int level() { return -1; }

    static SQLiteException error(String text) { return new SQLiteException(text + " (code 1 SQLITE_ERROR)"); }

    static ArrayList<Expr> bind(ArrayList<Expr> all, Scope scope) {
        if (all == null) return null;
        ArrayList<Expr> out = new ArrayList<>();
        for (Expr one : all) out.add(one.bind(scope));
        return out;
    }

    static int level(ArrayList<Expr> all) {
        int out = -1;
        if (all != null) for (Expr one : all) out = Math.max(out, one.level());
        return out;
    }

    static final class Value extends Expr {
        final Object value;

        Value(Object value) {
            this.value = value;
        }

        Object get(Env env) { return value; }
    }

    static final class Bind extends Expr {
        final int index;

        Bind(int index) {
            this.index = index;
        }

        Object get(Env env) { return index < env.binds.length ? env.binds[index] : null; }
    }

    static final class Name extends Expr {
        final String table, name;
        final boolean quoted;

        Name(String table, String name, boolean quoted) {
            this.table = table;
            this.name = name;
            this.quoted = quoted;
        }

        Object get(Env env) { throw new IllegalStateException(name); }

        Expr bind(Scope scope) {
            Expr found = scope.find(table, name);
            if (found != null) return found;
            // "text" is a text where there is no such column.
            if (quoted && table == null) return new Value(name);
            if (table == null && name.equalsIgnoreCase("true")) return new Value(Values.ONE);
            if (table == null && name.equalsIgnoreCase("false")) return new Value(Values.ZERO);
            throw error("no such column: " + (table == null ? "" : table + ".") + name);
        }
    }

    static final class Column extends Expr {
        final int depth, source, column, affinity;
        final String collation, name;
        final Table table;

        Column(int depth, int source, int column, int affinity, String collation, String name, Table table) {
            this.depth = depth;
            this.source = source;
            this.column = column;
            this.affinity = affinity;
            this.collation = collation;
            this.name = name;
            this.table = table;
        }

        Object get(Env env) {
            for (int i = depth; i > 0; i--) env = env.above;
            Object[] row = env.rows[source];
            return row == null ? null : row[column];
        }

        int affinity() { return affinity; }
        String collation() { return collation; }
        int level() { return depth == 0 ? source : -1; }
    }

    static final class RowId extends Expr {
        final int depth, source;
        final Table table;

        RowId(int depth, int source, Table table) {
            this.depth = depth;
            this.source = source;
            this.table = table;
        }

        Object get(Env env) {
            for (int i = depth; i > 0; i--) env = env.above;
            return env.rows[source] == null ? null : (Object) env.ids[source];
        }

        String name(String text) { return table.id < 0 ? text : table.columns.get(table.id).name; }
        int affinity() { return Values.INTEGER; }
        int level() { return depth == 0 ? source : -1; }
    }

    static final class Unary extends Expr {
        final String sign;
        final Expr one;

        Unary(String sign, Expr one) {
            this.sign = sign;
            this.one = one;
        }

        Expr bind(Scope scope) { return new Unary(sign, one.bind(scope)); }
        int level() { return one.level(); }
        int affinity() { return sign.equals("+") ? Values.NONE : super.affinity(); }

        Object get(Env env) {
            Object value = one.get(env);
            if (sign.equals("ISNULL")) return Values.truth(value == null);
            if (sign.equals("NOTNULL")) return Values.truth(value != null);
            if (value == null || sign.equals("+")) return value;
            if (sign.equals("NOT")) return Values.truth(!Values.truth(value));
            Number number = Values.number(value);
            if (sign.equals("~")) return ~number.longValue();
            return number instanceof Long && number.longValue() != Long.MIN_VALUE ? (Object) (-number.longValue()) : (Object) (-number.doubleValue());
        }
    }

    static final class Collate extends Expr {
        final Expr one;
        final String name;

        Collate(Expr one, String name) {
            this.one = one;
            this.name = name.toUpperCase(java.util.Locale.ROOT);
        }

        Expr bind(Scope scope) { return new Collate(one.bind(scope), name); }
        Object get(Env env) { return one.get(env); }
        int affinity() { return one.affinity(); }
        String collation() { return name; }
        int level() { return one.level(); }
    }

    static final class Cast extends Expr {
        final Expr one;
        final int to;

        Cast(Expr one, String type) {
            this.one = one;
            to = Values.affinity(type);
        }

        private Cast(Expr one, int to) {
            this.one = one;
            this.to = to;
        }

        Expr bind(Scope scope) { return new Cast(one.bind(scope), to); }
        int affinity() { return to; }
        int level() { return one.level(); }

        Object get(Env env) {
            Object value = one.get(env);
            if (value == null) return null;
            switch (to) {
                case Values.BLOB: return Values.blob(value);
                case Values.TEXT: return Values.text(value);
                case Values.INTEGER: return Values.number(value).longValue();
                case Values.REAL: return Values.number(value).doubleValue();
                default: return Values.apply(Values.NUMERIC, Values.number(value));
            }
        }
    }

    static boolean numeric(int affinity) { return affinity >= Values.NUMERIC; }

    /** Two values as they are before they are compared. */
    static int compare(Object a, int left, Object b, int right, String collation) {
        if (numeric(left) && !numeric(right)) b = Values.apply(Values.NUMERIC, b);
        else if (numeric(right) && !numeric(left)) a = Values.apply(Values.NUMERIC, a);
        else if (left == Values.TEXT && right == Values.NONE) b = Values.apply(Values.TEXT, b);
        else if (right == Values.TEXT && left == Values.NONE) a = Values.apply(Values.TEXT, a);
        return Values.compare(a, b, collation);
    }

    static final class Binary extends Expr {
        final String sign;
        final int kind;
        final Expr left, right;
        private final String collation;
        private final int level;

        private static final String[] SIGNS = {"=", "<>", "<", "<=", ">", ">=", "IS", "IS NOT", "AND", "OR", "+", "-", "*", "/", "%", "||", "&", "|", "<<", ">>"};

        Binary(String sign, Expr left, Expr right) {
            if (sign.equals("==")) sign = "=";
            if (sign.equals("!=")) sign = "<>";
            this.sign = sign;
            kind = java.util.Arrays.asList(SIGNS).indexOf(sign);
            this.left = left;
            this.right = right;
            collation = left.collation() != null ? left.collation() : right.collation();
            level = Math.max(left.level(), right.level());
        }

        Expr bind(Scope scope) { return new Binary(sign, left.bind(scope), right.bind(scope)); }
        int level() { return level; }

        Object get(Env env) {
            Object a = left.get(env);
            if (kind == 8 || kind == 9) {
                boolean stop = kind == 9;
                Boolean x = Values.truth(a);
                if (x != null && x == stop) return Values.truth(stop);
                Boolean y = Values.truth(right.get(env));
                if (y != null && y == stop) return Values.truth(stop);
                return x == null || y == null ? null : Values.truth(!stop);
            }
            Object b = right.get(env);
            if (kind == 6 || kind == 7) return Values.truth((compare(a, left.affinity(), b, right.affinity(), collation) == 0) == (kind == 6));
            if (a == null || b == null) return null;
            if (kind < 6) {
                int order = compare(a, left.affinity(), b, right.affinity(), collation);
                return Values.truth(kind == 0 ? order == 0 : kind == 1 ? order != 0 : kind == 2 ? order < 0 : kind == 3 ? order <= 0 : kind == 4 ? order > 0 : order >= 0);
            }
            if (kind == 15) return Values.text(a) + Values.text(b);
            Number x = Values.number(a), y = Values.number(b);
            if (kind >= 16) {
                long i = x.longValue(), j = y.longValue();
                if (kind == 16) return i & j;
                if (kind == 17) return i | j;
                if (kind == 19) j = -j;
                return j >= 64 ? 0L : j <= -64 ? i < 0 ? -1L : 0L : j >= 0 ? i << j : i >> -j;
            }
            if (kind == 14) {
                long j = y.longValue();
                if (j == 0) return null;
                long rest = j == -1 ? 0 : x.longValue() % j;
                return x instanceof Double || y instanceof Double ? (Object) (double) rest : (Object) rest;
            }
            if (x instanceof Long && y instanceof Long) {
                long i = (Long) x, j = (Long) y;
                try {
                    switch (kind) {
                        case 10: return Math.addExact(i, j);
                        case 11: return Math.subtractExact(i, j);
                        case 12: return Math.multiplyExact(i, j);
                        default:
                            if (j == 0) return null;
                            if (i != Long.MIN_VALUE || j != -1) return i / j;
                    }
                } catch (ArithmeticException e) {
                    // Then it goes on as a broken number.
                }
            }
            double i = x.doubleValue(), j = y.doubleValue();
            if (kind == 13 && j == 0) return null;
            double out = kind == 10 ? i + j : kind == 11 ? i - j : kind == 12 ? i * j : i / j;
            return Double.isNaN(out) ? null : (Object) out;
        }
    }

    static final class Like extends Expr {
        final Expr text, pattern, escape;
        final boolean not, glob;

        Like(Expr text, Expr pattern, Expr escape, boolean not, boolean glob) {
            this.text = text;
            this.pattern = pattern;
            this.escape = escape;
            this.not = not;
            this.glob = glob;
        }

        Expr bind(Scope scope) { return new Like(text.bind(scope), pattern.bind(scope), escape == null ? null : escape.bind(scope), not, glob); }
        int level() { return Math.max(text.level(), pattern.level()); }

        Object get(Env env) {
            String own = Values.text(text.get(env)), wanted = Values.text(pattern.get(env)), sign = escape == null ? null : Values.text(escape.get(env));
            if (own == null || wanted == null) return null;
            boolean fits = glob ? Values.glob(wanted, 0, own, 0) : Values.like(wanted, own, sign == null || sign.isEmpty() ? -1 : Character.toLowerCase(sign.charAt(0)));
            return Values.truth(fits != not);
        }
    }

    /** Full text search: all words, in any order. */
    static final class Match extends Expr {
        final Expr name, pattern;
        private int source = -1, depth, column = -1;

        Match(Expr name, Expr pattern) {
            this.name = name;
            this.pattern = pattern;
        }

        Expr bind(Scope scope) {
            Match out = new Match(name, pattern.bind(scope));
            String wanted = name instanceof Name ? ((Name) name).name : "";
            for (Scope one = scope; one != null; one = one.above, out.depth++) {
                for (int i = 0; i < one.sources.size(); i++) {
                    Table table = one.sources.get(i).table;
                    if (table == null || !table.search) continue;
                    boolean all = wanted.equalsIgnoreCase(table.name) || wanted.equalsIgnoreCase(one.sources.get(i).alias);
                    if (!all && table.column(wanted) < 0) continue;
                    out.source = i;
                    out.column = all ? -1 : table.column(wanted);
                    if (one != scope) for (Scope over = scope; over != one; over = over.above) over.reachesOut = true;
                    return out;
                }
            }
            throw error("unable to use function MATCH in the requested context");
        }

        int level() { return depth == 0 ? Math.max(source, pattern.level()) : pattern.level(); }

        Object get(Env env) {
            String wanted = Values.text(pattern.get(env));
            Env at = env;
            for (int i = depth; i > 0; i--) at = at.above;
            Object[] row = at.rows[source];
            return row == null || wanted == null ? null : Values.truth(Words.fit(wanted, row, column, this, env));
        }
    }

    static final class Between extends Expr {
        final Expr one, low, high;
        final boolean not;

        Between(Expr one, Expr low, Expr high, boolean not) {
            this.one = one;
            this.low = low;
            this.high = high;
            this.not = not;
        }

        Expr bind(Scope scope) { return new Between(one.bind(scope), low.bind(scope), high.bind(scope), not); }
        int level() { return Math.max(one.level(), Math.max(low.level(), high.level())); }

        Object get(Env env) {
            Object value = one.get(env), from = low.get(env), to = high.get(env);
            if (value == null) return null;
            boolean above = from != null && compare(value, one.affinity(), from, low.affinity(), one.collation()) >= 0;
            boolean below = to != null && compare(value, one.affinity(), to, high.affinity(), one.collation()) <= 0;
            if (from != null && !above || to != null && !below) return Values.truth(not);
            return from == null || to == null ? null : Values.truth(!not);
        }
    }

    static final class In extends Expr {
        final Expr one;
        final ArrayList<Expr> list;
        final Select select;
        final String table;
        final boolean not;

        In(Expr one, ArrayList<Expr> list, Select select, String table, boolean not) {
            this.one = one;
            this.list = list;
            this.select = select;
            this.table = table;
            this.not = not;
        }

        Expr bind(Scope scope) {
            Select inner = select != null ? select : table == null ? null : Select.all(table);
            Expr left = one.bind(scope);
            inner = inner == null ? null : Inner.one(inner.bind(scope));
            return new In(left, Expr.bind(list, scope), inner, null, not);
        }

        int level() { return select != null && select.reachesOut ? Integer.MAX_VALUE : Math.max(one.level(), level(list)); }

        Object get(Env env) {
            Object value = one.get(env);
            if (select != null) {
                ArrayList<Object[]> rows = Inner.rows(select, env);
                if (rows.isEmpty()) return Values.truth(not);
                if (value == null) return null;
                // The values are the same for each row, so they are looked up and not gone through.
                Object known = select.reachesOut || env.kept == null ? null : env.kept.get(this);
                if (known == null) {
                    HashSet<Object> keys = new HashSet<>();
                    for (Object[] row : rows) keys.add(Values.key(ready(row[0]), one.collation()));
                    known = keys;
                    if (!select.reachesOut) keep(env, this, keys);
                }
                if (((HashSet<?>) known).contains(Values.key(ready(value), one.collation()))) return Values.truth(!not);
                return ((HashSet<?>) known).contains(null) ? null : Values.truth(not);
            }
            if (list.isEmpty()) return Values.truth(not);
            if (value == null) return null;
            boolean empty = false;
            for (Expr each : list) {
                Object other = each.get(env);
                if (other == null) empty = true;
                else if (compare(value, one.affinity(), other, Values.NONE, one.collation()) == 0) return Values.truth(!not);
            }
            return empty ? null : Values.truth(not);
        }

        /** As both sides are before they are compared. */
        private Object ready(Object value) {
            int left = one.affinity(), right = select.affinity(0);
            return Values.apply(numeric(left) || numeric(right) ? Values.NUMERIC : left == Values.TEXT && right >= Values.NONE || right == Values.TEXT && left == Values.NONE ? Values.TEXT : Values.NONE, value);
        }
    }

    static void keep(Env env, Object key, Object value) {
        if (env.kept == null) env.kept = new java.util.IdentityHashMap<>();
        env.kept.put(key, value);
    }

    /** A select inside an expression: its first value, or whether there are rows at all. */
    static final class Inner extends Expr {
        final Select select;
        final boolean exists;

        Inner(Select select, boolean exists) {
            this.select = select;
            this.exists = exists;
        }

        static Select one(Select bound) {
            if (bound.names.length != 1) throw error("sub-select returns " + bound.names.length + " columns - expected 1");
            return bound;
        }

        static ArrayList<Object[]> rows(Select select, Env env) {
            if (select.reachesOut) return select.run(env, env.db, env.binds);
            Object known = env.kept == null ? null : env.kept.get(select);
            if (known == null) keep(env, select, known = select.run(env, env.db, env.binds));
            return (ArrayList<Object[]>) known;
        }

        Expr bind(Scope scope) {
            Select bound = select.bind(scope);
            return new Inner(exists ? bound : one(bound), exists);
        }
        int level() { return select.reachesOut ? Integer.MAX_VALUE : -1; }
        int affinity() { return exists ? Values.NONE : select.affinity(0); }

        Object get(Env env) {
            ArrayList<Object[]> rows = rows(select, env);
            return exists ? Values.truth(!rows.isEmpty()) : rows.isEmpty() ? null : rows.get(0)[0];
        }
    }

    static final class Case extends Expr {
        final Expr one, otherwise;
        final ArrayList<Expr> when, then;

        Case(Expr one, ArrayList<Expr> when, ArrayList<Expr> then, Expr otherwise) {
            this.one = one;
            this.when = when;
            this.then = then;
            this.otherwise = otherwise;
        }

        Expr bind(Scope scope) { return new Case(one == null ? null : one.bind(scope), bind(when, scope), bind(then, scope), otherwise == null ? null : otherwise.bind(scope)); }
        int level() { return Math.max(Math.max(one == null ? -1 : one.level(), otherwise == null ? -1 : otherwise.level()), Math.max(level(when), level(then))); }

        Object get(Env env) {
            Object value = one == null ? null : one.get(env);
            for (int i = 0; i < when.size(); i++) {
                Object test = when.get(i).get(env);
                boolean fits = one == null ? Boolean.TRUE.equals(Values.truth(test)) : value != null && test != null && compare(value, one.affinity(), test, when.get(i).affinity(), one.collation()) == 0;
                if (fits) return then.get(i).get(env);
            }
            return otherwise == null ? null : otherwise.get(env);
        }
    }

    static final class Call extends Expr {
        final String name;
        final ArrayList<Expr> args;
        final boolean distinct, star;
        final Expr filter;

        Call(String name, ArrayList<Expr> args, boolean distinct, boolean star, Expr filter) {
            this.name = name;
            this.args = args;
            this.distinct = distinct;
            this.star = star;
            this.filter = filter;
        }

        private boolean sums() {
            switch (name) {
                case "count": case "sum": case "total": case "avg": case "group_concat": return true;
                case "min": case "max": return args.size() == 1;
            }
            return false;
        }

        Expr bind(Scope scope) {
            if (!sums()) {
                Functions.check(name, args.size());
                return new Call(name, bind(args, scope), false, false, null);
            }
            Scope owner = scope;
            if (owner.sums == null) throw error("misuse of aggregate: " + name + "()");
            ArrayList<Sum> all = owner.sums;
            // What is inside a sum is worked out for each row, where there are no sums yet.
            owner.sums = null;
            Sum out = new Sum(name, bind(args, scope), distinct, star, filter == null ? null : filter.bind(scope), all.size());
            owner.sums = all;
            all.add(out);
            return out;
        }

        int level() { return name.equals("random") || name.equals("randomblob") ? Integer.MAX_VALUE : Expr.level(args); }
        Object get(Env env) { return Functions.call(name, args, env); }
    }

    /** A value of a whole group. */
    static final class Sum extends Expr {
        final String name;
        final ArrayList<Expr> args;
        final boolean distinct, star;
        final Expr filter;
        final int index;

        Sum(String name, ArrayList<Expr> args, boolean distinct, boolean star, Expr filter, int index) {
            this.name = name;
            this.args = args;
            this.distinct = distinct;
            this.star = star;
            this.filter = filter;
            this.index = index;
        }

        Object get(Env env) { return env.sums == null ? null : env.sums[index]; }
        int level() { return Integer.MAX_VALUE; }
        int affinity() { return name.equals("min") || name.equals("max") ? args.get(0).affinity() : Values.NONE; }

        /** What has come together so far. */
        final class State {
            long count;
            double real;
            long whole;
            boolean broken;
            Object best;
            StringBuilder text;
            HashSet<Object> seen;

            /** True if this row is now the one that gives the least or the greatest. */
            boolean add(Env env) {
                if (filter != null && !Boolean.TRUE.equals(Values.truth(filter.get(env)))) return false;
                if (star || args.isEmpty()) {
                    count++;
                    return false;
                }
                Object value = args.get(0).get(env);
                if (value == null) return false;
                if (distinct) {
                    if (seen == null) seen = new HashSet<>();
                    if (!seen.add(Values.key(value, args.get(0).collation()))) return false;
                }
                count++;
                if (name.equals("min") || name.equals("max")) {
                    int order = best == null ? 0 : Values.compare(value, best, args.get(0).collation());
                    if (best != null && (name.equals("min") ? order >= 0 : order <= 0)) return false;
                    best = value;
                    return true;
                }
                if (name.equals("group_concat")) {
                    if (text == null) text = new StringBuilder();
                    else text.append(args.size() > 1 ? Values.text(args.get(1).get(env)) : ",");
                    text.append(Values.text(value));
                } else if (!name.equals("count")) {
                    Number number = Values.number(value);
                    if (number instanceof Double || !(Values.apply(Values.NUMERIC, value) instanceof Long)) broken = true;
                    else whole += number.longValue();
                    real += number.doubleValue();
                }
                return false;
            }

            Object get() {
                switch (name) {
                    case "count": return count;
                    case "total": return real;
                    case "avg": return count == 0 ? null : (Object) (real / count);
                    case "sum": return count == 0 ? null : broken ? (Object) real : (Object) whole;
                    case "group_concat": return text == null ? null : text.toString();
                    default: return best;
                }
            }
        }
    }
}
