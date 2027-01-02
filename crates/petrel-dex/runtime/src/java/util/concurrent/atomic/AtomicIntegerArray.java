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
    public final boolean weakCompareAndSet(int index, int expected, int next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetPlain(int index, int expected, int next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetVolatile(int index, int expected, int next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetAcquire(int index, int expected, int next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetRelease(int index, int expected, int next) { return compareAndSet(index, expected, next); }
    public final int getPlain(int index) { return get(index); }
    public final int getOpaque(int index) { return get(index); }
    public final int getAcquire(int index) { return get(index); }
    public final void setPlain(int index, int next) { set(index, next); }
    public final void setOpaque(int index, int next) { set(index, next); }
    public final void setRelease(int index, int next) { set(index, next); }

    public final synchronized int compareAndExchange(int index, int expected, int next) {
        int old = get(index);
        if (old == expected) set(index, next);
        return old;
    }

    public final int compareAndExchangeAcquire(int index, int expected, int next) { return compareAndExchange(index, expected, next); }
    public final int compareAndExchangeRelease(int index, int expected, int next) { return compareAndExchange(index, expected, next); }
    public final synchronized int getAndUpdate(int index, java.util.function.IntUnaryOperator change) { return getAndSet(index, change.applyAsInt(get(index))); }
    public final synchronized int updateAndGet(int index, java.util.function.IntUnaryOperator change) { set(index, change.applyAsInt(get(index))); return get(index); }
    public final synchronized int getAndAccumulate(int index, int by, java.util.function.IntBinaryOperator join) { return getAndSet(index, join.applyAsInt(get(index), by)); }
    public final synchronized int accumulateAndGet(int index, int by, java.util.function.IntBinaryOperator join) { set(index, join.applyAsInt(get(index), by)); return get(index); }
}
