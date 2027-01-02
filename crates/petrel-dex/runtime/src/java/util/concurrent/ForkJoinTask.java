// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.RandomAccess;

public abstract class ForkJoinTask<V> implements Future<V>, java.io.Serializable {
    private static final int NORMAL = 1, BROKEN = 2, CANCELLED = 3;
    private volatile int state;
    private Throwable error;
    private short tag;

    static final class Plain<T> extends ForkJoinTask<T> implements RunnableFuture<T> {
        private final Runnable task;
        private final Callable<? extends T> call;
        private final boolean loud;
        private T result;

        Plain(Runnable task, T result, boolean loud) {
            this.task = java.util.Objects.requireNonNull(task);
            this.result = result;
            this.loud = loud;
            call = null;
        }

        Plain(Callable<? extends T> call) {
            this.call = java.util.Objects.requireNonNull(call);
            task = null;
            loud = false;
        }

        public T getRawResult() { return result; }
        protected void setRawResult(T value) { result = value; }
        public void run() { invoke(); }

        protected boolean exec() {
            if (task != null) {
                try {
                    task.run();
                } catch (Throwable e) {
                    Thread me = Thread.currentThread();
                    if (loud && me.getUncaughtExceptionHandler() != null) me.getUncaughtExceptionHandler().uncaughtException(me, e);
                    throw e;
                }
                return true;
            }
            try {
                result = call.call();
                return true;
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    public ForkJoinTask() {}

    public abstract V getRawResult();
    protected abstract void setRawResult(V value);
    protected abstract boolean exec();

    private synchronized void end(int how, Throwable why) {
        if (state != 0) return;
        error = why;
        state = how;
        notifyAll();
    }

    void petrelRun() {
        if (state != 0) return;
        try {
            if (exec()) end(NORMAL, null);
        } catch (Throwable e) {
            end(BROKEN, e);
            petrelBroken(e);
        }
    }

    void petrelBroken(Throwable e) {}

    private static ForkJoinPool here() {
        Thread me = Thread.currentThread();
        return me instanceof ForkJoinWorkerThread ? ((ForkJoinWorkerThread) me).pool : null;
    }

    public final ForkJoinTask<V> fork() {
        ForkJoinPool pool = here();
        (pool == null ? ForkJoinPool.commonPool() : pool).add(this);
        return this;
    }

    /** Does this one if nobody began it, then other parts, and only then waits. */
    private boolean await(long end, boolean stops) throws InterruptedException {
        ForkJoinPool pool = here();
        if (state == 0 && (pool == null ? ForkJoinPool.commonPool() : pool).drop(this)) petrelRun();
        boolean hurt = false;
        while (state == 0) {
            if (stops && Thread.interrupted()) throw new InterruptedException();
            long rest = end == 0 ? 0 : end - System.nanoTime();
            if (end != 0 && rest <= 0) return false;
            ForkJoinTask<?> other = pool == null ? null : pool.take(true);
            if (other != null) {
                other.petrelRun();
                continue;
            }
            synchronized (this) {
                if (state != 0) break;
                try {
                    // A part that comes later may be the one that everything waits for.
                    wait(pool != null ? 2 : end == 0 ? 0 : Math.max(1, rest / 1000000));
                } catch (InterruptedException e) {
                    if (stops) throw e;
                    hurt = true;
                }
            }
        }
        if (hurt) Thread.currentThread().interrupt();
        return true;
    }

    private void calm() {
        try {
            await(0, false);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked") private static <T extends Throwable> void raise(Throwable e) throws T { throw (T) e; }

    private V report() {
        if (state == CANCELLED) throw new CancellationException();
        if (state == BROKEN) ForkJoinTask.<RuntimeException>raise(error);
        return getRawResult();
    }

    public final V join() { calm(); return report(); }
    public final V invoke() { petrelRun(); return join(); }
    public final void quietlyJoin() { calm(); }
    public final void quietlyInvoke() { petrelRun(); calm(); }

    private V answer() throws ExecutionException {
        if (state == CANCELLED) throw new CancellationException();
        if (state == BROKEN) throw new ExecutionException(error);
        return getRawResult();
    }

    public final V get() throws InterruptedException, ExecutionException { await(0, true); return answer(); }

    public final V get(long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        if (!await(until(time, unit), true)) throw new TimeoutException();
        return answer();
    }

    public static void invokeAll(ForkJoinTask<?> a, ForkJoinTask<?> b) { invokeAll(java.util.Arrays.asList(a, b)); }
    public static void invokeAll(ForkJoinTask<?>... all) { invokeAll(java.util.Arrays.asList(all)); }

    public static <T extends ForkJoinTask<?>> Collection<T> invokeAll(Collection<T> all) {
        List<T> list = new ArrayList<>(all);
        for (int i = 1; i < list.size(); i++) list.get(i).fork();
        if (!list.isEmpty()) list.get(0).petrelRun();
        for (T one : list) ((ForkJoinTask<?>) one).join();
        return all;
    }

    public boolean cancel(boolean hard) { end(CANCELLED, null); return state == CANCELLED; }
    public final boolean isDone() { return state != 0; }
    public final boolean isCancelled() { return state == CANCELLED; }
    public final boolean isCompletedAbnormally() { return state > NORMAL; }
    public final boolean isCompletedNormally() { return state == NORMAL; }
    public final Throwable getException() { return state == CANCELLED ? new CancellationException() : error; }
    public void completeExceptionally(Throwable e) { end(BROKEN, e instanceof RuntimeException || e instanceof Error ? e : new RuntimeException(e)); }

    public void complete(V value) {
        try {
            setRawResult(value);
        } catch (Throwable e) {
            end(BROKEN, e);
            return;
        }
        end(NORMAL, null);
    }

    public final void quietlyComplete() { end(NORMAL, null); }
    public static void helpQuiesce() { ForkJoinPool pool = here(); for (ForkJoinTask<?> one; pool != null && (one = pool.take(true)) != null; ) one.petrelRun(); }
    public void reinitialize() { state = 0; error = null; }
    public static ForkJoinPool getPool() { return here(); }
    public static boolean inForkJoinPool() { return here() != null; }
    public boolean tryUnfork() { ForkJoinPool pool = here(); return (pool == null ? ForkJoinPool.commonPool() : pool).drop(this); }
    public static int getQueuedTaskCount() { ForkJoinPool pool = here(); return pool == null ? 0 : (int) pool.getQueuedTaskCount(); }
    public static int getSurplusQueuedTaskCount() { return Math.max(0, getQueuedTaskCount() - 1); }
    public final short getForkJoinTaskTag() { return tag; }

    public final synchronized short setForkJoinTaskTag(short now) {
        short old = tag;
        tag = now;
        return old;
    }

    public final synchronized boolean compareAndSetForkJoinTaskTag(short from, short to) {
        if (tag != from) return false;
        tag = to;
        return true;
    }

    public static ForkJoinTask<?> adapt(Runnable task) { return new Plain<Void>(task, null, false); }
    public static <T> ForkJoinTask<T> adapt(Runnable task, T result) { return new Plain<>(task, result, false); }
    public static <T> ForkJoinTask<T> adapt(Callable<? extends T> task) { return new Plain<>(task); }
    public final boolean quietlyJoin(long time, TimeUnit unit) throws InterruptedException { return await(until(time, unit), true); }

    public final boolean quietlyJoinUninterruptibly(long time, TimeUnit unit) {
        try {
            return await(until(time, unit), false);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private static long until(long time, TimeUnit unit) {
        long end = System.nanoTime() + Math.min(Math.max(0, unit.toNanos(time)), Long.MAX_VALUE / 2);
        return end == 0 ? 1 : end;
    }

    public State state() { return state == 0 ? State.RUNNING : state == NORMAL ? State.SUCCESS : state == BROKEN ? State.FAILED : State.CANCELLED; }
    protected static ForkJoinTask<?> pollNextLocalTask() { ForkJoinPool pool = here(); return pool == null ? null : pool.take(!pool.getAsyncMode()); }
    protected static ForkJoinTask<?> pollTask() { return pollNextLocalTask(); }
    protected static ForkJoinTask<?> pollSubmission() { ForkJoinPool pool = here(); return pool == null ? null : pool.take(false); }
    protected static ForkJoinTask<?> peekNextLocalTask() { ForkJoinPool pool = here(); return pool == null ? null : pool.look(); }
    public static <T> ForkJoinTask<T> adaptInterruptible(Callable<? extends T> task) { return new Plain<>(task); }
}
