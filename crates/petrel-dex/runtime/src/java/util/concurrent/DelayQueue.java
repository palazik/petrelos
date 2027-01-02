// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractQueue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.PriorityQueue;

/** Gives each thing only after its time has come. */
public class DelayQueue<E extends Delayed> extends AbstractQueue<E> implements BlockingQueue<E> {
    private final PriorityQueue<E> all = new PriorityQueue<>();

    public DelayQueue() {}
    public DelayQueue(Collection<? extends E> from) { addAll(from); }
    public boolean add(E e) { return offer(e); }

    public synchronized boolean offer(E e) {
        all.offer(e);
        notifyAll();
        return true;
    }

    public void put(E e) { offer(e); }
    public boolean offer(E e, long time, TimeUnit unit) { return offer(e); }

    public synchronized E poll() {
        E first = all.peek();
        return first == null || first.getDelay(TimeUnit.NANOSECONDS) > 0 ? null : all.poll();
    }

    private synchronized E get(long end) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        while (true) {
            E out = poll();
            if (out != null) return out;
            E first = all.peek();
            long rest = first == null ? Long.MAX_VALUE : first.getDelay(TimeUnit.NANOSECONDS);
            if (end != 0) rest = Math.min(rest, end - System.nanoTime());
            if (end != 0 && end - System.nanoTime() <= 0) return null;
            if (rest == Long.MAX_VALUE) wait();
            else if (rest > 0) wait(rest / 1000000, (int) (rest % 1000000));
        }
    }

    public E take() throws InterruptedException { return get(0); }

    public E poll(long time, TimeUnit unit) throws InterruptedException {
        long end = System.nanoTime() + unit.toNanos(time);
        return get(end == 0 ? 1 : end);
    }

    public synchronized E peek() { return all.peek(); }
    public synchronized int size() { return all.size(); }
    public int drainTo(Collection<? super E> to) { return drainTo(to, Integer.MAX_VALUE); }

    public synchronized int drainTo(Collection<? super E> to, int most) {
        if (to == this) throw new IllegalArgumentException();
        int count = 0;
        for (E one; count < most && (one = poll()) != null; count++) to.add(one);
        return count;
    }

    public synchronized void clear() { all.clear(); }
    public int remainingCapacity() { return Integer.MAX_VALUE; }
    public synchronized boolean remove(Object o) { return all.remove(o); }
    public synchronized Object[] toArray() { return all.toArray(); }
    public synchronized <T> T[] toArray(T[] out) { return all.toArray(out); }

    public Iterator<E> iterator() {
        ArrayList<E> now;
        synchronized (this) { now = new ArrayList<>(all); }
        Iterator<E> each = now.iterator();
        return new Iterator<E>() {
            private E last;
            public boolean hasNext() { return each.hasNext(); }
            public E next() { return last = each.next(); }
            public void remove() { if (last == null) throw new IllegalStateException(); DelayQueue.this.remove(last); last = null; }
        };
    }
}
