// SPDX-License-Identifier: GPL-3.0-or-later
package petrel.sql;

import android.database.sqlite.SQLiteException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;

/** Makes a statement out of its text. */
final class Parser {
    /** What CREATE TABLE says. */
    static final class Create extends Statement {
        Table table;
        boolean ifNot;
        Select select;
        /** Where each column and the closing bracket stand in the text. */
        final ArrayList<int[]> places = new ArrayList<>();
        int end;

        void run(Database.Job job) { job.db.create(this, job); }
    }

    private final String sql;
    private final ArrayList<Lexer.Token> all;
    private int at;
    private Lexer.Token now;
    final ArrayList<String> binds = new ArrayList<>();

    Parser(String sql) {
        this.sql = sql;
        all = Lexer.cut(sql);
        now = all.get(0);
    }

    // ---- Words

    private SQLiteException wrong() {
        return new SQLiteException((now.kind == Lexer.END ? "incomplete input" : "near \"" + sql.substring(now.from, now.to) + "\": syntax error") + " (code 1 SQLITE_ERROR): , while compiling: " + sql);
    }

    private void step() { now = all.get(++at); }
    private Lexer.Token peek(int more) { return all.get(Math.min(at + more, all.size() - 1)); }

    private static boolean is(Lexer.Token one, String word) {
        return one.kind == Lexer.NAME ? one.text.equalsIgnoreCase(word) : one.kind == Lexer.SIGN && one.text.equals(word);
    }

    private boolean is(String word) { return is(now, word); }
    private boolean is(String word, String then) { return is(now, word) && is(peek(1), then); }

    private boolean skip(String word) {
        if (!is(now, word)) return false;
        step();
        return true;
    }

    private boolean skip(String word, String then) {
        if (!is(word, then)) return false;
        step();
        step();
        return true;
    }

    private void need(String word) { if (!skip(word)) throw wrong(); }

    private String name() {
        if (now.kind != Lexer.NAME && now.kind != Lexer.QUOTED && now.kind != Lexer.TEXT) throw wrong();
        String out = now.text;
        step();
        return out;
    }

    /** A table, maybe with the name of the one database there is. */
    private String tableName() {
        String out = name();
        if (!is(".")) return out;
        if (!out.equalsIgnoreCase("main") && !out.equalsIgnoreCase("temp")) throw Expr.error("unknown database " + out);
        step();
        return name();
    }

    private ArrayList<String> names() {
        need("(");
        ArrayList<String> out = new ArrayList<>();
        do {
            out.add(name());
            if (skip("COLLATE")) name();
            if (!skip("ASC")) skip("DESC");
        } while (skip(","));
        need(")");
        return out;
    }

    // ---- Statements

    /** The next statement, or null if there is no more. */
    Statement next() {
        while (skip(";")) {}
        if (now.kind == Lexer.END) return null;
        int from = now.from;
        Statement out = statement();
        if (now.kind != Lexer.END && !is(";")) throw wrong();
        out.sql = sql.substring(from, now.from).trim();
        out.binds = binds;
        return out;
    }

    private Statement statement() {
        if (is("SELECT") || is("VALUES")) return new Statement.Query(select());
        if (is("WITH")) {
            ArrayList<Select.With> with = with();
            if (is("SELECT") || is("VALUES")) {
                Select out = select();
                out.with = with;
                return new Statement.Query(out);
            }
            Statement.Change out = (Statement.Change) change();
            out.with = with;
            return out;
        }
        if (is("INSERT") || is("REPLACE") || is("UPDATE") || is("DELETE")) return change();
        if (is("CREATE")) return create();
        if (skip("DROP")) {
            Statement.Drop out = new Statement.Drop();
            out.kind = name().toUpperCase(Locale.ROOT);
            if (!Arrays.asList("TABLE", "INDEX", "VIEW", "TRIGGER").contains(out.kind)) throw wrong();
            out.ifThere = skip("IF", "EXISTS");
            out.name = tableName();
            return out;
        }
        if (skip("ALTER")) return alter();
        if (skip("PRAGMA")) {
            Statement.Pragma out = new Statement.Pragma();
            out.name = tableName().toLowerCase(Locale.ROOT);
            boolean bracket = is("(");
            if (!bracket && !is("=")) return out;
            step();
            StringBuilder value = new StringBuilder();
            while (now.kind != Lexer.END && !is(";") && !(bracket && is(")"))) {
                value.append(now.text);
                step();
            }
            if (bracket) need(")");
            out.value = value.toString();
            return out;
        }
        String word = now.text.toUpperCase(Locale.ROOT);
        switch (word) {
            case "BEGIN": case "COMMIT": case "END": case "ROLLBACK": case "SAVEPOINT": case "RELEASE": {
                step();
                Statement.Simple out = new Statement.Simple(word.equals("END") ? "COMMIT" : word);
                if (!skip("DEFERRED") && !skip("IMMEDIATE")) skip("EXCLUSIVE");
                skip("TRANSACTION");
                if (word.equals("ROLLBACK") && skip("TO")) out.kind = "ROLLBACK TO";
                skip("SAVEPOINT");
                if (word.equals("SAVEPOINT") || word.equals("RELEASE") || out.kind.equals("ROLLBACK TO")) out.name = name();
                return out;
            }
            case "VACUUM": case "ANALYZE": case "REINDEX":
                while (now.kind != Lexer.END && !is(";")) step();
                return new Statement.Simple(word);
            case "EXPLAIN": case "ATTACH": case "DETACH": throw Expr.error(word + " is not there in this database");
        }
        throw wrong();
    }

