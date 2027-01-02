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
    public final boolean weakCompareAndSet(int index, E expected, E next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetPlain(int index, E expected, E next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetVolatile(int index, E expected, E next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetAcquire(int index, E expected, E next) { return compareAndSet(index, expected, next); }
    public final boolean weakCompareAndSetRelease(int index, E expected, E next) { return compareAndSet(index, expected, next); }
    public final E getPlain(int index) { return get(index); }
    public final E getOpaque(int index) { return get(index); }
    public final E getAcquire(int index) { return get(index); }
    public final void setPlain(int index, E next) { set(index, next); }
    public final void setOpaque(int index, E next) { set(index, next); }
    public final void setRelease(int index, E next) { set(index, next); }

    public final synchronized E compareAndExchange(int index, E expected, E next) {
        E old = get(index);
        if (old == expected) set(index, next);
        return old;
    }

    public final E compareAndExchangeAcquire(int index, E expected, E next) { return compareAndExchange(index, expected, next); }
    public final E compareAndExchangeRelease(int index, E expected, E next) { return compareAndExchange(index, expected, next); }
    public final synchronized E getAndUpdate(int index, java.util.function.UnaryOperator<E> change) { return getAndSet(index, change.apply(get(index))); }
    public final synchronized E updateAndGet(int index, java.util.function.UnaryOperator<E> change) { set(index, change.apply(get(index))); return get(index); }
    public final synchronized E getAndAccumulate(int index, E by, java.util.function.BinaryOperator<E> join) { return getAndSet(index, join.apply(get(index), by)); }
    public final synchronized E accumulateAndGet(int index, E by, java.util.function.BinaryOperator<E> join) { set(index, join.apply(get(index), by)); return get(index); }
}
