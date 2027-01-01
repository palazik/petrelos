// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.lang.reflect.Field;

/** Threads here never run at the same moment, and change only between instructions: a lock is enough. */
public class AtomicReferenceFieldUpdater<T, V> {
    private final Field field;

    private AtomicReferenceFieldUpdater(Field field) {
        this.field = field;
        field.setAccessible(true);
    }

    public static <U, W> AtomicReferenceFieldUpdater<U, W> newUpdater(Class<U> type, Class<W> value, String name) {
        try {
            return new AtomicReferenceFieldUpdater<>(type.getDeclaredField(name));
        } catch (NoSuchFieldException e) {
            throw new RuntimeException(e);
        }
    }

    public V get(T object) {
        try {
            return (V) field.get(object);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void set(T object, V next) {
        try {
            field.set(object, next);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void lazySet(T object, V next) { set(object, next); }

    public synchronized boolean compareAndSet(T object, V expected, V next) {
        if (get(object) != expected) return false;
        set(object, next);
        return true;
    }

    public boolean weakCompareAndSet(T object, V expected, V next) { return compareAndSet(object, expected, next); }

    public synchronized V getAndSet(T object, V next) {
        V old = get(object);
        set(object, next);
        return old;
    }
}
