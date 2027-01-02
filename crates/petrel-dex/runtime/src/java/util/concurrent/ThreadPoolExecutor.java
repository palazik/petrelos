// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

public class ThreadPoolExecutor extends AbstractExecutorService {
    public static class AbortPolicy implements RejectedExecutionHandler {
        public AbortPolicy() {}
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) { throw new RejectedExecutionException("Task " + task + " rejected from " + pool); }
    }

    public static class DiscardPolicy implements RejectedExecutionHandler {
        public DiscardPolicy() {}
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) {}
    }

    public static class DiscardOldestPolicy implements RejectedExecutionHandler {
        public DiscardOldestPolicy() {}

        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) {
            if (pool.isShutdown()) return;
            pool.getQueue().poll();
            pool.execute(task);
        }
    }

    public static class CallerRunsPolicy implements RejectedExecutionHandler {
        public CallerRunsPolicy() {}
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) { if (!pool.isShutdown()) task.run(); }
    }

    /** One of the threads, and whether it does something now. */
    private final class Worker implements Runnable {
        private Runnable first;
        private Thread thread;
        private boolean busy;
        Worker(Runnable first) { this.first = first; }
        public void run() { work(this); }
    }

    private final Object lock = new Object();
    private final BlockingQueue<Runnable> queue;
    private final ArrayList<Worker> workers = new ArrayList<>();
    private volatile ThreadFactory factory;
    private volatile RejectedExecutionHandler handler;
    private volatile int core, most;
    private volatile long rest;
    private volatile boolean coreMayEnd, over, stopped;
    private boolean ending, ended;
    private int largest;
    private long completed;

    public ThreadPoolExecutor(int core, int most, long rest, TimeUnit unit, BlockingQueue<Runnable> queue) {
        this(core, most, rest, unit, queue, Executors.defaultThreadFactory(), new AbortPolicy());
    }

    public ThreadPoolExecutor(int core, int most, long rest, TimeUnit unit, BlockingQueue<Runnable> queue, ThreadFactory factory) {
        this(core, most, rest, unit, queue, factory, new AbortPolicy());
    }

    public ThreadPoolExecutor(int core, int most, long rest, TimeUnit unit, BlockingQueue<Runnable> queue, RejectedExecutionHandler handler) {
        this(core, most, rest, unit, queue, Executors.defaultThreadFactory(), handler);
    }

    public ThreadPoolExecutor(int core, int most, long rest, TimeUnit unit, BlockingQueue<Runnable> queue,
            ThreadFactory factory, RejectedExecutionHandler handler) {
        if (core < 0 || most <= 0 || most < core || rest < 0) throw new IllegalArgumentException();
        this.queue = Objects.requireNonNull(queue);
        this.factory = Objects.requireNonNull(factory);
        this.handler = Objects.requireNonNull(handler);
        this.core = core;
        this.most = most;
        this.rest = unit.toNanos(rest);
    }

    protected void beforeExecute(Thread thread, Runnable task) {}
    protected void afterExecute(Runnable task, Throwable error) {}
    protected void terminated() {}
    void petrelShutdown() {}

    public void execute(Runnable task) {
        Objects.requireNonNull(task);
        synchronized (lock) {
            if (!over) {
                if (workers.size() < core && start(task)) return;
                if (queue.offer(task)) {
                    if (workers.isEmpty()) start(null);
                    return;
                }
                if (workers.size() < most && start(task)) return;
            }
        }
        petrelReject(task);
    }

    final void petrelReject(Runnable task) { handler.rejectedExecution(task, this); }

    /** With the lock. False if the factory gives no thread. */
    private boolean start(Runnable first) {
        Worker worker = new Worker(first);
        worker.thread = factory.newThread(worker);
        if (worker.thread == null) return false;
        workers.add(worker);
        boolean fine = false;
        try {
            worker.thread.start();
            fine = true;
        } finally {
            if (!fine) workers.remove(worker);
        }
        largest = Math.max(largest, workers.size());
        return true;
    }

    private void work(Worker me) {
        Runnable task = me.first;
        me.first = null;
        boolean hurt = true;
        try {
            while (task != null || (task = next(me)) != null) {
                synchronized (lock) { me.busy = true; }
                // Only the end of everything may disturb a task that did not begin yet.
                boolean woken = Thread.interrupted();
                if (stopped) me.thread.interrupt();
                try {
                    beforeExecute(me.thread, task);
                    try {
                        task.run();
                    } catch (Throwable e) {
                        afterExecute(task, e);
                        throw e;
                    }
                    afterExecute(task, null);
                } finally {
                    task = null;
                    synchronized (lock) {
                        completed++;
                        me.busy = false;
                    }
                }
            }
            hurt = false;
        } finally {
            leave(me, hurt);
        }
    }

    /** What this thread does next, or nothing if it is not needed any more. */
    private Runnable next(Worker me) {
        for (boolean late = false;;) {
            boolean mayEnd;
            synchronized (lock) {
                if (stopped || over && queue.isEmpty()) return null;
                mayEnd = coreMayEnd || workers.size() > core;
                if ((workers.size() > most || mayEnd && late) && (workers.size() > 1 || queue.isEmpty())) {
                    workers.remove(me);
                    return null;
                }
            }
            try {
                Runnable task = mayEnd ? queue.poll(rest, TimeUnit.NANOSECONDS) : queue.take();
                if (task != null) return task;
                late = true;
            } catch (InterruptedException e) {
                // It was woken to see whether it is still needed.
                late = false;
            }
        }
    }

    private void leave(Worker me, boolean hurt) {
        synchronized (lock) {
            workers.remove(me);
            int least = Math.max(coreMayEnd ? 0 : core, queue.isEmpty() ? 0 : 1);
            if (!stopped && (hurt && !over || workers.size() < least && !(over && queue.isEmpty()))) start(null);
        }
        end();
    }

    /** Finishes if it was told to, and nobody works any more. */
    private void end() {
        synchronized (lock) {
            if (!over || ending || !stopped && !queue.isEmpty()) return;
            if (!workers.isEmpty()) {
                wakeIdle();
                return;
            }
            ending = true;
        }
        try {
            terminated();
        } finally {
            synchronized (lock) {
                ended = true;
                lock.notifyAll();
            }
        }
    }

    private void wakeIdle() { synchronized (lock) { for (Worker one : workers) if (!one.busy) one.thread.interrupt(); } }

    public void shutdown() {
        synchronized (lock) {
            over = true;
            wakeIdle();
        }
        petrelShutdown();
        end();
    }

    public List<Runnable> shutdownNow() {
        List<Runnable> left = new ArrayList<>();
        synchronized (lock) {
            over = stopped = true;
            for (Worker one : workers) one.thread.interrupt();
            queue.drainTo(left);
            // A queue that gives only what is due keeps the others.
            for (Runnable one : queue.toArray(new Runnable[0])) if (queue.remove(one)) left.add(one);
        }
        end();
        return left;
    }

    public boolean isShutdown() { return over; }
    public boolean isTerminating() { synchronized (lock) { return over && !ended; } }
    public boolean isTerminated() { synchronized (lock) { return ended; } }

    public boolean awaitTermination(long time, TimeUnit unit) throws InterruptedException {
        synchronized (lock) {
            for (long end = unit.petrelEnd(time); !ended; ) {
                long left = end - System.nanoTime() / 1000000;
                if (left <= 0) return false;
                lock.wait(left);
            }
            return true;
        }
    }

    public BlockingQueue<Runnable> getQueue() { return queue; }

    public boolean remove(Runnable task) {
        boolean was = queue.remove(task);
        end();
        return was;
    }

    public void purge() {
        try {
            for (Iterator<Runnable> i = queue.iterator(); i.hasNext();) {
                Runnable one = i.next();
                if (one instanceof Future && ((Future<?>) one).isCancelled()) i.remove();
            }
        } catch (java.util.ConcurrentModificationException e) {
            for (Object one : queue.toArray()) if (one instanceof Future && ((Future<?>) one).isCancelled()) queue.remove(one);
        }
        end();
    }

    public void allowCoreThreadTimeOut(boolean on) {
        if (on && rest <= 0) throw new IllegalArgumentException("Core threads must have nonzero keep alive times");
        if (on == coreMayEnd) return;
        coreMayEnd = on;
        if (on) wakeIdle();
    }

    public boolean allowsCoreThreadTimeOut() { return coreMayEnd; }

    public void setKeepAliveTime(long time, TimeUnit unit) {
        if (time < 0) throw new IllegalArgumentException();
        if (time == 0 && coreMayEnd) throw new IllegalArgumentException("Core threads must have nonzero keep alive times");
        long now = unit.toNanos(time);
        boolean less = now < rest;
        rest = now;
        if (less) wakeIdle();
    }

    public long getKeepAliveTime(TimeUnit unit) { return unit.convert(rest, TimeUnit.NANOSECONDS); }
    public void setThreadFactory(ThreadFactory factory) { this.factory = Objects.requireNonNull(factory); }
    public ThreadFactory getThreadFactory() { return factory; }
    public void setRejectedExecutionHandler(RejectedExecutionHandler handler) { this.handler = Objects.requireNonNull(handler); }
    public RejectedExecutionHandler getRejectedExecutionHandler() { return handler; }

    public void setCorePoolSize(int size) {
        if (size < 0 || most < size) throw new IllegalArgumentException();
        synchronized (lock) {
            int more = size - core;
            core = size;
            if (workers.size() > size) wakeIdle();
            else for (int i = Math.min(more, queue.size()); i > 0 && prestartCoreThread() && !queue.isEmpty(); i--) { }
        }
    }

    public int getCorePoolSize() { return core; }

    public void setMaximumPoolSize(int size) {
        if (size <= 0 || size < core) throw new IllegalArgumentException();
        most = size;
        synchronized (lock) { if (workers.size() > size) wakeIdle(); }
    }

    public int getMaximumPoolSize() { return most; }
    public int getPoolSize() { synchronized (lock) { return ending ? 0 : workers.size(); } }
    public int getLargestPoolSize() { return largest; }
    public long getCompletedTaskCount() { synchronized (lock) { return completed; } }
    public long getTaskCount() { synchronized (lock) { return completed + getActiveCount() + queue.size(); } }

    public int getActiveCount() {
        int count = 0;
        synchronized (lock) { for (Worker one : workers) if (one.busy || one.first != null) count++; }
        return count;
    }

    public boolean prestartCoreThread() { synchronized (lock) { return !over && workers.size() < core && start(null); } }

    /** A thread for a queue that got its task in another way. */
    final void petrelEnsure() { synchronized (lock) { if (workers.size() < Math.max(1, core) && !stopped && !(over && queue.isEmpty())) start(null); } }

    public int prestartAllCoreThreads() {
        int count = 0;
        while (prestartCoreThread()) count++;
        return count;
    }

    final boolean petrelStopped() { return stopped; }

    public String toString() {
        synchronized (lock) {
            return super.toString() + "[" + (!over ? "Running" : ended ? "Terminated" : "Shutting down") + ", pool size = " + workers.size() + ", active threads = " + getActiveCount()
                + ", queued tasks = " + queue.size() + ", completed tasks = " + completed + "]";
        }
    }
}
