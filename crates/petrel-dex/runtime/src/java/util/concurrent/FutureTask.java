// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class FutureTask<V> implements RunnableFuture<V> {
    private static final int WAITING = 0, RUNNING = 1, DONE = 2, FAILED = 3, CANCELLED = 4;

    private Callable<V> task;
    private int state;
    private V result;
    private Throwable error;
    private Thread runner;

    public FutureTask(Callable<V> task) { this.task = java.util.Objects.requireNonNull(task); }
    public FutureTask(Runnable task, V result) { this(Executors.callable(task, result)); }

    protected void done() {}

    private boolean finish(int state, V result, Throwable error) {
        synchronized (this) {
            if (this.state >= DONE) return false;
            this.state = state;
            this.result = result;
            this.error = error;
            // What it did may hold a lot, and nobody needs it any more.
            task = null;
            notifyAll();
        }
        done();
        return true;
    }

    protected void set(V result) { finish(DONE, result, null); }
    protected void setException(Throwable error) { finish(FAILED, null, error); }

    private synchronized Callable<V> start() {
        if (state != WAITING) return null;
        state = RUNNING;
        runner = Thread.currentThread();
        return task;
    }

    private synchronized void rest() { runner = null; }

    public void run() {
        Callable<V> task = start();
        if (task == null) return;
        try {
            V value;
            try {
                value = task.call();
            } catch (Throwable e) {
                setException(e);
                return;
            }
            set(value);
        } finally {
            rest();
        }
    }

    protected boolean runAndReset() {
        Callable<V> task = start();
        if (task == null) return false;
        try {
            task.call();
            synchronized (this) {
                if (state != RUNNING) return false;
                state = WAITING;
                return true;
            }
        } catch (Throwable e) {
            setException(e);
            return false;
        } finally {
            rest();
        }
    }

    public boolean cancel(boolean interrupt) {
        synchronized (this) {
            if (state >= DONE) return false;
            if (interrupt && runner != null) runner.interrupt();
        }
        return finish(CANCELLED, null, null);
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

    public String toString() {
        String how;
        synchronized (this) {
            how = state == DONE ? "[Completed normally]" : state == FAILED ? "[Completed exceptionally: " + error + "]" : state == CANCELLED ? "[Cancelled]" : null;
        }
        Callable<V> task = this.task;
        return super.toString() + (how != null ? how : task == null ? "[Not completed]" : "[Not completed, task = " + task + "]");
    }
}
