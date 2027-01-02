// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

/** Two threads that meet and give each other something. */
public class Exchanger<V> {
    private static final class Meeting {
        Object first, second;
        boolean met;
    }

    private Meeting open;

    public Exchanger() {}

    @SuppressWarnings("unchecked") private synchronized V meet(V mine, long end) throws InterruptedException, TimeoutException {
        if (Thread.interrupted()) throw new InterruptedException();
        if (open != null) {
            Meeting one = open;
            open = null;
            one.second = mine;
            one.met = true;
            notifyAll();
            return (V) one.first;
        }
        Meeting one = open = new Meeting();
        one.first = mine;
        try {
            while (!one.met) {
                long rest = end == 0 ? 0 : end - System.nanoTime();
                if (end != 0 && rest <= 0) throw new TimeoutException();
                wait(rest / 1000000, (int) (rest % 1000000));
            }
        } finally {
            if (open == one) open = null;
        }
        return (V) one.second;
    }

    public V exchange(V mine) throws InterruptedException {
        try {
            return meet(mine, 0);
        } catch (TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    public V exchange(V mine, long time, TimeUnit unit) throws InterruptedException, TimeoutException {
        long end = System.nanoTime() + unit.toNanos(time);
        return meet(mine, end == 0 ? 1 : end);
    }
}
