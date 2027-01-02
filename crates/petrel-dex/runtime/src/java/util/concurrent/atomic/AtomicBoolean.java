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
    public final boolean weakCompareAndSetPlain(boolean expected, boolean next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetVolatile(boolean expected, boolean next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetAcquire(boolean expected, boolean next) { return compareAndSet(expected, next); }
    public final boolean weakCompareAndSetRelease(boolean expected, boolean next) { return compareAndSet(expected, next); }
    public final boolean getPlain() { return get(); }
    public final boolean getOpaque() { return get(); }
    public final boolean getAcquire() { return get(); }
    public final void setPlain(boolean next) { set(next); }
    public final void setOpaque(boolean next) { set(next); }
    public final void setRelease(boolean next) { set(next); }

    public final synchronized boolean compareAndExchange(boolean expected, boolean next) {
        boolean old = get();
        if (old == expected) set(next);
        return old;
    }

    public final boolean compareAndExchangeAcquire(boolean expected, boolean next) { return compareAndExchange(expected, next); }
    public final boolean compareAndExchangeRelease(boolean expected, boolean next) { return compareAndExchange(expected, next); }
}
