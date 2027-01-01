// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.AsyncTask;
import android.os.Handler;
import android.os.OperationCanceledException;
import android.os.SystemClock;

/** Loads in another thread. */
public abstract class AsyncTaskLoader<D> extends Loader<D> {
    private final class Task extends AsyncTask<Void, Void, D> implements Runnable {
        boolean waiting;

        protected D doInBackground(Void... nothing) {
            try {
                return AsyncTaskLoader.this.onLoadInBackground();
            } catch (OperationCanceledException e) {
                if (!isCancelled()) throw e;
                return null;
            }
        }

        protected void onPostExecute(D data) { complete(this, data); }
        protected void onCancelled(D data) { canceled(this, data); }

        public void run() {
            waiting = false;
            executePendingTask();
        }
    }

    private volatile Task task, canceling;
    private long throttle, last = -10000;
    private Handler handler;

    public AsyncTaskLoader(Context context) {
        super(context);
    }

    public void setUpdateThrottle(long millis) {
        throttle = millis;
        if (millis != 0) handler = new Handler();
    }

    protected void onForceLoad() {
        super.onForceLoad();
        cancelLoad();
        task = new Task();
        executePendingTask();
    }

    protected boolean onCancelLoad() {
        if (task == null) return false;
        if (!isStarted()) onContentChanged();
        if (canceling != null) {
            // One is still on its way out, so the new one never starts.
            drop();
            return false;
        }
        if (task.waiting) {
            drop();
            return false;
        }
        boolean canceled = task.cancel(false);
        if (canceled) {
            canceling = task;
            cancelLoadInBackground();
        }
        task = null;
        return canceled;
    }

    private void drop() {
        if (task.waiting) handler.removeCallbacks(task);
        task.waiting = false;
        task = null;
    }

    public void onCanceled(D data) {}

    private void executePendingTask() {
        if (canceling != null || task == null) return;
        if (task.waiting) {
            task.waiting = false;
            handler.removeCallbacks(task);
        }
        long now = SystemClock.uptimeMillis();
        if (throttle > 0 && now < last + throttle) {
            task.waiting = true;
            handler.postAtTime(task, last + throttle);
            return;
        }
        task.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    private void canceled(Task which, D data) {
        onCanceled(data);
        if (canceling != which) return;
        rollbackContentChanged();
        last = SystemClock.uptimeMillis();
        canceling = null;
        deliverCancellation();
        executePendingTask();
    }

    private void complete(Task which, D data) {
        if (task != which) {
            canceled(which, data);
        } else if (isAbandoned()) {
            onCanceled(data);
        } else {
            commitContentChanged();
            last = SystemClock.uptimeMillis();
            task = null;
            deliverResult(data);
        }
    }

    public abstract D loadInBackground();
    protected D onLoadInBackground() { return loadInBackground(); }
    public void cancelLoadInBackground() {}
    public boolean isLoadInBackgroundCanceled() { return canceling != null; }
}