    private static final String[] CONFLICTS = {"", "ROLLBACK", "ABORT", "FAIL", "IGNORE", "REPLACE"};

    private int conflict() {
        int out = Arrays.asList(CONFLICTS).indexOf(now.text.toUpperCase(Locale.ROOT));
        if (out < 1) throw wrong();
        step();
        return out;
    }

    private Statement change() {
        Statement.Change out;
        if (is("DELETE")) {
            step();
            need("FROM");
            out = new Statement.Delete();
            out.table = tableName();
        } else if (skip("UPDATE")) {
            Statement.Update update = new Statement.Update();
            out = update;
            if (skip("OR")) update.conflict = conflict();
            out.table = tableName();
            alias(out);
            need("SET");
            sets(update.columns, update.values);
            if (is("FROM")) throw Expr.error("UPDATE with FROM is not there in this database");
        } else {
            Statement.Insert insert = new Statement.Insert();
            out = insert;
            if (skip("REPLACE")) {
                insert.conflict = Table.REPLACE;
            } else {
                need("INSERT");
                if (skip("OR")) insert.conflict = conflict();
            }
            need("INTO");
            out.table = tableName();
            if (skip("AS")) out.alias = name();
            if (is("(")) insert.columns = names();
            if (skip("DEFAULT", "VALUES")) return out;
            insert.select = select();
            while (skip("ON", "CONFLICT")) {
                Statement.Upsert one = new Statement.Upsert();
                if (is("(")) {
                    one.on = names();
                    if (skip("WHERE")) expr();
                }
                need("DO");
                if (!skip("NOTHING")) {
                    need("UPDATE");
                    need("SET");
                    sets(one.columns, one.values);
                    if (skip("WHERE")) one.where = expr();
                    one.update = true;
                }
                insert.upserts.add(one);
            }
            returning();
            return out;
        }
        if (out.alias == null) alias(out);
        if (skip("INDEXED")) {
            need("BY");
            name();
        }
        skip("NOT", "INDEXED");
        if (skip("WHERE")) out.where = expr();
        returning();
        if (is("ORDER")) out.order = order();
        if (skip("LIMIT")) {
            out.limit = expr();
            if (skip("OFFSET")) out.offset = expr();
        }
        return out;
    }

    private void returning() { if (is("RETURNING")) throw Expr.error("RETURNING is not there in this database"); }

    private void alias(Statement.Change out) { if (skip("AS")) out.alias = name(); }

    private void sets(ArrayList<String> columns, ArrayList<Expr> values) {
        do {
            if (is("(")) {
                ArrayList<String> names = names();
                need("=");
                need("(");
                for (int i = 0; i < names.size(); i++) {
                    if (i > 0) need(",");
                    values.add(expr());
                }
                need(")");
                columns.addAll(names);
                continue;
            }
            columns.add(name());
            need("=");
            values.add(expr());
        } while (skip(","));
    }

    // ---- CREATE and ALTER

