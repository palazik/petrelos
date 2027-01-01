// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.lang.reflect.Field;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicLongFieldUpdater<T> {
    private final Field field;

    private AtomicLongFieldUpdater(Field field) {
        this.field = field;
        field.setAccessible(true);
    }

    public static <U> AtomicLongFieldUpdater<U> newUpdater(Class<U> type, String name) {
        try {
            return new AtomicLongFieldUpdater<>(type.getDeclaredField(name));
        } catch (NoSuchFieldException e) {
            throw new RuntimeException(e);
        }
    }

    public long get(T object) {
        try {
            return field.getLong(object);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void set(T object, long next) {
        try {
            field.setLong(object, next);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void lazySet(T object, long next) { set(object, next); }

    public synchronized boolean compareAndSet(T object, long expected, long next) {
        if (get(object) != expected) return false;
        set(object, next);
        return true;
    }

    public synchronized long getAndSet(T object, long next) {
        long old = get(object);
        set(object, next);
        return old;
    }

    public synchronized long getAndAdd(T object, long by) { return getAndSet(object, get(object) + by); }
    public long addAndGet(T object, long by) { return getAndAdd(object, by) + by; }
    public long getAndIncrement(T object) { return getAndAdd(object, 1); }
    public long getAndDecrement(T object) { return getAndAdd(object, -1); }
    public long incrementAndGet(T object) { return addAndGet(object, 1); }
    public long decrementAndGet(T object) { return addAndGet(object, -1); }
}
