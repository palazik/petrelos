// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Threads for tasks that split themselves. One that waits for a part does other parts meanwhile. */
public class ForkJoinPool extends AbstractExecutorService {
    public interface ForkJoinWorkerThreadFactory { ForkJoinWorkerThread newThread(ForkJoinPool pool); }

    public interface ManagedBlocker {
        boolean block() throws InterruptedException;
        boolean isReleasable();
    }

    public static final ForkJoinWorkerThreadFactory defaultForkJoinWorkerThreadFactory = pool -> new ForkJoinWorkerThread(pool) {};
    private static ForkJoinPool common;
    private static int pools;

    private final int size;
    private final ForkJoinWorkerThreadFactory factory;
    private final Thread.UncaughtExceptionHandler handler;
    private final boolean first;
    private final String name;
    private final ArrayDeque<ForkJoinTask<?>> tasks = new ArrayDeque<>();
    private int threads, idle, born;
    private boolean closed, stopped;

    public ForkJoinPool() { this(Runtime.getRuntime().availableProcessors()); }
    public ForkJoinPool(int size) { this(size, defaultForkJoinWorkerThreadFactory, null, false); }

    public ForkJoinPool(int size, ForkJoinWorkerThreadFactory factory, Thread.UncaughtExceptionHandler handler, boolean async) {
        if (size <= 0 || size > 0x7fff) throw new IllegalArgumentException();
        if (factory == null) throw new NullPointerException();
        this.size = Math.min(size, 8);
        this.factory = factory;
        this.handler = handler;
        first = async;
        synchronized (ForkJoinPool.class) { name = "ForkJoinPool-" + ++pools + "-worker-"; }
    }

    private ForkJoinPool(String name) {
        size = Math.max(1, getCommonPoolParallelism());
        factory = defaultForkJoinWorkerThreadFactory;
        handler = null;
        first = true;
        this.name = name;
    }

    public static synchronized ForkJoinPool commonPool() { return common == null ? common = new ForkJoinPool("ForkJoinPool.commonPool-worker-") : common; }
    public static int getCommonPoolParallelism() { return Math.max(1, Runtime.getRuntime().availableProcessors() - 1); }

    void add(ForkJoinTask<?> task) {
        boolean more;
        synchronized (tasks) {
            if (closed) throw new RejectedExecutionException();
            tasks.add(task);
            more = idle < tasks.size() && threads < size;
            if (more) threads++;
            else tasks.notify();
        }
        if (!more) return;
        ForkJoinWorkerThread thread = factory.newThread(this);
        if (thread == null) {
            synchronized (tasks) { threads--; }
            return;
        }
        if (factory == defaultForkJoinWorkerThreadFactory) thread.setName(name + ++born);
        if (handler != null) thread.setUncaughtExceptionHandler(handler);
        thread.start();
    }

    ForkJoinTask<?> take(boolean newest) { synchronized (tasks) { return newest ? tasks.pollLast() : tasks.pollFirst(); } }
    boolean drop(ForkJoinTask<?> task) { synchronized (tasks) { return tasks.removeLastOccurrence(task); } }

    void work() {
        while (true) {
            ForkJoinTask<?> task;
            synchronized (tasks) {
                task = first ? tasks.pollFirst() : tasks.pollLast();
                if (task == null) {
                    if (closed) return;
                    idle++;
                    try {
                        tasks.wait(10000);
                    } catch (InterruptedException e) {
                        if (stopped) return;
                    } finally {
                        idle--;
                    }
                    if (tasks.isEmpty() && !closed) {
                        // Nothing to do for a while: this thread goes, and another one comes when it is needed.
                        return;
                    }
                    continue;
                }
            }
            task.petrelRun();
        }
    }

    void left(ForkJoinWorkerThread thread, Throwable error) {
        thread.onTermination(error);
        synchronized (tasks) {
            threads--;
            tasks.notifyAll();
        }
    }

    public <T> T invoke(ForkJoinTask<T> task) {
        add(task);
        return task.join();
    }