    private Statement create() {
        need("CREATE");
        boolean temporary = skip("TEMP") || skip("TEMPORARY"), unique = skip("UNIQUE");
        if (skip("TABLE")) return table(temporary);
        if (skip("VIRTUAL", "TABLE")) return virtual();
        Statement.Make out = new Statement.Make();
        out.temporary = temporary;
        out.kind = name().toUpperCase(Locale.ROOT);
        out.ifNot = is("IF", "NOT");
        if (out.ifNot) {
            step();
            step();
            need("EXISTS");
        }
        int from = now.from;
        out.name = tableName();
        switch (out.kind) {
            case "INDEX":
                need("ON");
                out.table = name();
                out.index = new Table.Index();
                out.index.name = out.name;
                out.index.unique = unique;
                out.index.origin = "c";
                out.parts = new ArrayList<>();
                out.downs = new ArrayList<>();
                need("(");
                do {
                    out.parts.add(expr());
                    out.downs.add(!skip("ASC") && skip("DESC"));
                } while (skip(","));
                need(")");
                if (skip("WHERE")) out.index.where = expr();
                break;
            case "VIEW":
                if (is("(")) out.columns = names();
                need("AS");
                out.select = select();
                break;
            case "TRIGGER":
                trigger(out);
                break;
            default: throw wrong();
        }
        out.text = "CREATE " + (unique ? "UNIQUE " : "") + (temporary ? "TEMP " : "") + out.kind + " " + sql.substring(from, now.from).trim();
        return out;
    }

    private void trigger(Statement.Make out) {
        Database.Trigger trigger = out.trigger = new Database.Trigger();
        trigger.name = out.name;
        trigger.before = skip("BEFORE");
        if (!trigger.before && !skip("AFTER") && skip("INSTEAD", "OF")) trigger.instead = true;
        else if (!trigger.before && !is(all.get(at - 1), "AFTER")) trigger.before = true;
        trigger.event = name().toUpperCase(Locale.ROOT);
        if (!Arrays.asList("INSERT", "UPDATE", "DELETE").contains(trigger.event)) throw wrong();
        if (skip("OF")) {
            trigger.columns = new ArrayList<>();
            do trigger.columns.add(name()); while (skip(","));
        }
        need("ON");
        out.table = trigger.table = tableName();
        if (skip("FOR")) {
            need("EACH");
            need("ROW");
        }
        if (skip("WHEN")) trigger.when = expr();
        need("BEGIN");
        while (!skip("END")) {
            trigger.steps.add(statement());
            need(";");
        }
    }

    private Create table(boolean temporary) {
        Create out = new Create();
        Table table = out.table = new Table();
        table.temporary = temporary;
        if (is("IF", "NOT")) {
            step();
            step();
            need("EXISTS");
            out.ifNot = true;
        }
        int from = now.from;
        table.name = tableName();
        if (skip("AS")) {
            out.select = select();
            return out;
        }
        need("(");
        String primary = null;
        while (true) {
            int start = now.from;
            if (is("CONSTRAINT") || is("PRIMARY", "KEY") || is("UNIQUE", "(") || is("CHECK", "(") || is("FOREIGN", "KEY")) break;
            column(out);
            out.places.add(new int[] {start - from, now.from - from});
            if (!skip(",")) break;
        }
        while (!is(")")) {
            constraint(out);
            skip(",");
        }
        out.end = now.from - from;
        need(")");
        while (now.kind != Lexer.END && !is(";")) {
            if (!skip("WITHOUT", "ROWID") && !skip("STRICT")) throw wrong();
            skip(",");
        }
        table.sql = "CREATE " + (temporary ? "TEMP " : "") + "TABLE " + sql.substring(from, now.from).trim();
        out.end += table.sql.length() - sql.substring(from, now.from).trim().length();
        int off = "CREATE TABLE ".length() + (temporary ? 5 : 0);
        for (int[] one : out.places) {
            one[0] += off;
            one[1] += off;
        }
        table.made = out;
        HashSet<String> seen = new HashSet<>();
        for (Table.Column one : table.columns) if (!seen.add(Table.low(one.name))) throw Expr.error("duplicate column name: " + one.name);
        return out;
    }

    private String constraintName() { return skip("CONSTRAINT") ? name() : null; }

    private int onConflict() { return skip("ON", "CONFLICT") ? conflict() : 0; }

