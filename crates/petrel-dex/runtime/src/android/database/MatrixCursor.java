// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import java.util.ArrayList;

public class MatrixCursor extends AbstractCursor {
    private final String[] names;
    private final ArrayList<Object[]> rows = new ArrayList<>();

    public class RowBuilder {
        private final Object[] row;
        private int next;

        RowBuilder(Object[] row) {
            this.row = row;
        }

        public RowBuilder add(Object value) {
            if (next == row.length) throw new CursorIndexOutOfBoundsException("No more columns left.");
            row[next++] = value;
            return this;
        }

        public RowBuilder add(String column, Object value) {
            for (int i = 0; i < names.length; i++) if (column.equals(names[i])) row[i] = value;
            return this;
        }
    }

    public MatrixCursor(String[] names, int room) {
        this.names = names;
    }

    public MatrixCursor(String[] names) {
        this(names, 16);
    }

    private Object at(int column) {
        if (column < 0 || column >= names.length) throw new CursorIndexOutOfBoundsException("Requested column: " + column + ", # of columns: " + names.length);
        if (mPos < 0) throw new CursorIndexOutOfBoundsException("Before first row.");
        if (mPos >= rows.size()) throw new CursorIndexOutOfBoundsException("After last row.");
        return rows.get(mPos)[column];
    }

    public RowBuilder newRow() {
        Object[] row = new Object[names.length];
        rows.add(row);
        return new RowBuilder(row);
    }

    public void addRow(Object[] values) {
        if (values.length != names.length) throw new IllegalArgumentException("columnNames.length = " + names.length + ", columnValues.length = " + values.length);
        rows.add(values.clone());
    }

    public void addRow(Iterable<?> values) {
        ArrayList<Object> row = new ArrayList<>();
        for (Object one : values) row.add(one);
        addRow(row.toArray());
    }

    private static Number number(Object value) { return value instanceof Number ? (Number) value : value == null ? (Number) 0 : Double.valueOf(value.toString()); }
    public int getCount() { return rows.size(); }
    public String[] getColumnNames() { return names; }
    public String getString(int column) { return at(column) == null ? null : at(column).toString(); }
    public short getShort(int column) { Object value = at(column); return value instanceof String ? Short.parseShort((String) value) : number(value).shortValue(); }
    public int getInt(int column) { Object value = at(column); return value instanceof String ? Integer.parseInt((String) value) : number(value).intValue(); }
    public long getLong(int column) { Object value = at(column); return value instanceof String ? Long.parseLong((String) value) : number(value).longValue(); }
    public float getFloat(int column) { return number(at(column)).floatValue(); }
    public double getDouble(int column) { return number(at(column)).doubleValue(); }
    public byte[] getBlob(int column) { return (byte[]) at(column); }
    public int getType(int column) { return CursorWindow.petrelType(at(column)); }
    public boolean isNull(int column) { return at(column) == null; }
}
