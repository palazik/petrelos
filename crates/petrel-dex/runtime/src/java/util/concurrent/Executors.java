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
}