    private void column(Create out) {
        Table table = out.table;
        Table.Column column = new Table.Column();
        column.name = name();
        StringBuilder type = new StringBuilder();
        while (now.kind == Lexer.NAME && !Arrays.asList("CONSTRAINT", "PRIMARY", "NOT", "NULL", "UNIQUE", "CHECK", "DEFAULT", "COLLATE", "REFERENCES", "GENERATED", "AS").contains(now.text.toUpperCase(Locale.ROOT)) || now.kind == Lexer.QUOTED) {
            type.append(type.length() > 0 ? " " : "").append(now.text);
            step();
        }
        if (type.length() > 0 && skip("(")) {
            type.append('(');
            while (!is(")")) {
                type.append(now.text);
                step();
            }
            step();
            type.append(')');
        }
        column.type = type.toString();
        column.affinity = Values.affinity(column.type);
        int place = table.columns.size();
        table.columns.add(column);
        while (!is(",") && !is(")")) {
            String label = constraintName();
            if (skip("PRIMARY", "KEY")) {
                boolean down = !skip("ASC") && skip("DESC");
                int conflict = onConflict();
                table.counts |= skip("AUTOINCREMENT");
                primary(table, new int[] {place}, new boolean[] {down}, conflict, !down);
            } else if (skip("NOT")) {
                need("NULL");
                column.notNull = Math.max(Table.ABORT, onConflict());
            } else if (skip("NULL")) {
                onConflict();
            } else if (skip("UNIQUE")) {
                unique(table, new int[] {place}, new boolean[1], "u", onConflict());
            } else if (skip("CHECK")) {
                check(table, label);
            } else if (skip("DEFAULT")) {
                int from = now.from;
                if (is("(")) {
                    step();
                    from = now.from;
                    column.otherwise = expr();
                    column.otherwiseText = sql.substring(from, now.from).trim();
                    need(")");
                } else {
                    column.otherwise = is("-") || is("+") ? unary() : first();
                    column.otherwiseText = sql.substring(from, now.from).trim();
                }
            } else if (skip("COLLATE")) {
                column.collation = name().toUpperCase(Locale.ROOT);
                // A key that came first wants to know as well.
                for (Table.Index one : table.indexes) for (int i = 0; i < one.columns.length; i++) if (one.columns[i] == place) one.collations[i] = column.collation;
            } else if (is("REFERENCES")) {
                references(table, new int[] {place});
            } else if (is("GENERATED") || is("AS")) {
                throw Expr.error("generated columns are not there in this database");
            } else {
                throw wrong();
            }
        }
    }

    private void check(Table table, String label) {
        need("(");
        Table.Check check = new Table.Check();
        int from = now.from;
        check.expr = expr();
        check.name = label != null ? label : sql.substring(from, now.from).trim();
        need(")");
        onConflict();
        table.checks.add(check);
    }

    private static void primary(Table table, int[] columns, boolean[] down, int conflict, boolean number) {
        for (int i = 0; i < columns.length; i++) table.columns.get(columns[i]).primary = i + 1;
        if (columns.length == 1 && number && table.columns.get(columns[0]).type.equalsIgnoreCase("INTEGER")) {
            table.id = columns[0];
            table.idConflict = conflict;
        } else {
            unique(table, columns, down, "pk", conflict);
        }
    }

    private static void unique(Table table, int[] columns, boolean[] down, String origin, int conflict) {
        Table.Index out = new Table.Index();
        out.columns = columns;
        out.down = down;
        out.origin = origin;
        out.unique = true;
        out.conflict = conflict;
        out.collations = new String[columns.length];
        for (int i = 0; i < columns.length; i++) out.collations[i] = table.columns.get(columns[i]).collation;
        out.name = "sqlite_autoindex_" + table.name + "_" + (table.indexes.size() + 1);
        table.indexes.add(out);
    }

