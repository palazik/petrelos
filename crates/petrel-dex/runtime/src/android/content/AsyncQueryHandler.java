// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;
import java.lang.ref.WeakReference;

/** Asks a provider in another thread and tells the answer in this one. */
public abstract class AsyncQueryHandler extends Handler {
    protected static final class WorkerArgs {
        public Uri uri;
        public Handler handler;
        public String[] projection;
        public String selection;
        public String[] selectionArgs;
        public String orderBy;
        public Object result;
        public Object cookie;
        public ContentValues values;
    }

    private static final int QUERY = 1, INSERT = 2, UPDATE = 3, DELETE = 4;
    private static Looper looper;

    protected class WorkerHandler extends Handler {
        public WorkerHandler(Looper looper) {
            super(looper);
        }

        public void handleMessage(Message message) {
            ContentResolver resolver = AsyncQueryHandler.this.resolver.get();
            if (resolver == null) return;
            WorkerArgs args = (WorkerArgs) message.obj;
            switch (message.arg1) {
                case QUERY:
                    try {
                        Cursor cursor = resolver.query(args.uri, args.projection, args.selection, args.selectionArgs, args.orderBy);
                        if (cursor != null) cursor.getCount();
                        args.result = cursor;
                    } catch (Exception e) {
                        args.result = null;
                    }
                    break;
                case INSERT: args.result = resolver.insert(args.uri, args.values); break;
                case UPDATE: args.result = resolver.update(args.uri, args.values, args.selection, args.selectionArgs); break;
                case DELETE: args.result = resolver.delete(args.uri, args.selection, args.selectionArgs); break;
            }
            args.handler.obtainMessage(message.what, message.arg1, 0, args).sendToTarget();
        }
    }

    private final WeakReference<ContentResolver> resolver;
    private final Handler worker;

    public AsyncQueryHandler(ContentResolver resolver) {
        this.resolver = new WeakReference<>(resolver);
        synchronized (AsyncQueryHandler.class) {
            if (looper == null) {
                HandlerThread thread = new HandlerThread("AsyncQueryWorker");
                thread.start();
                looper = thread.getLooper();
            }
        }
        worker = createHandler(looper);
    }

    protected Handler createHandler(Looper looper) { return new WorkerHandler(looper); }

    private void start(int kind, int token, Object cookie, Uri uri, String[] columns, ContentValues values, String where, String[] whereArgs, String order) {
        WorkerArgs args = new WorkerArgs();
        args.handler = this;
        args.uri = uri;
        args.projection = columns;
        args.values = values;
        args.selection = where;
        args.selectionArgs = whereArgs;
        args.orderBy = order;
        args.cookie = cookie;
        worker.obtainMessage(token, kind, 0, args).sendToTarget();
    }

    public void startQuery(int token, Object cookie, Uri uri, String[] columns, String where, String[] args, String order) { start(QUERY, token, cookie, uri, columns, null, where, args, order); }
    public final void cancelOperation(int token) { worker.removeMessages(token); }
    public final void startInsert(int token, Object cookie, Uri uri, ContentValues values) { start(INSERT, token, cookie, uri, null, values, null, null, null); }
    public final void startUpdate(int token, Object cookie, Uri uri, ContentValues values, String where, String[] args) { start(UPDATE, token, cookie, uri, null, values, where, args, null); }
    public final void startDelete(int token, Object cookie, Uri uri, String where, String[] args) { start(DELETE, token, cookie, uri, null, null, where, args, null); }

    protected void onQueryComplete(int token, Object cookie, Cursor cursor) {}
    protected void onInsertComplete(int token, Object cookie, Uri uri) {}
    protected void onUpdateComplete(int token, Object cookie, int result) {}
    protected void onDeleteComplete(int token, Object cookie, int result) {}

    public void handleMessage(Message message) {
        WorkerArgs args = (WorkerArgs) message.obj;
        switch (message.arg1) {
            case QUERY: onQueryComplete(message.what, args.cookie, (Cursor) args.result); break;
            case INSERT: onInsertComplete(message.what, args.cookie, (Uri) args.result); break;
            case UPDATE: onUpdateComplete(message.what, args.cookie, (Integer) args.result); break;
            case DELETE: onDeleteComplete(message.what, args.cookie, (Integer) args.result); break;
        }
    }
}
