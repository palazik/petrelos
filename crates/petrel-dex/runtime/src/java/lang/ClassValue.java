// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.util.WeakHashMap;

/** One value for each class. */
public abstract class ClassValue<T> {
    private final WeakHashMap<Class<?>, Object[]> all = new WeakHashMap<>();

    protected ClassValue() {}
    protected abstract T computeValue(Class<?> type);

    @SuppressWarnings("unchecked") public T get(Class<?> type) {
        synchronized (all) {
            Object[] there = all.get(type);
            if (there != null) return (T) there[0];
        }
        T made = computeValue(type);
        synchronized (all) {
            Object[] there = all.get(type);
            if (there != null) return (T) there[0];
            all.put(type, new Object[] {made});
            return made;
        }
    }

    public void remove(Class<?> type) { synchronized (all) { all.remove(type); } }
}
