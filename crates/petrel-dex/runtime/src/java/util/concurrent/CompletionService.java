// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface CompletionService<V> {
    Future<V> submit(Callable<V> task);
    Future<V> submit(Runnable task, V result);
    Future<V> take() throws InterruptedException;
    Future<V> poll();
    Future<V> poll(long time, TimeUnit unit) throws InterruptedException;
}
