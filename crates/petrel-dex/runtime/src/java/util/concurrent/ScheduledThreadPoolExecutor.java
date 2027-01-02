// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractQueue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;

public class ScheduledThreadPoolExecutor extends ThreadPoolExecutor implements ScheduledExecutorService {
    private static long count;
    private volatile boolean keepDelayed = true, keepPeriodic, forgetCancelled;

    /** A task and when it is its turn. */
    private final class Job<V> extends FutureTask<V> implements RunnableScheduledFuture<V> {
        private final long order;
        /** Above 0 it is from start to start, and below from the end to the start. */
        private final long period;
        private long at;
        /** What a subclass made of it. */
        private RunnableScheduledFuture<V> outer = this;

        Job(Callable<V> task, long wait, long period) {
            super(task);
            at = soon(wait);
            this.period = period;
            synchronized (ScheduledThreadPoolExecutor.class) { order = count++; }
        }

        private long soon(long wait) { return System.nanoTime() + Math.min(Math.max(0, wait), Long.MAX_VALUE / 2); }
        public long getDelay(TimeUnit unit) { return unit.convert(at - System.nanoTime(), TimeUnit.NANOSECONDS); }
        public boolean isPeriodic() { return period != 0; }

        public int compareTo(Delayed other) {
            if (other == this) return 0;
            if (!(other instanceof Job)) return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
            Job<?> job = (Job<?>) other;
            return at != job.at ? at - job.at < 0 ? -1 : 1 : Long.compare(order, job.order);
        }

        public boolean cancel(boolean interrupt) {
            boolean was = super.cancel(interrupt);
            if (was && forgetCancelled) ScheduledThreadPoolExecutor.this.remove(outer);
            return was;
        }

        public void run() {
            if (!mayRun(this)) {
                cancel(false);
            } else if (period == 0) {
                super.run();
            } else if (runAndReset()) {
                at = period > 0 ? at + period : soon(-period);
                if (mayRun(this)) {
                    getQueue().add(outer);
                    petrelEnsure();
                } else {
                    outer.cancel(false);
                }
            }
        }
    }

    /** Gives the first task when its time has come. */
    private static final class Line extends AbstractQueue<Runnable> implements BlockingQueue<Runnable> {
        private final PriorityQueue<RunnableScheduledFuture<?>> all = new PriorityQueue<>();

        public synchronized boolean offer(Runnable one) {
            all.add((RunnableScheduledFuture<?>) one);
            notifyAll();
            return true;
        }

        public void put(Runnable one) { offer(one); }
        public boolean offer(Runnable one, long time, TimeUnit unit) { return offer(one); }
        public synchronized Runnable peek() { return all.peek(); }
        private long left() { RunnableScheduledFuture<?> first = all.peek(); return first == null ? Long.MAX_VALUE : first.getDelay(TimeUnit.NANOSECONDS); }
        public synchronized Runnable poll() { return left() > 0 ? null : all.poll(); }

        public synchronized Runnable take() throws InterruptedException {
            if (Thread.interrupted()) throw new InterruptedException();
            for (long left; (left = left()) > 0; ) pause(left);
            return all.poll();
        }

        public synchronized Runnable poll(long time, TimeUnit unit) throws InterruptedException {
            if (Thread.interrupted()) throw new InterruptedException();
            long end = System.nanoTime() + Math.min(Math.max(0, unit.toNanos(time)), Long.MAX_VALUE / 2);
            for (long left; (left = left()) > 0; ) {
                long mine = end - System.nanoTime();
                if (mine <= 0) return null;
                pause(Math.min(mine, left));
            }
            return all.poll();
        }

        private void pause(long nanos) throws InterruptedException {
            if (nanos == Long.MAX_VALUE) wait();
            else wait(nanos / 1000000, (int) (nanos % 1000000));
        }

        public synchronized int size() { return all.size(); }
        public synchronized void clear() { all.clear(); }
        public synchronized boolean contains(Object one) { return all.contains(one); }
        public synchronized boolean remove(Object one) { return all.remove(one); }
        public synchronized Object[] toArray() { return all.toArray(); }
        public synchronized <T> T[] toArray(T[] out) { return all.toArray(out); }
        public int remainingCapacity() { return Integer.MAX_VALUE; }
        public int drainTo(Collection<? super Runnable> out) { return drainTo(out, Integer.MAX_VALUE); }

        public synchronized int drainTo(Collection<? super Runnable> out, int most) {
            int count = 0;
            for (Runnable one; count < most && (one = poll()) != null; count++) out.add(one);
            return count;
        }

        /** Of what there is now, so that others may go on adding. */
        public Iterator<Runnable> iterator() {
            Iterator<Runnable> now = new ArrayList<>(java.util.Arrays.asList(toArray(new Runnable[0]))).iterator();
            return new Iterator<Runnable>() {
                private Runnable last;
                public boolean hasNext() { return now.hasNext(); }
                public Runnable next() { return last = now.next(); }

                public void remove() {
                    if (last == null) throw new IllegalStateException();
                    Line.this.remove(last);
                    last = null;
                }
            };
        }
    }

