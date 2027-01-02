// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

public class AtomicStampedReference<V> {
    private V value;
    private int stamp;

    public AtomicStampedReference(V value, int stamp) { set(value, stamp); }
    public synchronized V getReference() { return value; }
    public synchronized int getStamp() { return stamp; }

    public synchronized V get(int[] out) {
        out[0] = stamp;
        return value;
    }

    public boolean weakCompareAndSet(V from, V to, int was, int now) { return compareAndSet(from, to, was, now); }

    public synchronized boolean compareAndSet(V from, V to, int was, int now) {
        if (value != from || stamp != was) return false;
        set(to, now);
        return true;
    }

    public synchronized void set(V to, int now) {
        value = to;
        stamp = now;
    }

    public synchronized boolean attemptStamp(V from, int now) {
        if (value != from) return false;
        stamp = now;
        return true;
    }
}
