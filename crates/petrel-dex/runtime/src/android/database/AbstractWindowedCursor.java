// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

public abstract class AbstractWindowedCursor extends AbstractCursor {
    protected CursorWindow mWindow;

    public byte[] getBlob(int column) { checkPosition(); return mWindow.getBlob(mPos, column); }
    public String getString(int column) { checkPosition(); return mWindow.getString(mPos, column); }
    public void copyStringToBuffer(int column, CharArrayBuffer buffer) { checkPosition(); mWindow.copyStringToBuffer(mPos, column, buffer); }
    public short getShort(int column) { checkPosition(); return mWindow.getShort(mPos, column); }
    public int getInt(int column) { checkPosition(); return mWindow.getInt(mPos, column); }
    public long getLong(int column) { checkPosition(); return mWindow.getLong(mPos, column); }
    public float getFloat(int column) { checkPosition(); return mWindow.getFloat(mPos, column); }
    public double getDouble(int column) { checkPosition(); return mWindow.getDouble(mPos, column); }
    public boolean isNull(int column) { checkPosition(); return mWindow.isNull(mPos, column); }
    public boolean isBlob(int column) { return getType(column) == FIELD_TYPE_BLOB; }
    public boolean isString(int column) { return getType(column) == FIELD_TYPE_STRING; }
    public boolean isLong(int column) { return getType(column) == FIELD_TYPE_INTEGER; }
    public boolean isFloat(int column) { return getType(column) == FIELD_TYPE_FLOAT; }
    public int getType(int column) { checkPosition(); return mWindow.getType(mPos, column); }

    protected void checkPosition() {
        super.checkPosition();
        if (mWindow == null) throw new StaleDataException("Attempting to access a closed CursorWindow.Most probable cause: cursor is deactivated prior to calling this method.");
    }

    public CursorWindow getWindow() { return mWindow; }
    public void setWindow(CursorWindow window) { mWindow = window; }
    public boolean hasWindow() { return mWindow != null; }
}
