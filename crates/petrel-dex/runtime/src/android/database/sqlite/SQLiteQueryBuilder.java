// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.os.CancellationSignal;
import android.provider.BaseColumns;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class SQLiteQueryBuilder {
    private static final Pattern SUM = Pattern.compile("(?i)(AVG|COUNT|MAX|MIN|SUM|TOTAL|GROUP_CONCAT)\\((.+)\\)");
    private Map<String, String> projection;
    private Collection<Pattern> also;
    private String tables = "";
    private StringBuilder where;
    private boolean distinct, strict, strictColumns, strictGrammar;
    private SQLiteDatabase.CursorFactory factory;

    public void setDistinct(boolean distinct) { this.distinct = distinct; }
    public boolean isDistinct() { return distinct; }
    public String getTables() { return tables; }
    public void setTables(String tables) { this.tables = tables; }

    private StringBuilder where() { return where == null ? where = new StringBuilder(64) : where; }
    public void appendWhere(CharSequence text) { where().append(text); }
    public void appendWhereEscapeString(String text) { DatabaseUtils.appendEscapedSQLString(where(), text); }

    public void appendWhereStandalone(CharSequence text) {
        if (where().length() > 0) where.append(" AND ");
        where.append('(').append(text).append(')');
    }

    public void setProjectionMap(Map<String, String> map) { projection = map; }
    public Map<String, String> getProjectionMap() { return projection; }
    public void setProjectionGreylist(Collection<Pattern> list) { also = list; }
    public Collection<Pattern> getProjectionGreylist() { return also; }
    @Deprecated public void setProjectionAggregationAllowed(boolean allowed) {}
    @Deprecated public boolean isProjectionAggregationAllowed() { return true; }
    public void setCursorFactory(SQLiteDatabase.CursorFactory factory) { this.factory = factory; }
    public SQLiteDatabase.CursorFactory getCursorFactory() { return factory; }
    public void setStrict(boolean strict) { this.strict = strict; }
    public boolean isStrict() { return strict; }
    public void setStrictColumns(boolean strict) { strictColumns = strict; }
    public boolean isStrictColumns() { return strictColumns; }
    public void setStrictGrammar(boolean strict) { strictGrammar = strict; }
    public boolean isStrictGrammar() { return strictGrammar; }

    private static void add(StringBuilder out, String name, String value) { if (!TextUtils.isEmpty(value)) out.append(name).append(value); }

    public static String buildQueryString(boolean distinct, String tables, String[] columns, String where, String group, String having, String order, String limit) {
        if (TextUtils.isEmpty(group) && !TextUtils.isEmpty(having)) throw new IllegalArgumentException("HAVING clauses are only permitted when using a groupBy clause");
        if (!TextUtils.isEmpty(limit) && !limit.matches("\\s*\\d+\\s*(,\\s*\\d+\\s*)?")) throw new IllegalArgumentException("invalid LIMIT clauses:" + limit);
        StringBuilder out = new StringBuilder(120).append("SELECT ");
        if (distinct) out.append("DISTINCT ");
        if (columns != null && columns.length != 0) appendColumns(out, columns);
        else out.append("* ");
        out.append("FROM ").append(tables);
        add(out, " WHERE ", where);
        add(out, " GROUP BY ", group);
        add(out, " HAVING ", having);
        add(out, " ORDER BY ", order);
        add(out, " LIMIT ", limit);
        return out.toString();
    }

    public static void appendColumns(StringBuilder out, String[] columns) {
        for (int i = 0; i < columns.length; i++) if (columns[i] != null) out.append(i > 0 ? ", " : "").append(columns[i]);
        out.append(' ');
    }

    public Cursor query(SQLiteDatabase db, String[] projection, String selection, String[] args, String group, String having, String order) { return query(db, projection, selection, args, group, having, order, null, null); }
    public Cursor query(SQLiteDatabase db, String[] projection, String selection, String[] args, String group, String having, String order, String limit) { return query(db, projection, selection, args, group, having, order, limit, null); }

    public Cursor query(SQLiteDatabase db, String[] projection, String selection, String[] args, String group, String having, String order, String limit, CancellationSignal signal) {
        if (tables == null) return null;
        check(db, selection, sql -> buildQuery(projection, sql, group, having, order, limit));
        return db.rawQueryWithFactory(factory, buildQuery(projection, selection, group, having, order, limit), args, SQLiteDatabase.findEditTable(tables), signal);
    }

    private interface Maker { String make(String selection); }

    /** A selection that closes our bracket itself would change the meaning. In another pair of brackets such a one is no longer right. */
    private void check(SQLiteDatabase db, String selection, Maker maker) { if (strict && !TextUtils.isEmpty(selection)) db.validateSql(maker.make("(" + selection + ")"), null); }

    public long insert(SQLiteDatabase db, ContentValues values) { return db.insertOrThrow(tables, null, values); }

    public int update(SQLiteDatabase db, ContentValues values, String selection, String[] args) {
        if (tables == null) throw new NullPointerException("mTables");
        check(db, selection, sql -> buildQuery(null, sql, null, null, null, null));
        return db.update(tables, values, computeWhere(selection), args);
    }

    public int delete(SQLiteDatabase db, String selection, String[] args) {
        if (tables == null) throw new NullPointerException("mTables");
        check(db, selection, sql -> buildQuery(null, sql, null, null, null, null));
        return db.delete(tables, computeWhere(selection), args);
    }

    public String buildQuery(String[] projection, String selection, String group, String having, String order, String limit) { return buildQueryString(distinct, tables, computeProjection(projection), computeWhere(selection), group, having, order, limit); }
    @Deprecated public String buildQuery(String[] projection, String selection, String[] args, String group, String having, String order, String limit) { return buildQuery(projection, selection, group, having, order, limit); }

    public String buildInsert(ContentValues values) {
        if (values == null || values.isEmpty()) throw new IllegalArgumentException("Empty values");
        StringBuilder out = new StringBuilder("INSERT INTO ").append(SQLiteDatabase.findEditTable(tables)).append(" ("), marks = new StringBuilder();
        for (String name : values.keySet()) {
            out.append(marks.length() > 0 ? "," : "").append(name);
            marks.append(marks.length() > 0 ? ",?" : "?");
        }
        return out.append(") VALUES (").append(marks).append(")").toString();
    }

    public String buildUpdate(ContentValues values, String selection) {
        if (values == null || values.isEmpty()) throw new IllegalArgumentException("Empty values");
        StringBuilder out = new StringBuilder("UPDATE ").append(SQLiteDatabase.findEditTable(tables)).append(" SET ");
        boolean more = false;
        for (String name : values.keySet()) {
            out.append(more ? "," : "").append(name).append("=?");
            more = true;
        }
        add(out, " WHERE ", computeWhere(selection));
        return out.toString();
    }

    public String buildDelete(String selection) {
        StringBuilder out = new StringBuilder("DELETE FROM ").append(SQLiteDatabase.findEditTable(tables));
        add(out, " WHERE ", computeWhere(selection));
        return out.toString();
    }

    @Deprecated
    public String buildUnionSubQuery(String typeColumn, String[] unionColumns, Set<String> present, int inherited, String type, String selection, String[] args, String group, String having) {
        return buildUnionSubQuery(typeColumn, unionColumns, present, inherited, type, selection, group, having);
    }

    public String buildUnionSubQuery(String typeColumn, String[] unionColumns, Set<String> present, int inherited, String type, String selection, String group, String having) {
        String[] out = new String[unionColumns.length];
        for (int i = 0; i < out.length; i++) {
            String one = unionColumns[i];
            if (one.equals(typeColumn)) out[i] = "'" + type + "' AS " + typeColumn;
            else if (i <= inherited || present.contains(one)) out[i] = one;
            else out[i] = "NULL AS " + one;
        }
        return buildQuery(out, selection, group, having, null, null);
    }

    public String buildUnionQuery(String[] parts, String order, String limit) {
        StringBuilder out = new StringBuilder(TextUtils.join(distinct ? " UNION " : " UNION ALL ", parts));
        add(out, " ORDER BY ", order);
        add(out, " LIMIT ", limit);
        return out.toString();
    }

    public String[] computeProjection(String[] wanted) {
        if (wanted != null && wanted.length > 0) {
            if (projection == null) return wanted;
            String[] out = new String[wanted.length];
            for (int i = 0; i < out.length; i++) out[i] = column(wanted[i]);
            return out;
        }
        if (projection == null) return null;
        ArrayList<String> out = new ArrayList<>();
        for (Map.Entry<String, String> one : projection.entrySet()) if (!one.getKey().equals(BaseColumns._COUNT)) out.add(one.getValue());
        return out.toArray(new String[0]);
    }

    private String column(String name) {
        String known = projection.get(name);
        if (known != null) return known;
        java.util.regex.Matcher sum = SUM.matcher(name);
        if (sum.matches() && projection.containsKey(sum.group(2))) return sum.group(1) + "(" + projection.get(sum.group(2)) + ")";
        if (!strict && (name.contains(" AS ") || name.contains(" as "))) return name;
        if (also != null) for (Pattern one : also) if (one.matcher(name).matches()) return name;
        throw new IllegalArgumentException("Invalid column " + name);
    }

    public String computeWhere(String selection) {
        boolean own = !TextUtils.isEmpty(where), more = !TextUtils.isEmpty(selection);
        if (own && more) return "(" + where + ") AND (" + selection + ")";
        return own ? where.toString() : more ? selection : null;
    }
}
