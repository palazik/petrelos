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

    public static ExecutorService newSingleThreadExecutor() { return newFixedThreadPool(1); }
    public static ExecutorService newSingleThreadExecutor(ThreadFactory factory) { return newFixedThreadPool(1, factory); }
    public static ExecutorService newCachedThreadPool() { return newCachedThreadPool(defaultThreadFactory()); }

    public static ExecutorService newCachedThreadPool(ThreadFactory factory) {
        return new ThreadPoolExecutor(0, Integer.MAX_VALUE, 60, TimeUnit.SECONDS, new SynchronousQueue<>(), factory);
    }

    public static ExecutorService newWorkStealingPool() { return newFixedThreadPool(4); }
    public static ScheduledExecutorService newScheduledThreadPool(int count) { return new ScheduledThreadPoolExecutor(count); }

    public static ScheduledExecutorService newScheduledThreadPool(int count, ThreadFactory factory) {
        return new ScheduledThreadPoolExecutor(count, factory);
    }

    public static ScheduledExecutorService newSingleThreadScheduledExecutor() { return newScheduledThreadPool(1); }

    public static ScheduledExecutorService newSingleThreadScheduledExecutor(ThreadFactory factory) {
        return newScheduledThreadPool(1, factory);
    }

    public static <T> Callable<T> callable(Runnable task, T result) {
        return () -> {
            task.run();
            return result;
        };
    }

    public static Callable<Object> callable(Runnable task) { return callable(task, null); }
    public static ExecutorService newWorkStealingPool(int count) { return newFixedThreadPool(count); }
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
