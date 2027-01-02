// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractQueue;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.NoSuchElementException;
import java.util.Objects;

/** A queue that threads can wait at. All the others with a limit are made of it. */
public class LinkedBlockingDeque<E> extends AbstractQueue<E> implements BlockingDeque<E>, java.io.Serializable {
    final LinkedList<E> all = new LinkedList<>();
    private final int most;

    public LinkedBlockingDeque() {
        this(Integer.MAX_VALUE);
    }

    public LinkedBlockingDeque(int most) {
        if (most <= 0) throw new IllegalArgumentException();
        this.most = most;
    }

    public LinkedBlockingDeque(Collection<? extends E> other) {
        this();
        addAll(other);
    }

    private synchronized boolean give(E item, boolean first) {
        Objects.requireNonNull(item);
        if (all.size() >= most) return false;
        if (first) all.addFirst(item);
        else all.addLast(item);
        notifyAll();
        return true;
    }

    private synchronized E get(boolean first) {
        E item = first ? all.pollFirst() : all.pollLast();
        if (item != null) notifyAll();
        return item;
    }

    private synchronized boolean give(E item, boolean first, long end) throws InterruptedException {
        while (!give(item, first)) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return false;
            wait(left);
        }
        return true;
    }

    private synchronized E get(boolean first, long end) throws InterruptedException {
        for (;;) {
            E item = get(first);
            if (item != null) return item;
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return null;
            wait(left);
        }
    }

    private static <E> E some(E item) {
        if (item == null) throw new NoSuchElementException();
        return item;
    }

    public boolean offer(E item) { return give(item, false); }
    public boolean offerLast(E item) { return give(item, false); }
    public boolean offerFirst(E item) { return give(item, true); }
    public void addLast(E item) { add(item); }
    public void addFirst(E item) { if (!give(item, true)) throw new IllegalStateException("Deque full"); }
    public void push(E item) { addFirst(item); }
    public void put(E item) throws InterruptedException { give(item, false, Long.MAX_VALUE); }
    public void putLast(E item) throws InterruptedException { put(item); }
    public void putFirst(E item) throws InterruptedException { give(item, true, Long.MAX_VALUE); }
    public boolean offer(E item, long time, TimeUnit unit) throws InterruptedException { return give(item, false, unit.petrelEnd(time)); }
    public boolean offerLast(E item, long time, TimeUnit unit) throws InterruptedException { return offer(item, time, unit); }
    public boolean offerFirst(E item, long time, TimeUnit unit) throws InterruptedException { return give(item, true, unit.petrelEnd(time)); }
    public E poll() { return get(true); }
    public E pollFirst() { return get(true); }
    public E pollLast() { return get(false); }
    public E take() throws InterruptedException { return get(true, Long.MAX_VALUE); }
    public E takeFirst() throws InterruptedException { return take(); }
    public E takeLast() throws InterruptedException { return get(false, Long.MAX_VALUE); }
    public E poll(long time, TimeUnit unit) throws InterruptedException { return get(true, unit.petrelEnd(time)); }
    public E pollFirst(long time, TimeUnit unit) throws InterruptedException { return poll(time, unit); }
    public E pollLast(long time, TimeUnit unit) throws InterruptedException { return get(false, unit.petrelEnd(time)); }
    public E peek() { return all.peekFirst(); }
    public E peekFirst() { return all.peekFirst(); }
    public E peekLast() { return all.peekLast(); }
    public E getFirst() { return some(peekFirst()); }
    public E getLast() { return some(peekLast()); }
    public E removeFirst() { return some(pollFirst()); }
    public E removeLast() { return some(pollLast()); }
    public E pop() { return removeFirst(); }
    public synchronized boolean removeFirstOccurrence(Object item) { return all.remove(item); }
    public synchronized boolean removeLastOccurrence(Object item) { return all.removeLastOccurrence(item); }

    public synchronized boolean remove(Object item) {
        boolean found = all.remove(item);
        if (found) notifyAll();
        return found;
    }

    public int size() { return all.size(); }
    public int remainingCapacity() { return most - all.size(); }

    /** Goes through what was there at the start, and removes from what is there now. */
    private Iterator<E> walk(Iterator<E> copy) {
        return new Iterator<E>() {
            private E last;
            public boolean hasNext() { return copy.hasNext(); }
            public E next() { return last = copy.next(); }

            public void remove() {
                if (last == null) throw new IllegalStateException();
                LinkedBlockingDeque.this.removeIf(item -> item == last);
                last = null;
            }
        };
    }

    public synchronized boolean removeIf(java.util.function.Predicate<? super E> test) {
        boolean found = all.removeIf(test);
        if (found) notifyAll();
        return found;
    }

    public synchronized void clear() {
        all.clear();
        notifyAll();
    }

    public synchronized Iterator<E> iterator() { return walk(new LinkedList<>(all).iterator()); }
    public synchronized Iterator<E> descendingIterator() { return walk(new LinkedList<>(all).descendingIterator()); }
    public int drainTo(Collection<? super E> out) { return drainTo(out, Integer.MAX_VALUE); }

    public synchronized int drainTo(Collection<? super E> out, int most) {
        int count = 0;
        for (E item; count < most && (item = poll()) != null; count++) out.add(item);
        return count;
    }
}
