// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.List;

public class ThreadPoolExecutor extends AbstractExecutorService {
    public static class AbortPolicy implements RejectedExecutionHandler {
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) {
            throw new RejectedExecutionException("Task " + task + " rejected");
        }
    }

    public static class DiscardPolicy implements RejectedExecutionHandler {
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) {}
    }

    public static class DiscardOldestPolicy implements RejectedExecutionHandler {
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) {
            if (pool.isShutdown()) return;
            pool.queue.poll();
            pool.execute(task);
        }
    }

    public static class CallerRunsPolicy implements RejectedExecutionHandler {
        public void rejectedExecution(Runnable task, ThreadPoolExecutor pool) { if (!pool.isShutdown()) task.run(); }
    }

    private final BlockingQueue<Runnable> queue;
    private ThreadFactory factory;
    private RejectedExecutionHandler handler;
    private int core, most, threads, idle;
    private long rest;
    private boolean coreMayEnd, over;
    private long completed;
    private final List<Thread> workers = new ArrayList<>();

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
        if (core < 0 || most <= 0 || most < core) throw new IllegalArgumentException();
        this.core = core;
        this.most = most;
        this.rest = unit.toMillis(rest);
        this.queue = queue;
        this.factory = factory;
        this.handler = handler;
    }

    protected void beforeExecute(Thread thread, Runnable task) {}
    protected void afterExecute(Runnable task, Throwable error) {}
    protected void terminated() {}

    public void execute(Runnable task) {
        java.util.Objects.requireNonNull(task);
        boolean rejected = false;
        synchronized (this) {
            if (over) rejected = true;
            else if (threads < core) start(task);
            // Nobody may wait in a queue that only hands over, unless somebody is there to take it.
            else if (queue instanceof SynchronousQueue && idle == 0 || !queue.offer(task)) {
                if (threads < most) start(task);
                else rejected = true;
            } else if (threads == 0) {
                start(null);
            }
        }
        if (rejected) handler.rejectedExecution(task, this);
    }

    private void start(Runnable first) {
        Thread thread = factory.newThread(() -> work(first));
        if (thread == null) return;
        threads++;
        workers.add(thread);
        thread.start();
    }

    private void work(Runnable task) {
        try {
            for (;;) {
                if (task == null) task = next();
                if (task == null) return;
                Throwable error = null;
                beforeExecute(Thread.currentThread(), task);
                try {
                    task.run();
                } catch (Throwable e) {
                    error = e;
                    throw e;
                } finally {
                    completed++;
                    afterExecute(task, error);
                }
                task = null;
            }
        } finally {
            boolean last;
            synchronized (this) {
                threads--;
                workers.remove(Thread.currentThread());
                last = over && threads == 0;
                notifyAll();
            }
            if (last) terminated();
        }
    }

    private Runnable next() {
        for (;;) {
            if (over && queue.isEmpty()) return null;
            boolean mayEnd = coreMayEnd || threads > core;
            try {
                idle++;
                Runnable task = mayEnd ? queue.poll(Math.max(1, rest), TimeUnit.MILLISECONDS) : queue.take();
                if (task != null || mayEnd) return task;
            } catch (InterruptedException e) {
                // It was woken to see whether it is over.
            } finally {
                idle--;
            }
        }
    }

    public synchronized void shutdown() {
        over = true;
        if (queue.isEmpty()) for (Thread thread : workers) if (idle > 0) thread.interrupt();
    }

    public synchronized List<Runnable> shutdownNow() {
        over = true;
        List<Runnable> left = new ArrayList<>();
        queue.drainTo(left);
        for (Thread thread : workers) thread.interrupt();
        return left;
    }

    public boolean isShutdown() { return over; }
    public boolean isTerminating() { return over && threads > 0; }
    public boolean isTerminated() { return over && threads == 0; }

    public synchronized boolean awaitTermination(long time, TimeUnit unit) throws InterruptedException {
        for (long end = unit.petrelEnd(time); !isTerminated(); ) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return false;
            wait(left);
        }
        return true;
    }

    public BlockingQueue<Runnable> getQueue() { return queue; }
    public boolean remove(Runnable task) { return queue.remove(task); }
    public void allowCoreThreadTimeOut(boolean on) { coreMayEnd = on; }
    public boolean allowsCoreThreadTimeOut() { return coreMayEnd; }
    public void setKeepAliveTime(long time, TimeUnit unit) { rest = unit.toMillis(time); }
    public void setThreadFactory(ThreadFactory factory) { this.factory = factory; }
    public ThreadFactory getThreadFactory() { return factory; }
    public void setRejectedExecutionHandler(RejectedExecutionHandler handler) { this.handler = handler; }
    public RejectedExecutionHandler getRejectedExecutionHandler() { return handler; }
    public void setCorePoolSize(int size) { core = size; }
    public int getCorePoolSize() { return core; }
    public void setMaximumPoolSize(int size) { most = size; }
    public int getMaximumPoolSize() { return most; }
    public int getPoolSize() { return threads; }
    public int getActiveCount() { return threads - idle; }
    public long getCompletedTaskCount() { return completed; }
    public int prestartAllCoreThreads() { return 0; }
    public boolean prestartCoreThread() { return false; }
    public void purge() {}

}