    private void constraint(Create out) {
        Table table = out.table;
        String label = constraintName();
        boolean primary = skip("PRIMARY", "KEY");
        if (primary || skip("UNIQUE")) {
            need("(");
            ArrayList<Integer> columns = new ArrayList<>(), downs = new ArrayList<>();
            String collation = null;
            do {
                columns.add(table.need(name()));
                if (skip("COLLATE")) collation = name().toUpperCase(Locale.ROOT);
                downs.add(!skip("ASC") && skip("DESC") ? 1 : 0);
                table.counts |= skip("AUTOINCREMENT");
            } while (skip(","));
            need(")");
            int[] places = new int[columns.size()];
            boolean[] down = new boolean[places.length];
            for (int i = 0; i < places.length; i++) {
                places[i] = columns.get(i);
                down[i] = downs.get(i) == 1;
            }
            if (primary) primary(table, places, down, onConflict(), true);
            else unique(table, places, down, "u", onConflict());
            if (collation != null && !primary) Arrays.fill(table.indexes.get(table.indexes.size() - 1).collations, collation);
        } else if (skip("CHECK")) {
            check(table, label);
        } else if (skip("FOREIGN", "KEY")) {
            ArrayList<String> names = names();
            int[] columns = new int[names.size()];
            for (int i = 0; i < columns.length; i++) columns[i] = table.need(names.get(i));
            references(table, columns);
        } else {
            throw wrong();
        }
    }

    private void references(Table table, int[] columns) {
        need("REFERENCES");
        Table.Foreign out = new Table.Foreign();
        out.columns = columns;
        out.parent = name();
        if (is("(")) out.names = names();
        while (true) {
            if (skip("ON")) {
                boolean remove = skip("DELETE");
                if (!remove) need("UPDATE");
                String what = name().toUpperCase(Locale.ROOT);
                if (what.equals("NO") || what.equals("SET")) what += " " + name().toUpperCase(Locale.ROOT);
                if (remove) out.remove = what;
                else out.update = what;
            } else if (skip("MATCH")) {
                name();
            } else if (is("DEFERRABLE") || is("NOT", "DEFERRABLE")) {
                boolean not = skip("NOT");
                step();
                if (skip("INITIALLY")) out.late = name().equalsIgnoreCase("DEFERRED") && !not;
            } else {
                break;
            }
        }
        table.foreign.add(out);
    }

    /** Full text search is the one kind of these that there is. Its words are looked up without an index. */
    private Create virtual() {
        Create out = new Create();
        Table table = out.table = new Table();
        if (is("IF", "NOT")) {
            step();
            step();
            need("EXISTS");
            out.ifNot = true;
        }
        int from = now.from;
        table.name = tableName();
        need("USING");
        String module = name().toLowerCase(Locale.ROOT);
        if (!module.startsWith("fts")) throw Expr.error("no such module: " + module);
        table.search = true;
        if (skip("(")) {
            while (!is(")")) {
                if (is(peek(1), "=") || is("TOKENIZE")) {
                    // Settings. They change how words are found, not what is stored.
                    if (is("CONTENT") && !peek(2).text.isEmpty()) throw Expr.error("full text search over another table is not there in this database");
                    while (!is(",") && !is(")")) step();
                } else {
                    Table.Column column = new Table.Column();
                    column.name = name();
                    while (!is(",") && !is(")")) step();
                    table.columns.add(column);
                }
                skip(",");
            }
            step();
        }
        if (table.columns.isEmpty()) {
            Table.Column column = new Table.Column();
            column.name = "content";
            table.columns.add(column);
        }
        table.sql = "CREATE VIRTUAL TABLE " + sql.substring(from, now.from).trim();
        table.made = out;
        return out;
    }

    private Statement alter() {
        need("TABLE");
        Statement.Alter out = new Statement.Alter();
        out.table = tableName();
        if (skip("RENAME")) {
            if (skip("TO")) {
                out.kind = "NAME";
                out.to = name();
            } else {
                skip("COLUMN");
                out.kind = "COLUMN";
                out.from = name();
                need("TO");
                out.to = name();
            }
        } else if (skip("DROP")) {
            skip("COLUMN");
            out.kind = "DROP";
            out.from = name();
        } else {
            need("ADD");
            skip("COLUMN");
            out.kind = "ADD";
            int from = now.from;
            out.from = now.text;
            while (now.kind != Lexer.END && !is(";")) step();
            out.to = sql.substring(from, now.from).trim();
        }
        return out;
    }

    // ---- SELECT

    private ArrayList<Select.With> with() {
        need("WITH");
        ArrayList<Select.With> out = new ArrayList<>();
        boolean recursive = skip("RECURSIVE");
        do {
            Select.With one = new Select.With();
            one.name = name();
            one.recursive = recursive;
            if (is("(")) one.columns = names();
            need("AS");
            skip("NOT");
            skip("MATERIALIZED");
            need("(");
            one.select = select();
            need(")");
            out.add(one);
        } while (skip(","));
        return out;
    }

