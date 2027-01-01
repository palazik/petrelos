// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

import android.database.AbstractWindowedCursor;
import android.database.CharArrayBuffer;
import android.database.CursorWindow;
import java.util.ArrayList;
import java.util.HashMap;

/** The question is asked when somebody first wants to see the answer. All rows come at once. */
public class SQLiteCursor extends AbstractWindowedCursor {
    private final SQLiteCursorDriver driver;
    private final SQLiteQuery query;
    private String[] names;
    private ArrayList<Object[]> rows;
    private Object[] row;
    private HashMap<String, Integer> places;

    @Deprecated
    public SQLiteCursor(SQLiteDatabase db, SQLiteCursorDriver driver, String editTable, SQLiteQuery query) {
        this(driver, editTable, query);
    }

    public SQLiteCursor(SQLiteCursorDriver driver, String editTable, SQLiteQuery query) {
        if (query == null) throw new IllegalArgumentException("query object cannot be null");
        this.driver = driver;
        this.query = query;
        names = query.db.engine().names(query.sql);
    }

    public SQLiteDatabase getDatabase() { return query.db; }

    private void ask() {
        if (rows != null) return;
        if (isClosed()) throw new IllegalStateException("attempt to re-open an already-closed object: " + query);
        petrel.sql.Database.Answer out = query.ask();
        names = out.names;
        rows = out.rows;
    }

    public int getCount() {
        ask();
        return rows.size();
    }

    public String[] getColumnNames() {
        if (names.length == 0) ask();
        return names;
    }

    public int getColumnIndex(String name) {
        if (places == null) {
            places = new HashMap<>();
            String[] all = getColumnNames();
            for (int i = all.length - 1; i >= 0; i--) places.put(all[i], i);
        }
        Integer out = places.get(name);
        if (out != null) return out;
        // Some ask for "table.column".
        int dot = name.lastIndexOf('.');
        if (dot >= 0) name = name.substring(dot + 1);
        String[] all = getColumnNames();
        for (int i = 0; i < all.length; i++) if (all[i].equalsIgnoreCase(name)) return i;
        return -1;
    }

    public boolean onMove(int from, int to) {
        ask();
        row = to >= 0 && to < rows.size() ? rows.get(to) : null;
        // A window is there only for those who look into it.
        if (mWindow != null) fillWindow(to, mWindow);
        return true;
    }

    private Object at(int column) {
        Object[] row = this.row;
        if (row == null || mClosed) {
            if (mClosed) throw new android.database.StaleDataException("Attempting to access a closed CursorWindow.Most probable cause: cursor is deactivated prior to calling this method.");
            checkPosition();
        }
        if (column < 0 || column >= row.length) throw new IllegalStateException("Couldn't read row " + mPos + ", col " + column + " from CursorWindow.  Make sure the Cursor is initialized correctly before accessing data from it.");
        return row[column];
    }

    protected void checkPosition() { if (mPos < 0 || mPos >= getCount()) throw new android.database.CursorIndexOutOfBoundsException("Index " + mPos + " requested, with a size of " + getCount()); }
    public byte[] getBlob(int column) { return CursorWindow.petrelBlob(at(column)); }
    public String getString(int column) { return CursorWindow.petrelText(at(column)); }
    public short getShort(int column) { return (short) getLong(column); }
    public int getInt(int column) { return (int) getLong(column); }
    public long getLong(int column) { return CursorWindow.petrelNumber(at(column)).longValue(); }
    public float getFloat(int column) { return (float) getDouble(column); }
    public double getDouble(int column) { return CursorWindow.petrelNumber(at(column)).doubleValue(); }
    public boolean isNull(int column) { return at(column) == null; }
    public int getType(int column) { return CursorWindow.petrelType(at(column)); }

    public void copyStringToBuffer(int column, CharArrayBuffer buffer) {
        String text = getString(column);
        buffer.data = text == null ? new char[0] : text.toCharArray();
        buffer.sizeCopied = buffer.data.length;
    }

    public CursorWindow getWindow() {
        if (mWindow == null && !mClosed) {
            mWindow = new CursorWindow(query.sql);
            fillWindow(Math.max(0, mPos), mWindow);
        }
        return mWindow;
    }

    public boolean hasWindow() { return mWindow != null; }
    public void setWindow(CursorWindow window) { super.setWindow(window); }
    public void setSelectionArguments(String[] args) { driver.setBindArguments(args); }
    public void setFillWindowForwardOnly(boolean forward) {}

    public void deactivate() {
        super.deactivate();
        driver.cursorDeactivated();
    }

    public void close() {
        super.close();
        synchronized (this) {
            query.close();
            driver.cursorClosed();
        }
        rows = null;
        row = null;
    }

    public boolean requery() {
        if (isClosed() || !query.db.isOpen()) return false;
        mPos = -1;
        row = null;
        rows = null;
        driver.cursorRequeried(this);
        try {
            return super.requery();
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
