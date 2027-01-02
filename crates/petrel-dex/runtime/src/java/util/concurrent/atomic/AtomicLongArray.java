// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicLongArray {
    private final long[] items;

    public AtomicLongArray(int length) {
        items = new long[length];
    }

    public AtomicLongArray(long[] other) {
        items = other.clone();
    }

    public final int length() { return items.length; }
    public final long get(int index) { return items[index]; }
    public final void set(int index, long next) { items[index] = next; }
    public final void lazySet(int index, long next) { items[index] = next; }

    public final synchronized boolean compareAndSet(int index, long expected, long next) {
        if (items[index] != expected) return false;
        items[index] = next;
        return true;
    }

    public final synchronized long getAndSet(int index, long next) {
        long old = items[index];
        items[index] = next;
        return old;
    }

    public final synchronized long getAndAdd(int index, long by) {
        long old = items[index];
        items[index] = old + by;
        return old;
    }

    public final long addAndGet(int index, long by) { return getAndAdd(index, by) + by; }
    public final long getAndIncrement(int index) { return getAndAdd(index, 1); }
    public final long getAndDecrement(int index) { return getAndAdd(index, -1); }
    public final long incrementAndGet(int index) { return addAndGet(index, 1); }
    public final long decrementAndGet(int index) { return addAndGet(index, -1); }

    public String toString() { return java.util.Arrays.toString(items); }
    public final boolean weakCompareAndSet(int index, long expected, long next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetPlain(int index, long expected, long next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetVolatile(int index, long expected, long next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetAcquire(int index, long expected, long next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetRelease(int index, long expected, long next) { return compareAndSet(index, expected, next); }
    public final long getPlain(int index) { return get(index); }
    public final long getOpaque(int index) { return get(index); }
    public final long getAcquire(int index) { return get(index); }
    public final void setPlain(int index, long next) { set(index, next); }
    public final void setOpaque(int index, long next) { set(index, next); }
    public final void setRelease(int index, long next) { set(index, next); }

    public final synchronized long compareAndExchange(int index, long expected, long next) {
        long old = get(index);
        if (old == expected) set(index, next);
        return old;
    }

    public final long compareAndExchangeAcquire(int index, long expected, long next) { return compareAndExchange(index, expected, next); }
    public final long compareAndExchangeRelease(int index, long expected, long next) { return compareAndExchange(index, expected, next); }
    public final synchronized long getAndUpdate(int index, java.util.function.LongUnaryOperator change) { return getAndSet(index, change.applyAsLong(get(index))); }
    public final synchronized long updateAndGet(int index, java.util.function.LongUnaryOperator change) { set(index, change.applyAsLong(get(index))); return get(index); }
    public final synchronized long getAndAccumulate(int index, long by, java.util.function.LongBinaryOperator join) { return getAndSet(index, join.applyAsLong(get(index), by)); }
    public final synchronized long accumulateAndGet(int index, long by, java.util.function.LongBinaryOperator join) { set(index, join.applyAsLong(get(index), by)); return get(index); }
}
