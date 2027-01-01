// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.PriorityQueue;

public class ScheduledThreadPoolExecutor extends ThreadPoolExecutor implements ScheduledExecutorService {
    private static long count;

    /** A task and when it is its turn. */
    private final class Job<V> extends FutureTask<V> implements ScheduledFuture<V> {
        private final long order = count++;
        private final long period;
        private final boolean fixed;
        private long at;

        Job(Callable<V> task, long at, long period, boolean fixed) {
            super(task);
            this.at = at;
            this.period = period;
            this.fixed = fixed;
        }

        public long getDelay(TimeUnit unit) { return unit.convert(at - System.nanoTime() / 1000000, TimeUnit.MILLISECONDS); }

        public int compareTo(Delayed other) {
            Job<?> job = (Job<?>) other;
            return at != job.at ? Long.compare(at, job.at) : Long.compare(order, job.order);
        }

        public void run() {
            if (period == 0) {
                super.run();
            } else if (!isShutdown() && runAndReset() && !isShutdown()) {
                long now = System.nanoTime() / 1000000;
                at = fixed ? Math.max(at + period, now) : now + period;
                getQueue().add(this);
            }
        }
    }

    /** Gives the first job when its time has come. */
    private static final class Line extends PriorityBlockingQueue<Runnable> {
        public synchronized Runnable take() throws InterruptedException { return poll(365, TimeUnit.DAYS); }

        public synchronized Runnable poll(long time, TimeUnit unit) throws InterruptedException {
            for (long end = unit.petrelEnd(time);;) {
                Job<?> first = (Job<?>) (Runnable) peek();
                long now = System.nanoTime() / 1000000;
                if (first != null && first.at <= now) return super.poll();
                if (now >= end) return null;
                wait(Math.min(end, first == null ? end : first.at) - now);
            }
        }
    }

    public ScheduledThreadPoolExecutor(int core) {
        this(core, Executors.defaultThreadFactory());
    }

    public ScheduledThreadPoolExecutor(int core, ThreadFactory factory) {
        super(Math.max(1, core), Integer.MAX_VALUE, 0, TimeUnit.NANOSECONDS, new Line(), factory);
    }

    private <V> Job<V> add(Callable<V> task, long delay, long period, boolean fixed, TimeUnit unit) {
        if (isShutdown()) throw new RejectedExecutionException();
        Job<V> job = new Job<>(task, unit.petrelEnd(delay), Math.max(0, unit.toMillis(period)), fixed);
        getQueue().add(job);
        petrelEnsure();
        return job;
    }

    /** A worker for the queue, which the pool would only start for a task of its own. */
    private void petrelEnsure() {
        if (getPoolSize() < getCorePoolSize()) super.execute(() -> {});
    }

    public void execute(Runnable task) { schedule(task, 0, TimeUnit.NANOSECONDS); }
    public <T> Future<T> submit(Callable<T> task) { return schedule(task, 0, TimeUnit.NANOSECONDS); }
    public Future<?> submit(Runnable task) { return schedule(task, 0, TimeUnit.NANOSECONDS); }
    public <T> Future<T> submit(Runnable task, T result) { return schedule(Executors.callable(task, result), 0, TimeUnit.NANOSECONDS); }
    public ScheduledFuture<?> schedule(Runnable task, long delay, TimeUnit unit) { return add(Executors.callable(task), delay, 0, false, unit); }
    public <V> ScheduledFuture<V> schedule(Callable<V> task, long delay, TimeUnit unit) { return add(task, delay, 0, false, unit); }

    public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit unit) {
        if (period <= 0) throw new IllegalArgumentException();
        return add(Executors.callable(task), delay, Math.max(period, unit.convert(1, TimeUnit.MILLISECONDS)), true, unit);
    }

    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long delay, long period, TimeUnit unit) {
        if (period <= 0) throw new IllegalArgumentException();
        return add(Executors.callable(task), delay, Math.max(period, unit.convert(1, TimeUnit.MILLISECONDS)), false, unit);
    }

    public void setRemoveOnCancelPolicy(boolean on) {}
    public void setExecuteExistingDelayedTasksAfterShutdownPolicy(boolean on) {}
    public void setContinueExistingPeriodicTasksAfterShutdownPolicy(boolean on) {}
}
