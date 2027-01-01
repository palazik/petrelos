// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteProgram;
import android.database.sqlite.SQLiteStatement;
import java.util.Locale;

public class DatabaseUtils {
    public static final int STATEMENT_SELECT = 1, STATEMENT_UPDATE = 2, STATEMENT_ATTACH = 3, STATEMENT_BEGIN = 4, STATEMENT_COMMIT = 5, STATEMENT_ABORT = 6,
        STATEMENT_PRAGMA = 7, STATEMENT_DDL = 8, STATEMENT_UNPREPARED = 9, STATEMENT_OTHER = 99;

    public static void cursorFillWindow(Cursor cursor, int position, CursorWindow window) {
        if (position < 0 || position >= cursor.getCount()) return;
        int old = cursor.getPosition(), columns = cursor.getColumnCount();
        window.clear();
        window.setStartPosition(position);
        window.setNumColumns(columns);
        if (cursor.moveToPosition(position)) {
            int row = position;
            do {
                window.allocRow();
                for (int i = 0; i < columns; i++) {
                    switch (cursor.getType(i)) {
                        case Cursor.FIELD_TYPE_NULL: window.putNull(row, i); break;
                        case Cursor.FIELD_TYPE_INTEGER: window.putLong(cursor.getLong(i), row, i); break;
                        case Cursor.FIELD_TYPE_FLOAT: window.putDouble(cursor.getDouble(i), row, i); break;
                        case Cursor.FIELD_TYPE_BLOB: window.putBlob(cursor.getBlob(i), row, i); break;
                        default: window.putString(cursor.getString(i), row, i);
                    }
                }
                row++;
            } while (cursor.moveToNext());
        }
        cursor.moveToPosition(old);
    }

    public static int getTypeOfObject(Object value) { return CursorWindow.petrelType(value); }

    public static void bindObjectToProgram(SQLiteProgram program, int index, Object value) {
        if (value == null) program.bindNull(index);
        else if (value instanceof Double || value instanceof Float) program.bindDouble(index, ((Number) value).doubleValue());
        else if (value instanceof Number) program.bindLong(index, ((Number) value).longValue());
        else if (value instanceof Boolean) program.bindLong(index, (Boolean) value ? 1 : 0);
        else if (value instanceof byte[]) program.bindBlob(index, (byte[]) value);
        else program.bindString(index, value.toString());
    }

    public static void appendEscapedSQLString(StringBuilder out, String text) { out.append('\'').append(text.replace("'", "''")).append('\''); }
    public static String sqlEscapeString(String text) { return "'" + text.replace("'", "''") + "'"; }

    public static void appendValueToSql(StringBuilder out, Object value) {
        if (value == null) out.append("NULL");
        else if (value instanceof Boolean) out.append((Boolean) value ? '1' : '0');
        else appendEscapedSQLString(out, value.toString());
    }

    public static String concatenateWhere(String a, String b) {
        if (a == null || a.isEmpty()) return b;
        return b == null || b.isEmpty() ? a : "(" + a + ") AND (" + b + ")";
    }

    public static String getCollationKey(String text) { return text.toLowerCase(Locale.ROOT); }
    public static String getHexCollationKey(String text) { return android.text.TextUtils.join("", new String[] {new java.math.BigInteger(1, (text.toLowerCase(Locale.ROOT) + " ").getBytes()).toString(16)}); }

    public static String[] appendSelectionArgs(String[] first, String[] more) {
        if (first == null || first.length == 0) return more;
        String[] out = java.util.Arrays.copyOf(first, first.length + more.length);
        System.arraycopy(more, 0, out, first.length, more.length);
        return out;
    }

    public static int getSqlStatementType(String sql) {
        String start = sql.trim().toUpperCase(Locale.ROOT);
        if (start.length() < 3) return STATEMENT_OTHER;
        switch (start.substring(0, 3)) {
            case "SEL": return STATEMENT_SELECT;
            case "INS": case "UPD": case "REP": case "DEL": return STATEMENT_UPDATE;
            case "ATT": return STATEMENT_ATTACH;
            case "COM": case "END": return STATEMENT_COMMIT;
            case "ROL": return start.contains(" TO ") ? STATEMENT_OTHER : STATEMENT_ABORT;
            case "BEG": return STATEMENT_BEGIN;
            case "PRA": return STATEMENT_PRAGMA;
            case "CRE": case "DRO": case "ALT": return STATEMENT_DDL;
            case "ANA": case "DET": return STATEMENT_UNPREPARED;
        }
        return STATEMENT_OTHER;
    }

