// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicInteger extends Number {
    private volatile int value;

    public AtomicInteger() {}

    public AtomicInteger(int value) {
        this.value = value;
    }

    public final int get() { return value; }
    public final void set(int next) { value = next; }
    public final void lazySet(int next) { value = next; }

    public final synchronized boolean compareAndSet(int expected, int next) {
        if (value != expected) return false;
        value = next;
        return true;
    }

    public final boolean weakCompareAndSet(int expected, int next) { return compareAndSet(expected, next); }

    public final synchronized int getAndSet(int next) {
        int old = value;
        value = next;
        return old;
    }

    public final synchronized int getAndAdd(int by) {
        int old = value;
        value = old + by;
        return old;
    }

    public final int addAndGet(int by) { return getAndAdd(by) + by; }
    public final int getAndIncrement() { return getAndAdd(1); }
    public final int getAndDecrement() { return getAndAdd(-1); }
    public final int incrementAndGet() { return getAndAdd(1) + 1; }
    public final int decrementAndGet() { return getAndAdd(-1) - 1; }
    public final synchronized int updateAndGet(IntUnaryOperator change) { return value = change.applyAsInt(value); }
    public final synchronized int getAndUpdate(IntUnaryOperator change) { return getAndSet(change.applyAsInt(value)); }
    public final synchronized int accumulateAndGet(int by, IntBinaryOperator join) { return value = join.applyAsInt(value, by); }
    public final synchronized int getAndAccumulate(int by, IntBinaryOperator join) { return getAndSet(join.applyAsInt(value, by)); }
    public int intValue() { return (int) value; }
    public long longValue() { return value; }
    public float floatValue() { return value; }
    public double doubleValue() { return value; }
    public String toString() { return String.valueOf(value); }
    public final boolean weakCompareAndSetPlain(int expected, int next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetVolatile(int expected, int next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetAcquire(int expected, int next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetRelease(int expected, int next) { return compareAndSet(expected, next); }
    public final int getPlain() { return get(); }
    public final int getOpaque() { return get(); }
    public final int getAcquire() { return get(); }
    public final void setPlain(int next) { set(next); }
    public final void setOpaque(int next) { set(next); }
    public final void setRelease(int next) { set(next); }

    public final synchronized int compareAndExchange(int expected, int next) {
        int old = get();
        if (old == expected) set(next);
        return old;
    }

    public final int compareAndExchangeAcquire(int expected, int next) { return compareAndExchange(expected, next); }
    public final int compareAndExchangeRelease(int expected, int next) { return compareAndExchange(expected, next); }
}