    Select select() {
        Select out = new Select();
        if (is("WITH")) out.with = with();
        while (true) {
            out.cores.add(core());
            if (skip("UNION")) out.between.add(skip("ALL") ? "UNION ALL" : "UNION");
            else if (skip("INTERSECT")) out.between.add("INTERSECT");
            else if (skip("EXCEPT")) out.between.add("EXCEPT");
            else break;
        }
        if (is("ORDER")) out.order = order();
        if (skip("LIMIT")) {
            out.limit = expr();
            if (skip("OFFSET")) {
                out.offset = expr();
            } else if (skip(",")) {
                out.offset = out.limit;
                out.limit = expr();
            }
        }
        return out;
    }

    private ArrayList<Select.Order> order() {
        need("ORDER");
        need("BY");
        ArrayList<Select.Order> out = new ArrayList<>();
        do {
            Select.Order one = new Select.Order();
            one.expr = expr();
            one.down = !skip("ASC") && skip("DESC");
            if (skip("NULLS")) one.nulls = skip("FIRST") ? 0 : 1;
            if (one.nulls == 1) need("LAST");
            out.add(one);
        } while (skip(","));
        return out;
    }

    private static final HashSet<String> AFTER = new HashSet<>(Arrays.asList("FROM", "WHERE", "GROUP", "HAVING", "ORDER", "LIMIT", "UNION", "INTERSECT", "EXCEPT", "ON", "USING", "JOIN",
        "LEFT", "INNER", "CROSS", "NATURAL", "OUTER", "RIGHT", "FULL", "SET", "INDEXED", "NOT", "RETURNING", "WINDOW", "AS"));

    /** A second name without `AS`. */
    private String alias() {
        if (skip("AS")) return name();
        return now.kind == Lexer.QUOTED || now.kind == Lexer.TEXT || now.kind == Lexer.NAME && !AFTER.contains(now.text.toUpperCase(Locale.ROOT)) ? name() : null;
    }

    private Select.Core core() {
        Select.Core out = new Select.Core();
        if (skip("VALUES")) {
            out.values = new ArrayList<>();
            do {
                need("(");
                out.values.add(list());
            } while (skip(","));
            return out;
        }
        need("SELECT");
        out.distinct = skip("DISTINCT");
        if (!out.distinct) skip("ALL");
        do {
            Select.Result one = new Select.Result();
            if (skip("*")) {
                one.all = true;
            } else if (is(peek(1), ".") && is(peek(2), "*")) {
                one.all = true;
                one.star = name();
                step();
                step();
            } else {
                int from = now.from;
                one.expr = expr();
                one.text = sql.substring(from, all.get(at - 1).to);
                one.alias = alias();
            }
            out.results.add(one);
        } while (skip(","));
        if (skip("FROM")) from(out.from);
        if (skip("WHERE")) out.where = expr();
        if (skip("GROUP")) {
            need("BY");
            out.group = new ArrayList<>();
            do out.group.add(expr()); while (skip(","));
        }
        if (skip("HAVING")) out.having = expr();
        return out;
    }

    private void from(ArrayList<Select.From> out) {
        while (true) {
            int first = out.size();
            boolean left = false, natural = false, more = first > 0;
            if (more) {
                if (!skip(",")) {
                    natural = skip("NATURAL");
                    if (is("RIGHT") || is("FULL")) throw Expr.error("RIGHT and FULL OUTER JOINs are not currently supported");
                    left = skip("LEFT");
                    if (left) skip("OUTER");
                    else if (!skip("INNER")) skip("CROSS");
                    if (!is("JOIN") && !left && !natural) return;
                    need("JOIN");
                }
            }
            Select.From one = new Select.From();
            if (skip("(")) {
                if (is("SELECT") || is("VALUES") || is("WITH")) {
                    one.select = select();
                    need(")");
                    one.alias = alias();
                } else {
                    // Brackets around joins mean nothing as long as nothing is missing in them.
                    from(out);
                    need(")");
                    if (skip("ON")) one = out.get(out.size() - 1);
                    else continue;
                    Expr on = expr();
                    one.on = one.on == null ? on : new Expr.Binary("AND", one.on, on);
                    if (left) throw Expr.error("LEFT JOIN with joins in brackets is not there in this database");
                    continue;
                }
            } else {
                one.table = tableName();
                if (is("(")) throw Expr.error("no such table-valued function: " + one.table);
                one.alias = alias();
                if (skip("INDEXED")) {
                    need("BY");
                    name();
                }
                skip("NOT", "INDEXED");
            }
            one.left = left;
            one.natural = natural;
            if (more && skip("ON")) one.on = expr();
            else if (more && skip("USING")) one.using = names();
            out.add(one);
        }
    }

