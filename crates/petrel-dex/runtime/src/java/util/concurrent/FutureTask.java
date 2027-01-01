// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class FutureTask<V> implements RunnableFuture<V> {
    private static final int WAITING = 0, RUNNING = 1, DONE = 2, FAILED = 3, CANCELLED = 4;

    private final Callable<V> task;
    private int state;
    private V result;
    private Throwable error;
    private Thread runner;

    public FutureTask(Callable<V> task) {
        this.task = java.util.Objects.requireNonNull(task);
    }

    public FutureTask(Runnable task, V result) {
        this(Executors.callable(task, result));
    }

    protected void done() {}

    private void finish(int state, V result, Throwable error) {
        synchronized (this) {
            if (this.state >= DONE) return;
            this.state = state;
            this.result = result;
            this.error = error;
            notifyAll();
        }
        done();
    }

    protected void set(V result) { finish(DONE, result, null); }
    protected void setException(Throwable error) { finish(FAILED, null, error); }

    private synchronized boolean start() {
        if (state != WAITING) return false;
        state = RUNNING;
        runner = Thread.currentThread();
        return true;
    }

    public void run() {
        if (!start()) return;
        try {
            set(task.call());
        } catch (Throwable e) {
            setException(e);
        } finally {
            runner = null;
        }
    }

    protected boolean runAndReset() {
        if (!start()) return false;
        try {
            task.call();
            synchronized (this) {
                if (state == RUNNING) state = WAITING;
            }
        } catch (Throwable e) {
            setException(e);
        }
        return state == WAITING;
    }

    public boolean cancel(boolean interrupt) {
        Thread runner = this.runner;
        if (state >= DONE) return false;
        finish(CANCELLED, null, null);
        if (interrupt && runner != null) runner.interrupt();
        return true;
    }

    public boolean isCancelled() { return state == CANCELLED; }
    public boolean isDone() { return state >= DONE; }

    private V report() throws ExecutionException {
        if (state == CANCELLED) throw new CancellationException();
        if (state == FAILED) throw new ExecutionException(error);
        return result;
    }

    public synchronized V get() throws InterruptedException, ExecutionException {
        while (state < DONE) wait();
        return report();
    }

    public synchronized V get(long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        long end = unit.petrelEnd(time);
        while (state < DONE) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) throw new TimeoutException();
            wait(left);
        }
        return report();
    }
}
