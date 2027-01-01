// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicIntegerArray {
    private final int[] items;

    public AtomicIntegerArray(int length) {
        items = new int[length];
    }

    public AtomicIntegerArray(int[] other) {
        items = other.clone();
    }

    public final int length() { return items.length; }
    public final int get(int index) { return items[index]; }
    public final void set(int index, int next) { items[index] = next; }
    public final void lazySet(int index, int next) { items[index] = next; }

    public final synchronized boolean compareAndSet(int index, int expected, int next) {
        if (items[index] != expected) return false;
        items[index] = next;
        return true;
    }

    public final synchronized int getAndSet(int index, int next) {
        int old = items[index];
        items[index] = next;
        return old;
    }

    public final synchronized int getAndAdd(int index, int by) {
        int old = items[index];
        items[index] = old + by;
        return old;
    }

    public final int addAndGet(int index, int by) { return getAndAdd(index, by) + by; }
    public final int getAndIncrement(int index) { return getAndAdd(index, 1); }
    public final int getAndDecrement(int index) { return getAndAdd(index, -1); }
    public final int incrementAndGet(int index) { return addAndGet(index, 1); }
    public final int decrementAndGet(int index) { return addAndGet(index, -1); }

    public String toString() { return java.util.Arrays.toString(items); }
}