    // ---- Expressions

    /** Up to the closing bracket, which goes as well. */
    private ArrayList<Expr> list() {
        ArrayList<Expr> out = new ArrayList<>();
        if (skip(")")) return out;
        do out.add(expr()); while (skip(","));
        need(")");
        return out;
    }

    Expr expr() {
        Expr out = and();
        while (skip("OR")) out = new Expr.Binary("OR", out, and());
        return out;
    }

    private Expr and() {
        Expr out = not();
        while (skip("AND")) out = new Expr.Binary("AND", out, not());
        return out;
    }

    private Expr not() {
        if (is("NOT") && !is(peek(1), "EXISTS")) {
            step();
            return new Expr.Unary("NOT", not());
        }
        return equal();
    }

    private Expr equal() {
        Expr out = order(0);
        while (true) {
            if (is("=") || is("==") || is("<>") || is("!=")) {
                String sign = now.text;
                step();
                out = new Expr.Binary(sign, out, order(0));
            } else if (skip("ISNULL")) {
                out = new Expr.Unary("ISNULL", out);
            } else if (skip("NOTNULL") || skip("NOT", "NULL")) {
                out = new Expr.Unary("NOTNULL", out);
            } else if (skip("IS")) {
                boolean not = skip("NOT");
                if (skip("DISTINCT", "FROM")) not = !not;
                if (skip("NULL")) out = new Expr.Unary(not ? "NOTNULL" : "ISNULL", out);
                else out = new Expr.Binary(not ? "IS NOT" : "IS", out, order(0));
            } else {
                boolean not = is("NOT") && (is(peek(1), "IN") || is(peek(1), "LIKE") || is(peek(1), "GLOB") || is(peek(1), "BETWEEN") || is(peek(1), "MATCH") || is(peek(1), "REGEXP"));
                if (not) step();
                if (skip("IN")) {
                    out = in(out, not);
                } else if (is("LIKE") || is("GLOB")) {
                    boolean glob = is("GLOB");
                    step();
                    Expr pattern = order(0);
                    out = new Expr.Like(out, pattern, skip("ESCAPE") ? order(0) : null, not, glob);
                } else if (skip("BETWEEN")) {
                    Expr low = order(0);
                    need("AND");
                    out = new Expr.Between(out, low, order(0), not);
                } else if (skip("MATCH")) {
                    out = new Expr.Match(out, order(0));
                    if (not) out = new Expr.Unary("NOT", out);
                } else if (is("REGEXP")) {
                    throw Expr.error("no such function: REGEXP");
                } else {
                    return out;
                }
            }
        }
    }

    private Expr in(Expr one, boolean not) {
        if (!skip("(")) return new Expr.In(one, null, null, tableName(), not);
        if (!is("SELECT") && !is("VALUES") && !is("WITH")) return new Expr.In(one, list(), null, null, not);
        Select select = select();
        need(")");
        return new Expr.In(one, null, select, null, not);
    }

    private static final String[][] LEVELS = {{"<", "<=", ">", ">="}, {"<<", ">>", "&", "|"}, {"+", "-"}, {"*", "/", "%"}, {"||"}};

    private Expr order(int level) {
        if (level == LEVELS.length) return collate();
        Expr out = order(level + 1);
        while (now.kind == Lexer.SIGN) {
            String sign = null;
            for (String one : LEVELS[level]) if (one.equals(now.text)) sign = one;
            if (sign == null) return out;
            step();
            out = new Expr.Binary(sign, out, order(level + 1));
        }
        return out;
    }

    private Expr collate() {
        Expr out = unary();
        while (skip("COLLATE")) out = new Expr.Collate(out, name());
        return out;
    }

    private Expr unary() {
        for (String sign : new String[] {"-", "+", "~"}) {
            if (!is(sign)) continue;
            step();
            boolean least = now.text.equals("9223372036854775808");
            if (sign.equals("-") && now.kind == Lexer.NUMBER && (least || now.value instanceof Long)) {
                Expr.Value out = new Expr.Value(least ? Long.MIN_VALUE : -(Long) now.value);
                step();
                return out;
            }
            return new Expr.Unary(sign, unary());
        }
        return first();
    }

