// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;

/** Threads here only change inside a method that waits, so a plain list is safe enough; only walks need a copy. */
public class ConcurrentLinkedQueue<E> extends java.util.AbstractQueue<E> implements java.io.Serializable {
    final java.util.LinkedList<E> all = new java.util.LinkedList<>();

    public ConcurrentLinkedQueue() {}

    public ConcurrentLinkedQueue(Collection<? extends E> other) {
        addAll(other);
    }

    public synchronized boolean offer(E item) { return all.offer(java.util.Objects.requireNonNull(item)); }
    public synchronized E poll() { return all.poll(); }
    public synchronized E peek() { return all.peek(); }
    public synchronized boolean remove(Object item) { return all.remove(item); }
    public synchronized int size() { return all.size(); }

    public synchronized Iterator<E> iterator() {
        final Iterator<E> copy = new ArrayList<>(all).iterator();
        return new Iterator<E>() {
            private E last;

            public boolean hasNext() { return copy.hasNext(); }
            public E next() { return last = copy.next(); }
            public void remove() { ConcurrentLinkedQueue.this.remove(last); }
        };
    }
}
