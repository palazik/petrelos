// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.Collection;
import java.util.Comparator;
import java.util.PriorityQueue;

public class PriorityBlockingQueue<E> extends PriorityQueue<E> implements BlockingQueue<E> {
    public PriorityBlockingQueue() {}

    public PriorityBlockingQueue(int size) {}

    public PriorityBlockingQueue(int size, Comparator<? super E> order) {
        super(order);
    }

    public synchronized boolean offer(E item) {
        super.offer(item);
        notifyAll();
        return true;
    }

    public void put(E item) { offer(item); }
    public boolean offer(E item, long time, TimeUnit unit) { return offer(item); }
    public synchronized E poll() { return super.poll(); }

    public synchronized E take() throws InterruptedException {
        while (isEmpty()) wait();
        return poll();
    }

    public synchronized E poll(long time, TimeUnit unit) throws InterruptedException {
        for (long end = unit.petrelEnd(time); isEmpty(); ) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return null;
            wait(left);
        }
        return poll();
    }

    public int remainingCapacity() { return Integer.MAX_VALUE; }
    public int drainTo(Collection<? super E> out) { return drainTo(out, Integer.MAX_VALUE); }

    public int drainTo(Collection<? super E> out, int most) {
        int count = 0;
        for (E item; count < most && (item = poll()) != null; count++) out.add(item);
        return count;
    }
}
