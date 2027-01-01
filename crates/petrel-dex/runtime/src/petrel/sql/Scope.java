// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.util.ArrayList;

/** The names that a part of a statement can use. */
final class Scope {
    static final class Source {
        String alias;
        String[] names, collations, types;
        int[] affinities;
        /** Columns that `*` leaves out, because `USING` has them already. */
        boolean[] hidden;
        Table table;
        Select inner;
    }

    final Scope above;
    final Database db;
    /** What `WITH` has given names to. */
    java.util.HashMap<String, Object> named;
    final ArrayList<Source> sources = new ArrayList<>();
    /** Sums that the select has to work out, or null where there may be none. */
    ArrayList<Expr.Sum> sums;
    /** Names for results, which `ORDER BY` and others may use. */
    ArrayList<String> aliases;
    ArrayList<Expr> results;
    /** Whether something below has looked at names from above this one. */
    boolean reachesOut;

    Scope(Scope above, Database db) {
        this.above = above;
        this.db = db;
    }

    Object named(String name) {
        for (Scope one = this; one != null; one = one.above) {
            Object found = one.named == null ? null : one.named.get(name.toLowerCase(java.util.Locale.ROOT));
            if (found != null) return found;
        }
        return null;
    }

    private static final String[] ROWID = {"rowid", "_rowid_", "oid"};

    static boolean isId(String name) {
        for (String one : ROWID) if (one.equalsIgnoreCase(name)) return true;
        return false;
    }

    private Expr here(String table, String name, int depth) {
        Expr found = null;
        for (int i = 0; i < sources.size(); i++) {
            Source one = sources.get(i);
            if (table != null && !table.equalsIgnoreCase(one.alias)) continue;
            for (int j = 0; j < one.names.length; j++) {
                if (!one.names[j].equalsIgnoreCase(name) || one.hidden != null && one.hidden[j] && table == null) continue;
                if (found != null) throw new SQLiteException("ambiguous column name: " + name + " (code 1 SQLITE_ERROR)");
                found = new Expr.Column(depth, i, j, one.affinities[j], one.collations[j], one.names[j], one.table);
                break;
            }
        }
        for (int i = 0; i < sources.size() && found == null; i++) {
            Source one = sources.get(i);
            if (one.table == null || table != null && !table.equalsIgnoreCase(one.alias)) continue;
            if (isId(name) || one.table.search && name.equalsIgnoreCase("docid")) return new Expr.RowId(depth, i, one.table);
        }
        return found;
    }

    Expr find(String table, String name) {
        int depth = 0;
        for (Scope one = this; one != null; one = one.above, depth++) {
            Expr found = one.here(table, name, depth);
            if (found == null && table == null && one.aliases != null) {
                for (int i = 0; i < one.aliases.size(); i++) if (name.equalsIgnoreCase(one.aliases.get(i)) && depth == 0) return one.results.get(i);
            }
            if (found == null) continue;
            for (Scope over = this; over != one; over = over.above) over.reachesOut = true;
            return found;
        }
        return null;
    }
}
