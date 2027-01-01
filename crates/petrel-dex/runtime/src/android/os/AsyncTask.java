// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public abstract class AsyncTask<Params, Progress, Result> {
    public enum Status { PENDING, RUNNING, FINISHED }

    public static final Executor THREAD_POOL_EXECUTOR = Executors.newFixedThreadPool(4);
    public static final Executor SERIAL_EXECUTOR = Executors.newSingleThreadExecutor();

    private final Handler main = new Handler(Looper.getMainLooper());
    private Status status = Status.PENDING;
    private boolean cancelled;
    private FutureTask<Result> future;

    protected abstract Result doInBackground(Params... params);
    protected void onPreExecute() {}
    protected void onPostExecute(Result result) {}
    protected void onProgressUpdate(Progress... values) {}
    protected void onCancelled() {}
    protected void onCancelled(Result result) { onCancelled(); }

    public final Status getStatus() { return status; }
    public final boolean isCancelled() { return cancelled; }
    public final AsyncTask<Params, Progress, Result> execute(Params... params) { return executeOnExecutor(SERIAL_EXECUTOR, params); }
    public static void execute(Runnable task) { SERIAL_EXECUTOR.execute(task); }

    public final AsyncTask<Params, Progress, Result> executeOnExecutor(Executor executor, Params... params) {
        if (status == Status.RUNNING) throw new IllegalStateException("Cannot execute task: the task is already running.");
        if (status == Status.FINISHED) throw new IllegalStateException("Cannot execute task: the task has already been executed (a task can be executed only once)");
        status = Status.RUNNING;
        onPreExecute();
        future = new FutureTask<Result>(() -> doInBackground(params)) {
            protected void done() {
                Result result = null;
                try {
                    result = get();
                } catch (InterruptedException | CancellationException e) {
                    cancelled = true;
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    main.post(() -> {
                        throw new RuntimeException("An error occurred while executing doInBackground()", cause);
                    });
                    return;
                }
                Result value = result;
                main.post(() -> finish(value));
            }
        };
        executor.execute(future);
        return this;
    }

    private void finish(Result result) {
        if (cancelled) onCancelled(result);
        else onPostExecute(result);
        status = Status.FINISHED;
    }

    public final boolean cancel(boolean interrupt) {
        cancelled = true;
        return future != null && future.cancel(interrupt);
    }

    public final Result get() throws InterruptedException, ExecutionException { return future.get(); }

    public final Result get(long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        return future.get(time, unit);
    }

    protected final void publishProgress(Progress... values) {
        if (!cancelled) main.post(() -> onProgressUpdate(values));
    }
}