    public ScheduledThreadPoolExecutor(int core) { super(core, Integer.MAX_VALUE, 10, TimeUnit.MILLISECONDS, new Line()); }
    public ScheduledThreadPoolExecutor(int core, ThreadFactory factory) { super(core, Integer.MAX_VALUE, 10, TimeUnit.MILLISECONDS, new Line(), factory); }
    public ScheduledThreadPoolExecutor(int core, RejectedExecutionHandler handler) { super(core, Integer.MAX_VALUE, 10, TimeUnit.MILLISECONDS, new Line(), handler); }
    public ScheduledThreadPoolExecutor(int core, ThreadFactory factory, RejectedExecutionHandler handler) { super(core, Integer.MAX_VALUE, 10, TimeUnit.MILLISECONDS, new Line(), factory, handler); }

    protected <V> RunnableScheduledFuture<V> decorateTask(Runnable task, RunnableScheduledFuture<V> job) { return job; }
    protected <V> RunnableScheduledFuture<V> decorateTask(Callable<V> task, RunnableScheduledFuture<V> job) { return job; }

    private boolean mayRun(RunnableScheduledFuture<?> job) {
        if (!isShutdown()) return true;
        return !petrelStopped() && (job.isPeriodic() ? keepPeriodic : keepDelayed || job.getDelay(TimeUnit.NANOSECONDS) <= 0);
    }

    private <V> ScheduledFuture<V> add(RunnableScheduledFuture<V> job) {
        if (isShutdown()) {
            petrelReject(job);
            return job;
        }
        getQueue().add(job);
        if (!mayRun(job) && remove(job)) job.cancel(false);
        else petrelEnsure();
        return job;
    }

    public void execute(Runnable task) { schedule(task, 0, TimeUnit.NANOSECONDS); }
    public <T> Future<T> submit(Callable<T> task) { return schedule(task, 0, TimeUnit.NANOSECONDS); }
    public Future<?> submit(Runnable task) { return schedule(task, 0, TimeUnit.NANOSECONDS); }
    public <T> Future<T> submit(Runnable task, T result) { return schedule(Executors.callable(task, result), 0, TimeUnit.NANOSECONDS); }

    private ScheduledFuture<?> add(Runnable task, long delay, long period, TimeUnit unit) {
        Job<Object> job = new Job<>(Executors.callable(task), unit.toNanos(delay), period);
        job.outer = decorateTask(task, job);
        return add(job.outer);
    }

    public ScheduledFuture<?> schedule(Runnable task, long delay, TimeUnit unit) { return add(task, delay, 0, unit); }

    public <V> ScheduledFuture<V> schedule(Callable<V> task, long delay, TimeUnit unit) {
        Job<V> job = new Job<>(task, unit.toNanos(delay), 0);
        job.outer = decorateTask(task, job);
        return add(job.outer);
    }

    public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit unit) {
        if (task == null || unit == null) throw new NullPointerException();
        if (period <= 0) throw new IllegalArgumentException();
        return add(task, delay, unit.toNanos(period), unit);
    }

    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long delay, long period, TimeUnit unit) {
        if (task == null || unit == null) throw new NullPointerException();
        if (period <= 0) throw new IllegalArgumentException();
        return add(task, delay, -unit.toNanos(period), unit);
    }

    /** At the end, what was not to outlive it goes. */
    void petrelShutdown() {
        for (Object one : getQueue().toArray()) {
            RunnableScheduledFuture<?> job = (RunnableScheduledFuture<?>) one;
            if (mayRun(job) && !job.isCancelled()) continue;
            if (getQueue().remove(job)) job.cancel(false);
        }
    }

    public void setRemoveOnCancelPolicy(boolean on) { forgetCancelled = on; }
    public boolean getRemoveOnCancelPolicy() { return forgetCancelled; }
    public boolean getExecuteExistingDelayedTasksAfterShutdownPolicy() { return keepDelayed; }
    public boolean getContinueExistingPeriodicTasksAfterShutdownPolicy() { return keepPeriodic; }

    public void setExecuteExistingDelayedTasksAfterShutdownPolicy(boolean on) {
        keepDelayed = on;
        if (!on && isShutdown()) super.shutdown();
    }

    public void setContinueExistingPeriodicTasksAfterShutdownPolicy(boolean on) {
        keepPeriodic = on;
        if (!on && isShutdown()) super.shutdown();
    }

    public void shutdown() { super.shutdown(); }
    public List<Runnable> shutdownNow() { return super.shutdownNow(); }
    public BlockingQueue<Runnable> getQueue() { return super.getQueue(); }
}
