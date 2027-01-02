// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.Deque;

public interface BlockingDeque<E> extends BlockingQueue<E>, Deque<E> {
    void putFirst(E item) throws InterruptedException;
    void putLast(E item) throws InterruptedException;
    E takeFirst() throws InterruptedException;
    E takeLast() throws InterruptedException;
    E pollFirst(long time, TimeUnit unit) throws InterruptedException;
    E pollLast(long time, TimeUnit unit) throws InterruptedException;
    boolean offerFirst(E item, long time, TimeUnit unit) throws InterruptedException;
    boolean offerLast(E item, long time, TimeUnit unit) throws InterruptedException;
}
