// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public abstract class AbstractExecutorService implements ExecutorService {
    protected <T> RunnableFuture<T> newTaskFor(Runnable task, T result) { return new FutureTask<>(task, result); }
    protected <T> RunnableFuture<T> newTaskFor(Callable<T> task) { return new FutureTask<>(task); }

    private <T> Future<T> start(RunnableFuture<T> task) {
        execute(task);
        return task;
    }

    public <T> Future<T> submit(Callable<T> task) { return start(newTaskFor(task)); }
    public <T> Future<T> submit(Runnable task, T result) { return start(newTaskFor(task, result)); }
    public Future<?> submit(Runnable task) { return start(newTaskFor(task, null)); }

    public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks) throws InterruptedException {
        List<Future<T>> all = new ArrayList<>();
        for (Callable<T> task : tasks) all.add(submit(task));
        for (Future<T> future : all) {
            try {
                future.get();
            } catch (ExecutionException | CancellationException e) {
                // Whoever asks for its result sees it.
            }
        }
        return all;
    }
    public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks, long time, TimeUnit unit) throws InterruptedException {
        long end = System.nanoTime() + unit.toNanos(time);
        List<Future<T>> all = new ArrayList<>();
        for (Callable<T> task : tasks) all.add(submit(task));
        for (Future<T> future : all) {
            try {
                future.get(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS);
            } catch (ExecutionException | CancellationException e) {
                // Whoever asks for its result sees it.
            } catch (TimeoutException e) {
                for (Future<T> late : all) late.cancel(true);
                break;
            }
        }
        return all;
    }

    private <T> T petrelAny(Collection<? extends Callable<T>> tasks, long end) throws InterruptedException, ExecutionException, TimeoutException {
        if (tasks.isEmpty()) throw new IllegalArgumentException();
        ExecutorCompletionService<T> ready = new ExecutorCompletionService<>(this);
        List<Future<T>> all = new ArrayList<>();
        ExecutionException error = null;
        try {
            for (Callable<T> task : tasks) all.add(ready.submit(task));
            for (int i = 0; i < all.size(); i++) {
                Future<T> one = end == 0 ? ready.take() : ready.poll(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS);
                if (one == null) throw new TimeoutException();
                try {
                    return one.get();
                } catch (ExecutionException e) {
                    error = e;
                } catch (RuntimeException e) {
                    error = new ExecutionException(e);
                }
            }
            throw error;
        } finally {
            for (Future<T> one : all) one.cancel(true);
        }
    }

    public <T> T invokeAny(Collection<? extends Callable<T>> tasks) throws InterruptedException, ExecutionException {
        try {
            return petrelAny(tasks, 0);
        } catch (TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    public <T> T invokeAny(Collection<? extends Callable<T>> tasks, long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        long end = System.nanoTime() + unit.toNanos(time);
        return petrelAny(tasks, end == 0 ? 1 : end);
    }
}
