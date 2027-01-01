// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;

/** Some rows of a cursor. */
public class CursorWindow implements Parcelable {
    public static final Parcelable.Creator<CursorWindow> CREATOR = new Parcelable.Creator<CursorWindow>() {
        public CursorWindow createFromParcel(Parcel in) { return newFromParcel(in); }
        public CursorWindow[] newArray(int size) { return new CursorWindow[size]; }
    };

    private final String name;
    private final ArrayList<Object[]> rows = new ArrayList<>();
    private int start, columns;

    public CursorWindow(String name) {
        this.name = name == null || name.isEmpty() ? "<unnamed>" : name;
    }

    public CursorWindow(String name, long bytes) {
        this(name);
    }

    public CursorWindow(boolean local) {
        this((String) null);
    }

    public static CursorWindow newFromParcel(Parcel in) { return (CursorWindow) in.readValue(null); }
    public String getName() { return name; }

    public void clear() {
        start = 0;
        rows.clear();
    }

    public int getStartPosition() { return start; }
    public void setStartPosition(int position) { start = position; }
    public int getNumRows() { return rows.size(); }

    public boolean setNumColumns(int count) {
        columns = count;
        return true;
    }

    public boolean allocRow() {
        rows.add(new Object[columns]);
        return true;
    }

    public void freeLastRow() { if (!rows.isEmpty()) rows.remove(rows.size() - 1); }

    private Object at(int row, int column) {
        int at = row - start;
        if (at < 0 || at >= rows.size() || column < 0 || column >= columns) {
            throw new IllegalStateException("Couldn't read row " + row + ", col " + column + " from CursorWindow.  Make sure the Cursor is initialized correctly before accessing data from it.");
        }
        return rows.get(at)[column];
    }

    private boolean put(Object value, int row, int column) {
        at(row, column);
        rows.get(row - start)[column] = value;
        return true;
    }

    public int getType(int row, int column) { return petrelType(at(row, column)); }

    public static int petrelType(Object value) {
        if (value == null) return Cursor.FIELD_TYPE_NULL;
        if (value instanceof byte[]) return Cursor.FIELD_TYPE_BLOB;
        if (value instanceof Float || value instanceof Double) return Cursor.FIELD_TYPE_FLOAT;
        return value instanceof Number ? Cursor.FIELD_TYPE_INTEGER : Cursor.FIELD_TYPE_STRING;
    }

    public boolean isNull(int row, int column) { return at(row, column) == null; }
    public boolean isBlob(int row, int column) { return getType(row, column) == Cursor.FIELD_TYPE_BLOB || isNull(row, column); }
    public boolean isLong(int row, int column) { return getType(row, column) == Cursor.FIELD_TYPE_INTEGER; }
    public boolean isFloat(int row, int column) { return getType(row, column) == Cursor.FIELD_TYPE_FLOAT; }
    public boolean isString(int row, int column) { return getType(row, column) == Cursor.FIELD_TYPE_STRING || isNull(row, column); }
    public byte[] getBlob(int row, int column) { return petrelBlob(at(row, column)); }

    public static byte[] petrelBlob(Object value) {
        if (value == null || value instanceof byte[]) return (byte[]) value;
        if (value instanceof String) return ((String) value).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        throw new android.database.sqlite.SQLiteException("INTEGER data in getBlob");
    }

    public String getString(int row, int column) { return petrelText(at(row, column)); }

    public static String petrelText(Object value) {
        if (value instanceof byte[]) throw new android.database.sqlite.SQLiteException("Unable to convert BLOB to string");
        return value == null ? null : value.toString();
    }

    public void copyStringToBuffer(int row, int column, CharArrayBuffer buffer) {
        String text = getString(row, column);
        buffer.data = text == null ? new char[0] : text.toCharArray();
        buffer.sizeCopied = buffer.data.length;
    }

    /** Texts count as the number that they start with, as SQLite has it. */
    public static Number petrelNumber(Object value) {
        if (value instanceof Number) return (Number) value;
        if (value instanceof byte[]) throw new android.database.sqlite.SQLiteException("Unable to convert BLOB to number");
        return value == null ? (Number) 0L : petrel.sql.Values.number(value.toString());
    }

    public long getLong(int row, int column) { return petrelNumber(at(row, column)).longValue(); }
    public double getDouble(int row, int column) { return petrelNumber(at(row, column)).doubleValue(); }
    public short getShort(int row, int column) { return (short) getLong(row, column); }
    public int getInt(int row, int column) { return (int) getLong(row, column); }
    public float getFloat(int row, int column) { return (float) getDouble(row, column); }
    public boolean putBlob(byte[] value, int row, int column) { return put(value, row, column); }
    public boolean putString(String value, int row, int column) { return put(value, row, column); }
    public boolean putLong(long value, int row, int column) { return put(value, row, column); }
    public boolean putDouble(double value, int row, int column) { return put(value, row, column); }
    public boolean putNull(int row, int column) { return put(null, row, column); }
    public void close() {}
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
