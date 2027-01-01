// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;

public class CursorLoader extends AsyncTaskLoader<Cursor> {
    private final ForceLoadContentObserver observer = new ForceLoadContentObserver();
    private Uri uri;
    private String[] columns, args;
    private String where, order;
    private Cursor cursor;
    private CancellationSignal signal;

    public CursorLoader(Context context) {
        super(context);
    }

    public CursorLoader(Context context, Uri uri, String[] columns, String where, String[] args, String order) {
        super(context);
        this.uri = uri;
        this.columns = columns;
        this.where = where;
        this.args = args;
        this.order = order;
    }

    public Cursor loadInBackground() {
        synchronized (this) {
            if (isLoadInBackgroundCanceled()) throw new OperationCanceledException();
            signal = new CancellationSignal();
        }
        try {
            Cursor out = getContext().getContentResolver().query(uri, columns, where, args, order, signal);
            if (out != null) {
                out.getCount();
                out.registerContentObserver(observer);
            }
            return out;
        } finally {
            synchronized (this) {
                signal = null;
            }
        }
    }

    public void cancelLoadInBackground() {
        synchronized (this) {
            if (signal != null) signal.cancel();
        }
    }

    private static void close(Cursor cursor) { if (cursor != null && !cursor.isClosed()) cursor.close(); }

    public void deliverResult(Cursor cursor) {
        if (isReset()) {
            close(cursor);
            return;
        }
        Cursor old = this.cursor;
        this.cursor = cursor;
        if (isStarted()) super.deliverResult(cursor);
        if (old != cursor) close(old);
    }

    protected void onStartLoading() {
        if (cursor != null) deliverResult(cursor);
        if (takeContentChanged() || cursor == null) forceLoad();
    }

    protected void onStopLoading() { cancelLoad(); }
    public void onCanceled(Cursor cursor) { close(cursor); }

    protected void onReset() {
        super.onReset();
        onStopLoading();
        close(cursor);
        cursor = null;
    }

    public Uri getUri() { return uri; }
    public void setUri(Uri uri) { this.uri = uri; }
    public String[] getProjection() { return columns; }
    public void setProjection(String[] columns) { this.columns = columns; }
    public String getSelection() { return where; }
    public void setSelection(String where) { this.where = where; }
    public String[] getSelectionArgs() { return args; }
    public void setSelectionArgs(String[] args) { this.args = args; }
    public String getSortOrder() { return order; }
    public void setSortOrder(String order) { this.order = order; }
}
