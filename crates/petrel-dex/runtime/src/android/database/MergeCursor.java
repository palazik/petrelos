// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

public class MergeCursor extends AbstractCursor {
    private final Cursor[] all;
    private Cursor now;
    private final DataSetObserver observer = new DataSetObserver() {
        public void onChanged() { mPos = -1; }
        public void onInvalidated() { mPos = -1; }
    };

    public MergeCursor(Cursor[] all) {
        this.all = all;
        now = all[0];
        for (Cursor one : all) if (one != null) one.registerDataSetObserver(observer);
    }

    public int getCount() {
        int out = 0;
        for (Cursor one : all) if (one != null) out += one.getCount();
        return out;
    }

    public boolean onMove(int oldPosition, int newPosition) {
        now = null;
        int start = 0;
        for (Cursor one : all) {
            if (one == null) continue;
            if (newPosition < start + one.getCount()) {
                now = one;
                break;
            }
            start += one.getCount();
        }
        return now != null && now.moveToPosition(newPosition - start);
    }

    public String getString(int column) { return now.getString(column); }
    public short getShort(int column) { return now.getShort(column); }
    public int getInt(int column) { return now.getInt(column); }
    public long getLong(int column) { return now.getLong(column); }
    public float getFloat(int column) { return now.getFloat(column); }
    public double getDouble(int column) { return now.getDouble(column); }
    public int getType(int column) { return now.getType(column); }
    public boolean isNull(int column) { return now.isNull(column); }
    public byte[] getBlob(int column) { return now.getBlob(column); }
    public String[] getColumnNames() { return now != null ? now.getColumnNames() : new String[0]; }

    public void close() {
        for (Cursor one : all) if (one != null) one.close();
        super.close();
    }

    public void registerContentObserver(ContentObserver observer) { for (Cursor one : all) if (one != null) one.registerContentObserver(observer); }
    public void unregisterContentObserver(ContentObserver observer) { for (Cursor one : all) if (one != null) one.unregisterContentObserver(observer); }

    public boolean requery() {
        boolean out = true;
        for (Cursor one : all) if (one != null) out &= one.requery();
        return out;
    }
}