    public static int findRowIdColumnIndex(String[] names) {
        for (int i = 0; i < names.length; i++) if (names[i].equals("_id")) return i;
        return -1;
    }

    public static void cursorRowToContentValues(Cursor cursor, ContentValues out) {
        String[] names = cursor.getColumnNames();
        for (int i = 0; i < names.length; i++) {
            if (cursor.getType(i) == Cursor.FIELD_TYPE_BLOB) out.put(names[i], cursor.getBlob(i));
            else out.put(names[i], cursor.getString(i));
        }
    }

    public static void cursorStringToContentValues(Cursor cursor, String field, ContentValues out) { cursorStringToContentValues(cursor, field, out, field); }
    public static void cursorStringToContentValues(Cursor cursor, String field, ContentValues out, String key) { out.put(key, cursor.getString(cursor.getColumnIndexOrThrow(field))); }
    public static void cursorIntToContentValues(Cursor cursor, String field, ContentValues out) { cursorIntToContentValues(cursor, field, out, field); }

    public static void cursorIntToContentValues(Cursor cursor, String field, ContentValues out, String key) {
        int at = cursor.getColumnIndex(field);
        out.put(key, at < 0 || cursor.isNull(at) ? null : (Integer) cursor.getInt(at));
    }

    public static void cursorLongToContentValues(Cursor cursor, String field, ContentValues out) { cursorLongToContentValues(cursor, field, out, field); }

    public static void cursorLongToContentValues(Cursor cursor, String field, ContentValues out, String key) {
        int at = cursor.getColumnIndex(field);
        out.put(key, at < 0 || cursor.isNull(at) ? null : (Long) cursor.getLong(at));
    }

    public static void cursorDoubleToContentValues(Cursor cursor, String field, ContentValues out, String key) {
        int at = cursor.getColumnIndex(field);
        out.put(key, at < 0 || cursor.isNull(at) ? null : (Double) cursor.getDouble(at));
    }

    public static long queryNumEntries(SQLiteDatabase db, String table) { return queryNumEntries(db, table, null, null); }
    public static long queryNumEntries(SQLiteDatabase db, String table, String where) { return queryNumEntries(db, table, where, null); }
    public static long queryNumEntries(SQLiteDatabase db, String table, String where, String[] args) { return longForQuery(db, "select count(*) from " + table + (where == null || where.isEmpty() ? "" : " where " + where), args); }

    public static long longForQuery(SQLiteDatabase db, String sql, String[] args) {
        try (SQLiteStatement one = db.compileStatement(sql)) {
            return longForQuery(one, args);
        }
    }

    public static long longForQuery(SQLiteStatement one, String[] args) {
        one.bindAllArgsAsStrings(args);
        return one.simpleQueryForLong();
    }

    public static String stringForQuery(SQLiteDatabase db, String sql, String[] args) {
        try (SQLiteStatement one = db.compileStatement(sql)) {
            return stringForQuery(one, args);
        }
    }

    public static String stringForQuery(SQLiteStatement one, String[] args) {
        one.bindAllArgsAsStrings(args);
        return one.simpleQueryForString();
    }

    public static String dumpCursorToString(Cursor cursor) {
        StringBuilder out = new StringBuilder(">>>>> Dumping cursor ").append(cursor).append('\n');
        if (cursor != null) {
            int old = cursor.getPosition();
            cursor.moveToPosition(-1);
            while (cursor.moveToNext()) dumpCurrentRow(cursor, out);
            cursor.moveToPosition(old);
        }
        return out.append("<<<<<\n").toString();
    }

    public static void dumpCursor(Cursor cursor) { System.out.println(dumpCursorToString(cursor)); }

    public static void dumpCurrentRow(Cursor cursor, StringBuilder out) {
        out.append(cursor.getPosition()).append(" {\n");
        for (int i = 0; i < cursor.getColumnCount(); i++) {
            out.append("   ").append(cursor.getColumnName(i)).append('=').append(cursor.getType(i) == Cursor.FIELD_TYPE_BLOB ? "<unprintable>" : cursor.getString(i)).append('\n');
        }
        out.append("}\n");
    }

    public static String dumpCurrentRowToString(Cursor cursor) {
        StringBuilder out = new StringBuilder();
        dumpCurrentRow(cursor, out);
        return out.toString();
    }
}
