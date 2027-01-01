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
}
