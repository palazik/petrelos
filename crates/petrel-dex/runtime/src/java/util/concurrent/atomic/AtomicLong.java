// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.util.function.LongBinaryOperator;
import java.util.function.LongUnaryOperator;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicLong extends Number {
    private volatile long value;

    public AtomicLong() {}

    public AtomicLong(long value) {
        this.value = value;
    }

    public final long get() { return value; }
    public final void set(long next) { value = next; }
    public final void lazySet(long next) { value = next; }

    public final synchronized boolean compareAndSet(long expected, long next) {
        if (value != expected) return false;
        value = next;
        return true;
    }

    public final boolean weakCompareAndSet(long expected, long next) { return compareAndSet(expected, next); }

    public final synchronized long getAndSet(long next) {
        long old = value;
        value = next;
        return old;
    }

    public final synchronized long getAndAdd(long by) {
        long old = value;
        value = old + by;
        return old;
    }

    public final long addAndGet(long by) { return getAndAdd(by) + by; }
    public final long getAndIncrement() { return getAndAdd(1); }
    public final long getAndDecrement() { return getAndAdd(-1); }
    public final long incrementAndGet() { return getAndAdd(1) + 1; }
    public final long decrementAndGet() { return getAndAdd(-1) - 1; }
    public final synchronized long updateAndGet(LongUnaryOperator change) { return value = change.applyAsLong(value); }
    public final synchronized long getAndUpdate(LongUnaryOperator change) { return getAndSet(change.applyAsLong(value)); }
    public final synchronized long accumulateAndGet(long by, LongBinaryOperator join) { return value = join.applyAsLong(value, by); }
    public final synchronized long getAndAccumulate(long by, LongBinaryOperator join) { return getAndSet(join.applyAsLong(value, by)); }
    public int intValue() { return (int) value; }
    public long longValue() { return value; }
    public float floatValue() { return value; }
    public double doubleValue() { return value; }
    public String toString() { return String.valueOf(value); }
    public final boolean weakCompareAndSetPlain(long expected, long next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetVolatile(long expected, long next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetAcquire(long expected, long next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetRelease(long expected, long next) { return compareAndSet(expected, next); }
    public final long getPlain() { return get(); }
    public final long getOpaque() { return get(); }
    public final long getAcquire() { return get(); }
    public final void setPlain(long next) { set(next); }
    public final void setOpaque(long next) { set(next); }
    public final void setRelease(long next) { set(next); }

    public final synchronized long compareAndExchange(long expected, long next) {
        long old = get();
        if (old == expected) set(next);
        return old;
    }

    public final long compareAndExchangeAcquire(long expected, long next) { return compareAndExchange(expected, next); }
    public final long compareAndExchangeRelease(long expected, long next) { return compareAndExchange(expected, next); }
}
