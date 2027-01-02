// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.concurrent.locks.LockSupport;

/** Holds nothing: whoever gives waits for somebody who takes, and the other way round. */
public class SynchronousQueue<E> extends java.util.AbstractQueue<E> implements BlockingQueue<E>, java.io.Serializable {
    private static final class Deal {
        final Thread thread = Thread.currentThread();
        Object item;
        boolean done;
        Deal(Object item) { this.item = item; }
    }

    private final boolean fair;
    private final ArrayDeque<Deal> givers = new ArrayDeque<>(), takers = new ArrayDeque<>();

    public SynchronousQueue() { this(false); }
    public SynchronousQueue(boolean fair) { this.fair = fair; }

    /** Meets somebody from `others`, or waits in `mine`: until `end`, for ever if that is 0, and not at all if it is below. */
    private Deal meet(ArrayDeque<Deal> others, ArrayDeque<Deal> mine, Object item, long end) throws InterruptedException {
        Deal me;
        synchronized (this) {
            Deal other = fair ? others.pollFirst() : others.pollLast();
            if (other != null) {
                Object theirs = other.item;
                other.item = item;
                other.done = true;
                LockSupport.unpark(other.thread);
                me = new Deal(theirs);
                me.done = true;
                return me;
            }
            if (end < 0) return null;
            mine.addLast(me = new Deal(item));
        }
        while (true) {
            synchronized (this) {
                if (me.done) return me;
                boolean hurt = Thread.interrupted();
                long left = end == 0 ? 1 : end - System.nanoTime();
                if (hurt || left <= 0) {
                    mine.remove(me);
                    if (hurt) throw new InterruptedException();
                    return null;
                }
            }
            if (end == 0) LockSupport.park(this);
            else LockSupport.parkNanos(this, end - System.nanoTime());
        }
    }

    private static long end(long time, TimeUnit unit) { return time <= 0 ? -1 : Math.max(1, System.nanoTime() + Math.min(unit.toNanos(time), Long.MAX_VALUE / 2)); }

    private boolean give(E item, long end) throws InterruptedException {
        if (item == null) throw new NullPointerException();
        return meet(takers, givers, item, end) != null;
    }

    @SuppressWarnings("unchecked") private E get(long end) throws InterruptedException {
        Deal deal = meet(givers, takers, null, end);
        return deal == null ? null : (E) deal.item;
    }

    public void put(E item) throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); give(item, 0); }
    public boolean offer(E item, long time, TimeUnit unit) throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); return give(item, end(time, unit)); }
    public E take() throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); return get(0); }
    public E poll(long time, TimeUnit unit) throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); return get(end(time, unit)); }

    public boolean offer(E item) {
        try {
            return give(item, -1);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    public E poll() {
        try {
            return get(-1);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    public boolean isEmpty() { return true; }
    public int size() { return 0; }
    public int remainingCapacity() { return 0; }
    public void clear() {}
    public boolean contains(Object item) { return false; }
    public boolean remove(Object item) { return false; }
    public boolean containsAll(Collection<?> all) { return all.isEmpty(); }
    public boolean removeAll(Collection<?> all) { return false; }
    public boolean retainAll(Collection<?> all) { return false; }
    public E peek() { return null; }
    public Iterator<E> iterator() { return Collections.emptyIterator(); }
    public Object[] toArray() { return new Object[0]; }
    public <T> T[] toArray(T[] out) { if (out.length > 0) out[0] = null; return out; }
    public String toString() { return "[]"; }
    public int drainTo(Collection<? super E> out) { return drainTo(out, Integer.MAX_VALUE); }

    public int drainTo(Collection<? super E> out, int most) {
        if (out == null) throw new NullPointerException();
        if (out == this) throw new IllegalArgumentException();
        int count = 0;
        for (E item; count < most && (item = poll()) != null; count++) out.add(item);
        return count;
    }
}