    public void execute(ForkJoinTask<?> task) { add(task); }

    public void execute(Runnable task) {
        if (task == null) throw new NullPointerException();
        add(task instanceof ForkJoinTask ? (ForkJoinTask<?>) task : new ForkJoinTask.Plain<Void>(task, null, true));
    }

    public <T> ForkJoinTask<T> submit(ForkJoinTask<T> task) { add(task); return task; }
    public <T> ForkJoinTask<T> submit(Callable<T> task) { return submit(ForkJoinTask.adapt(task)); }
    public <T> ForkJoinTask<T> submit(Runnable task, T result) { return submit(ForkJoinTask.adapt(task, result)); }
    public ForkJoinTask<?> submit(Runnable task) { return submit(ForkJoinTask.adapt(task)); }

    public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> all) {
        List<Future<T>> out = new ArrayList<>();
        for (Callable<T> one : all) out.add(submit(one));
        for (Future<T> one : out) ((ForkJoinTask<T>) one).quietlyJoin();
        return out;
    }

    public ForkJoinWorkerThreadFactory getFactory() { return factory; }
    public Thread.UncaughtExceptionHandler getUncaughtExceptionHandler() { return handler; }
    public int getParallelism() { return size; }
    public int getPoolSize() { return threads; }
    public boolean getAsyncMode() { return first && this != common; }
    public int getRunningThreadCount() { return threads - idle; }
    public int getActiveThreadCount() { return threads - idle; }
    public boolean isQuiescent() { synchronized (tasks) { return tasks.isEmpty() && threads == idle; } }
    public long getStealCount() { return 0; }
    public long getQueuedTaskCount() { synchronized (tasks) { return tasks.size(); } }
    public int getQueuedSubmissionCount() { return (int) getQueuedTaskCount(); }
    public boolean hasQueuedSubmissions() { return getQueuedTaskCount() > 0; }
    public void shutdown() { if (this != common) synchronized (tasks) { closed = true; tasks.notifyAll(); } }

    public List<Runnable> shutdownNow() {
        if (this == common) return new ArrayList<>();
        ArrayList<ForkJoinTask<?>> rest;
        synchronized (tasks) {
            closed = stopped = true;
            rest = new ArrayList<>(tasks);
            tasks.clear();
            tasks.notifyAll();
        }
        for (ForkJoinTask<?> one : rest) one.cancel(false);
        return new ArrayList<>();
    }

    public boolean isShutdown() { return closed; }
    public boolean isTerminating() { return closed && threads > 0; }
    public boolean isTerminated() { return closed && threads == 0; }

    public boolean awaitTermination(long time, TimeUnit unit) throws InterruptedException {
        if (this == common) return awaitQuiescence(time, unit) && false;
        long end = System.nanoTime() + unit.toNanos(time);
        synchronized (tasks) {
            while (!isTerminated()) {
                long rest = end - System.nanoTime();
                if (rest <= 0) return false;
                tasks.wait(rest / 1000000, (int) (rest % 1000000));
            }
        }
        return true;
    }

    public boolean awaitQuiescence(long time, TimeUnit unit) {
        long end = System.nanoTime() + unit.toNanos(time);
        while (!isQuiescent()) {
            ForkJoinTask<?> task = take(false);
            if (task != null) task.petrelRun();
            else if (System.nanoTime() - end >= 0) return false;
            else Thread.yield();
        }
        return true;
    }

    public static void managedBlock(ManagedBlocker blocker) throws InterruptedException { while (!blocker.isReleasable() && !blocker.block()) { } }
    public String toString() { return super.toString() + "[" + (isTerminated() ? "Terminated" : closed ? "Shutting down" : "Running") + ", parallelism = " + size + ", size = " + threads + ", active = " + getActiveThreadCount() + ", running = " + getRunningThreadCount() + ", steals = 0, tasks = " + getQueuedTaskCount() + ", submissions = 0]"; }
}