    private Expr first() {
        Lexer.Token token = now;
        switch (token.kind) {
            case Lexer.NUMBER: case Lexer.BLOB:
                step();
                return new Expr.Value(token.value);
            case Lexer.TEXT:
                step();
                return new Expr.Value(token.text);
            case Lexer.BIND:
                step();
                return new Expr.Bind(place(token.text));
            case Lexer.SIGN: {
                need("(");
                if (is("SELECT") || is("VALUES") || is("WITH")) {
                    Select select = select();
                    need(")");
                    return new Expr.Inner(select, false);
                }
                Expr out = expr();
                if (is(",")) throw Expr.error("row value misused");
                need(")");
                return out;
            }
            case Lexer.END: throw wrong();
        }
        if (token.kind == Lexer.NAME) {
            switch (token.text.toUpperCase(Locale.ROOT)) {
                case "NULL":
                    step();
                    return new Expr.Value(null);
                case "CURRENT_TIMESTAMP": return current("datetime");
                case "CURRENT_DATE": return current("date");
                case "CURRENT_TIME": return current("time");
                case "CASE": return when();
                case "CAST": {
                    step();
                    need("(");
                    Expr one = expr();
                    need("AS");
                    StringBuilder type = new StringBuilder();
                    while (!is(")")) {
                        type.append(now.text);
                        if (is("(")) {
                            while (!is(")")) step();
                        }
                        step();
                    }
                    step();
                    return new Expr.Cast(one, type.toString());
                }
                case "NOT": case "EXISTS": {
                    boolean not = skip("NOT");
                    need("EXISTS");
                    need("(");
                    Expr out = new Expr.Inner(select(), true);
                    need(")");
                    return not ? new Expr.Unary("NOT", out) : out;
                }
                case "RAISE": {
                    step();
                    need("(");
                    int how = conflict();
                    String text = skip(",") ? name() : null;
                    need(")");
                    return new Statement.Raise(how, text);
                }
                case "SELECT": case "FROM": case "WHERE": case "GROUP": case "ORDER": case "AND": case "OR": case "SET": case "VALUES": case "THEN": case "ELSE": case "WHEN": throw wrong();
            }
            if (is(peek(1), "(")) return call();
        }
        String name = name();
        if (!is(".")) return new Expr.Name(null, name, token.kind == Lexer.QUOTED && sql.charAt(token.from) == '"');
        step();
        String then = name();
        if (!is(".")) return new Expr.Name(name, then, false);
        step();
        return new Expr.Name(then, name(), false);
    }

    private Expr current(String function) {
        step();
        return new Expr.Call(function, new ArrayList<>(), false, false, null);
    }

    private Expr call() {
        String name = name().toLowerCase(Locale.ROOT);
        need("(");
        boolean star = skip("*"), distinct = !star && skip("DISTINCT");
        ArrayList<Expr> args = new ArrayList<>();
        if (star) need(")");
        else args = list();
        Expr filter = null;
        if (skip("FILTER")) {
            need("(");
            need("WHERE");
            filter = expr();
            need(")");
        }
        if (is("OVER")) throw Expr.error("window functions are not there in this database");
        return new Expr.Call(name, args, distinct, star, filter);
    }

    private Expr when() {
        step();
        Expr one = is("WHEN") ? null : expr(), otherwise = null;
        ArrayList<Expr> when = new ArrayList<>(), then = new ArrayList<>();
        while (skip("WHEN")) {
            when.add(expr());
            need("THEN");
            then.add(expr());
        }
        if (skip("ELSE")) otherwise = expr();
        need("END");
        return new Expr.Case(one, when, then, otherwise);
    }

    /** Values are counted from 0 here, each name once. */
    private int place(String text) {
        if (text.length() > 1) {
            if (text.charAt(0) == '?') {
                int out = Integer.parseInt(text.substring(1)) - 1;
                while (binds.size() <= out) binds.add(null);
                binds.set(out, text);
                return out;
            }
            int known = binds.indexOf(text);
            if (known >= 0) return known;
        }
        binds.add(text.equals("?") ? null : text);
        return binds.size() - 1;
    }
}
