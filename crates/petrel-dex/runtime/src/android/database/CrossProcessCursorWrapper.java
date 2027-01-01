// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

public class CrossProcessCursorWrapper extends CursorWrapper implements CrossProcessCursor {
    public CrossProcessCursorWrapper(Cursor cursor) {
        super(cursor);
    }

    public void fillWindow(int position, CursorWindow window) {
        if (mCursor instanceof CrossProcessCursor) ((CrossProcessCursor) mCursor).fillWindow(position, window);
        else DatabaseUtils.cursorFillWindow(mCursor, position, window);
    }

    public CursorWindow getWindow() { return mCursor instanceof CrossProcessCursor ? ((CrossProcessCursor) mCursor).getWindow() : null; }
    public boolean onMove(int oldPosition, int newPosition) { return !(mCursor instanceof CrossProcessCursor) || ((CrossProcessCursor) mCursor).onMove(oldPosition, newPosition); }
}
