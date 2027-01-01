// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface RunnableFuture<V> extends Runnable, Future<V> {
    void run();
}
