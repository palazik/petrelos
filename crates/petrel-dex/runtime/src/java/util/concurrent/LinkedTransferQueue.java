// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractQueue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;

/** A queue whose producers can wait until somebody took what they brought. */
public class LinkedTransferQueue<E> extends AbstractQueue<E> implements TransferQueue<E>, java.io.Serializable {
    private static final class Held {
        final Object value;
        boolean gone;
        Held(Object value) { this.value = value; }
    }

    private final LinkedList<Held> all = new LinkedList<>();
    private int hungry;

    public LinkedTransferQueue() {}
    public LinkedTransferQueue(Collection<? extends E> from) { addAll(from); }

    private synchronized Held bring(E e) {
        if (e == null) throw new NullPointerException();
        Held one = new Held(e);
        all.add(one);
        notifyAll();
        return one;
    }

    public void put(E e) { bring(e); }
    public boolean offer(E e) { bring(e); return true; }
    public boolean offer(E e, long time, TimeUnit unit) { return offer(e); }
    public boolean add(E e) { return offer(e); }

    public synchronized boolean tryTransfer(E e) {
        if (e == null) throw new NullPointerException();
        return hungry > all.size() && offer(e);
    }

    private synchronized boolean wait(Held one, long end) throws InterruptedException {
        try {
            while (!one.gone) {
                long rest = end == 0 ? 0 : end - System.nanoTime();
                if (end != 0 && rest <= 0) return false;
                wait(rest / 1000000, (int) (rest % 1000000));
            }
            return true;
        } finally {
            if (!one.gone) all.remove(one);
        }
    }

    public void transfer(E e) throws InterruptedException { wait(bring(e), 0); }

    public boolean tryTransfer(E e, long time, TimeUnit unit) throws InterruptedException {
        long end = System.nanoTime() + unit.toNanos(time);
        return wait(bring(e), end == 0 ? 1 : end);
    }

    @SuppressWarnings("unchecked") public synchronized E poll() {
        Held first = all.poll();
        if (first == null) return null;
        first.gone = true;
        notifyAll();
        return (E) first.value;
    }

    private synchronized E get(long end) throws InterruptedException {
        hungry++;
        try {
            while (true) {
                E out = poll();
                if (out != null) return out;
                long rest = end == 0 ? 0 : end - System.nanoTime();
                if (end != 0 && rest <= 0) return null;
                wait(rest / 1000000, (int) (rest % 1000000));
            }
        } finally {
            hungry--;
        }
    }

    public E take() throws InterruptedException { return get(0); }

    public E poll(long time, TimeUnit unit) throws InterruptedException {
        long end = System.nanoTime() + unit.toNanos(time);
        return get(end == 0 ? 1 : end);
    }

    @SuppressWarnings("unchecked") public synchronized E peek() { return all.isEmpty() ? null : (E) all.peek().value; }
    public synchronized int size() { return all.size(); }
    public int remainingCapacity() { return Integer.MAX_VALUE; }
    public synchronized boolean hasWaitingConsumer() { return hungry > 0; }
    public synchronized int getWaitingConsumerCount() { return hungry; }
    public int drainTo(Collection<? super E> to) { return drainTo(to, Integer.MAX_VALUE); }

    public int drainTo(Collection<? super E> to, int most) {
        if (to == this) throw new IllegalArgumentException();
        int count = 0;
        for (E one; count < most && (one = poll()) != null; count++) to.add(one);
        return count;
    }

    private synchronized boolean drop(Held one) {
        if (!all.remove(one)) return false;
        one.gone = true;
        notifyAll();
        return true;
    }

    public synchronized boolean remove(Object o) {
        for (Held one : all) if (one.value.equals(o)) return drop(one);
        return false;
    }

    public Iterator<E> iterator() {
        ArrayList<Held> now;
        synchronized (this) { now = new ArrayList<>(all); }
        Iterator<Held> each = now.iterator();
        return new Iterator<E>() {
            private Held last;
            public boolean hasNext() { return each.hasNext(); }
            @SuppressWarnings("unchecked") public E next() { return (E) (last = each.next()).value; }
            public void remove() { if (last == null) throw new IllegalStateException(); drop(last); last = null; }
        };
    }
}
