// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class Executors {
    private static int pools;

    private Executors() {}

    public static ThreadFactory defaultThreadFactory() {
        final String name = "pool-" + ++pools + "-thread-";
        return new ThreadFactory() {
            private int count;

            public Thread newThread(Runnable task) { return new Thread(task, name + ++count); }
        };
    }

    public static ExecutorService newFixedThreadPool(int count) { return newFixedThreadPool(count, defaultThreadFactory()); }

    public static ExecutorService newFixedThreadPool(int count, ThreadFactory factory) {
        return new ThreadPoolExecutor(count, count, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), factory);
    }

    public static ExecutorService newSingleThreadExecutor() { return newSingleThreadExecutor(defaultThreadFactory()); }
    public static ExecutorService newSingleThreadExecutor(ThreadFactory factory) { return new Plain(newFixedThreadPool(1, factory)); }
    public static ExecutorService newCachedThreadPool() { return newCachedThreadPool(defaultThreadFactory()); }

    public static ExecutorService newCachedThreadPool(ThreadFactory factory) {
        return new ThreadPoolExecutor(0, Integer.MAX_VALUE, 60, TimeUnit.SECONDS, new SynchronousQueue<>(), factory);
    }

    public static ExecutorService newWorkStealingPool() { return newWorkStealingPool(Runtime.getRuntime().availableProcessors()); }
    public static ScheduledExecutorService newScheduledThreadPool(int count) { return new ScheduledThreadPoolExecutor(count); }

    public static ScheduledExecutorService newScheduledThreadPool(int count, ThreadFactory factory) {
        return new ScheduledThreadPoolExecutor(count, factory);
    }

    public static ScheduledExecutorService newSingleThreadScheduledExecutor() { return new PlainScheduled(newScheduledThreadPool(1)); }

    public static ScheduledExecutorService newSingleThreadScheduledExecutor(ThreadFactory factory) {
        return new PlainScheduled(newScheduledThreadPool(1, factory));
    }

    public static <T> Callable<T> callable(Runnable task, T result) {
        java.util.Objects.requireNonNull(task);
        return new RunnableAdapter<>(task, result);
    }

    private static final class RunnableAdapter<T> implements Callable<T> {
        private final Runnable task;
        private final T result;

        RunnableAdapter(Runnable task, T result) {
            this.task = task;
            this.result = result;
        }

        public T call() { task.run(); return result; }
        public String toString() { return super.toString() + "[Wrapped task = " + task + "]"; }
    }

    public static Callable<Object> callable(Runnable task) { return callable(task, null); }
    public static ExecutorService newWorkStealingPool(int count) { return new ForkJoinPool(count, ForkJoinPool.defaultForkJoinWorkerThreadFactory, null, true); }
    public static Callable<Object> callable(java.security.PrivilegedAction<?> act) { java.util.Objects.requireNonNull(act); return () -> act.run(); }
    public static Callable<Object> callable(java.security.PrivilegedExceptionAction<?> act) { java.util.Objects.requireNonNull(act); return () -> act.run(); }
    public static <T> Callable<T> privilegedCallableUsingCurrentClassLoader(Callable<T> task) { return privilegedCallable(task); }
    public static ThreadFactory privilegedThreadFactory() { return defaultThreadFactory(); }
    public static <T> Callable<T> privilegedCallable(Callable<T> task) { return java.util.Objects.requireNonNull(task); }

    private static class Plain extends AbstractExecutorService {
        final ExecutorService on;
        Plain(ExecutorService on) { this.on = java.util.Objects.requireNonNull(on); }
        public void execute(Runnable task) { on.execute(task); }
        public void shutdown() { on.shutdown(); }
        public java.util.List<Runnable> shutdownNow() { return on.shutdownNow(); }
        public boolean isShutdown() { return on.isShutdown(); }
        public boolean isTerminated() { return on.isTerminated(); }
        public boolean awaitTermination(long time, TimeUnit unit) throws InterruptedException { return on.awaitTermination(time, unit); }
    }

    private static final class PlainScheduled extends Plain implements ScheduledExecutorService {
        private final ScheduledExecutorService on;
        PlainScheduled(ScheduledExecutorService on) { super(on); this.on = on; }
        public ScheduledFuture<?> schedule(Runnable task, long wait, TimeUnit unit) { return on.schedule(task, wait, unit); }
        public <V> ScheduledFuture<V> schedule(Callable<V> task, long wait, TimeUnit unit) { return on.schedule(task, wait, unit); }
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long wait, long every, TimeUnit unit) { return on.scheduleAtFixedRate(task, wait, every, unit); }
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long wait, long every, TimeUnit unit) { return on.scheduleWithFixedDelay(task, wait, every, unit); }
    }

    public static ExecutorService unconfigurableExecutorService(ExecutorService on) { return new Plain(on); }
    public static ScheduledExecutorService unconfigurableScheduledExecutorService(ScheduledExecutorService on) { return new PlainScheduled(on); }
}
