// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicBoolean {
    private volatile boolean value;

    public AtomicBoolean() {}

    public AtomicBoolean(boolean value) {
        this.value = value;
    }

    public final boolean get() { return value; }
    public final void set(boolean next) { value = next; }
    public final void lazySet(boolean next) { value = next; }

    public final synchronized boolean compareAndSet(boolean expected, boolean next) {
        if (value != expected) return false;
        value = next;
        return true;
    }

    public final boolean weakCompareAndSet(boolean expected, boolean next) { return compareAndSet(expected, next); }

    public final synchronized boolean getAndSet(boolean next) {
        boolean old = value;
        value = next;
        return old;
    }

    public String toString() { return String.valueOf(value); }
}
