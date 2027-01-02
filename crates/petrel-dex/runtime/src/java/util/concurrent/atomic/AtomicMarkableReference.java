// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

public class AtomicMarkableReference<V> {
    private V value;
    private boolean mark;

    public AtomicMarkableReference(V value, boolean mark) { set(value, mark); }
    public synchronized V getReference() { return value; }
    public synchronized boolean isMarked() { return mark; }

    public synchronized V get(boolean[] out) {
        out[0] = mark;
        return value;
    }

    public boolean weakCompareAndSet(V from, V to, boolean was, boolean now) { return compareAndSet(from, to, was, now); }

    public synchronized boolean compareAndSet(V from, V to, boolean was, boolean now) {
        if (value != from || mark != was) return false;
        set(to, now);
        return true;
    }

    public synchronized void set(V to, boolean now) {
        value = to;
        mark = now;
    }

    public synchronized boolean attemptMark(V from, boolean now) {
        if (value != from) return false;
        mark = now;
        return true;
    }
}
