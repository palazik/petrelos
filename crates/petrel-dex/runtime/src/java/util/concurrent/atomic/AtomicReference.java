// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.util.function.BinaryOperator;
import java.util.function.UnaryOperator;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicReference<V> {
    private volatile V value;

    public AtomicReference() {}

    public AtomicReference(V value) {
        this.value = value;
    }

    public final V get() { return value; }
    public final void set(V next) { value = next; }
    public final void lazySet(V next) { value = next; }

    public final synchronized boolean compareAndSet(V expected, V next) {
        if (value != expected) return false;
        value = next;
        return true;
    }

    public final boolean weakCompareAndSet(V expected, V next) { return compareAndSet(expected, next); }

    public final synchronized V getAndSet(V next) {
        V old = value;
        value = next;
        return old;
    }

    public final synchronized V updateAndGet(UnaryOperator<V> change) { return value = change.apply(value); }
    public final synchronized V getAndUpdate(UnaryOperator<V> change) { return getAndSet(change.apply(value)); }
    public final synchronized V accumulateAndGet(V by, BinaryOperator<V> join) { return value = join.apply(value, by); }
    public String toString() { return String.valueOf(value); }
}
