// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.lang.reflect.Field;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicIntegerFieldUpdater<T> {
    private final Field field;

    private AtomicIntegerFieldUpdater(Field field) {
        this.field = field;
        field.setAccessible(true);
    }

    public static <U> AtomicIntegerFieldUpdater<U> newUpdater(Class<U> type, String name) {
        try {
            return new AtomicIntegerFieldUpdater<>(type.getDeclaredField(name));
        } catch (NoSuchFieldException e) {
            throw new RuntimeException(e);
        }
    }

    public int get(T object) {
        try {
            return field.getInt(object);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void set(T object, int next) {
        try {
            field.setInt(object, next);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void lazySet(T object, int next) { set(object, next); }

    public synchronized boolean compareAndSet(T object, int expected, int next) {
        if (get(object) != expected) return false;
        set(object, next);
        return true;
    }

    public synchronized int getAndSet(T object, int next) {
        int old = get(object);
        set(object, next);
        return old;
    }

    public synchronized int getAndAdd(T object, int by) { return getAndSet(object, get(object) + by); }
    public int addAndGet(T object, int by) { return getAndAdd(object, by) + by; }
    public int getAndIncrement(T object) { return getAndAdd(object, 1); }
    public int getAndDecrement(T object) { return getAndAdd(object, -1); }
    public int incrementAndGet(T object) { return addAndGet(object, 1); }
    public int decrementAndGet(T object) { return addAndGet(object, -1); }
    public boolean weakCompareAndSet(T object, int expected, int next) { return compareAndSet(object, expected, next); }

    public final int getAndUpdate(T object, java.util.function.IntUnaryOperator change) {
        int old;
        do { old = get(object); } while (!compareAndSet(object, old, change.applyAsInt(old)));
        return old;
    }

    public final int updateAndGet(T object, java.util.function.IntUnaryOperator change) {
        int old, next;
        do { next = change.applyAsInt(old = get(object)); } while (!compareAndSet(object, old, next));
        return next;
    }

    public final int getAndAccumulate(T object, int by, java.util.function.IntBinaryOperator join) { return getAndUpdate(object, old -> join.applyAsInt(old, by)); }
    public final int accumulateAndGet(T object, int by, java.util.function.IntBinaryOperator join) { return updateAndGet(object, old -> join.applyAsInt(old, by)); }
}
