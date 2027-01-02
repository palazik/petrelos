// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ExecutorCompletionService<V> implements CompletionService<V> {
    private final Executor executor;
    private final BlockingQueue<Future<V>> ready;

    public ExecutorCompletionService(Executor executor) { this(executor, new LinkedBlockingQueue<>()); }

    public ExecutorCompletionService(Executor executor, BlockingQueue<Future<V>> ready) {
        if (executor == null || ready == null) throw new NullPointerException();
        this.executor = executor;
        this.ready = ready;
    }

    private Future<V> start(FutureTask<V> task) {
        executor.execute(task);
        return task;
    }

    public Future<V> submit(Callable<V> task) { return start(new FutureTask<V>(task) { protected void done() { ready.add(this); } }); }
    public Future<V> submit(Runnable task, V result) { return start(new FutureTask<V>(task, result) { protected void done() { ready.add(this); } }); }
    public Future<V> take() throws InterruptedException { return ready.take(); }
    public Future<V> poll() { return ready.poll(); }
    public Future<V> poll(long time, TimeUnit unit) throws InterruptedException { return ready.poll(time, unit); }
}
