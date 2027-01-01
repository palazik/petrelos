// SPDX-License-Identifier: GPL-3.0-or-later
package android.database.sqlite;

public abstract class SQLiteClosable implements java.io.Closeable {
    protected boolean mTrackClosure;
    private int users = 1;

    protected abstract void onAllReferencesReleased();
    protected void onAllReferencesReleasedFromContainer() { onAllReferencesReleased(); }

    public void acquireReference() {
        synchronized (this) {
            if (users <= 0) throw new IllegalStateException("attempt to re-open an already-closed object: " + this);
            users++;
        }
    }

    private boolean release() {
        synchronized (this) {
            return --users == 0;
        }
    }

    public void releaseReference() { if (release()) onAllReferencesReleased(); }
    public void releaseReferenceFromContainer() { if (release()) onAllReferencesReleasedFromContainer(); }

    /** Closing twice does no harm. */
    public void close() {
        synchronized (this) {
            if (petrelClosed) return;
            petrelClosed = true;
        }
        releaseReference();
    }

    private boolean petrelClosed;
}
