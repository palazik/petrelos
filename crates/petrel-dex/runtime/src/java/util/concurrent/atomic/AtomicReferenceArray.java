// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicReferenceArray<E> {
    private final E[] items;

    public AtomicReferenceArray(int length) {
        items = (E[]) new Object[length];
    }

    public AtomicReferenceArray(E[] other) {
        items = (E[]) java.util.Arrays.copyOf(other, other.length, Object[].class);
    }

    public final int length() { return items.length; }
    public final E get(int index) { return items[index]; }
    public final void set(int index, E next) { items[index] = next; }
    public final void lazySet(int index, E next) { items[index] = next; }

    public final synchronized boolean compareAndSet(int index, E expected, E next) {
        if (items[index] != expected) return false;
        items[index] = next;
        return true;
    }

    public final synchronized E getAndSet(int index, E next) {
        E old = items[index];
        items[index] = next;
        return old;
    }

    public String toString() { return java.util.Arrays.toString(items); }
}
