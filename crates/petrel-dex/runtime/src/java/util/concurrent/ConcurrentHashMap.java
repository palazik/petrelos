// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

public class ConcurrentHashMap<K, V> extends java.util.AbstractMap<K, V> implements ConcurrentMap<K, V>, java.io.Serializable {
    private final HashMap<K, V> map = new HashMap<>();

    public ConcurrentHashMap() {}

    public ConcurrentHashMap(int size) {}

    public ConcurrentHashMap(int size, float load) {}

    public ConcurrentHashMap(int size, float load, int threads) {}

    public ConcurrentHashMap(Map<? extends K, ? extends V> other) {
        putAll(other);
    }

    public static <T> Set<T> newKeySet() { return Collections.newSetFromMap(new ConcurrentHashMap<T, Boolean>()); }

    public int size() { return map.size(); }
    public boolean contains(Object value) { return containsValue(value); }
    public synchronized V get(Object key) { return map.get(Objects.requireNonNull(key)); }
    public synchronized boolean containsKey(Object key) { return map.containsKey(Objects.requireNonNull(key)); }
    public synchronized V put(K key, V value) { return map.put(Objects.requireNonNull(key), Objects.requireNonNull(value)); }
    public synchronized V remove(Object key) { return map.remove(key); }
    public synchronized void clear() { map.clear(); }
    public synchronized V putIfAbsent(K key, V value) { return ConcurrentMap.super.putIfAbsent(key, value); }
    public synchronized boolean remove(Object key, Object value) { return ConcurrentMap.super.remove(key, value); }
    public synchronized V replace(K key, V value) { return ConcurrentMap.super.replace(key, value); }
    public synchronized boolean replace(K key, V old, V value) { return ConcurrentMap.super.replace(key, old, value); }

    public synchronized V computeIfAbsent(K key, Function<? super K, ? extends V> make) {
        return ConcurrentMap.super.computeIfAbsent(key, make);
    }

    public synchronized V compute(K key, BiFunction<? super K, ? super V, ? extends V> change) {
        return ConcurrentMap.super.compute(key, change);
    }

    public Enumeration<K> keys() { return Collections.enumeration(new ArrayList<>(map.keySet())); }
    public Enumeration<V> elements() { return Collections.enumeration(new ArrayList<>(map.values())); }

    public Set<Entry<K, V>> entrySet() {
        return new java.util.AbstractSet<Entry<K, V>>() {
            public int size() { return map.size(); }
            public void clear() { ConcurrentHashMap.this.clear(); }

            /** Goes through what was there at the start, and may remove from what is there now. */
            public Iterator<Entry<K, V>> iterator() {
                final Iterator<Entry<K, V>> copy = new ArrayList<>(map.entrySet()).iterator();
                return new Iterator<Entry<K, V>>() {
                    private Entry<K, V> last;

                    public boolean hasNext() { return copy.hasNext(); }
                    public Entry<K, V> next() { return last = copy.next(); }
                    public void remove() { ConcurrentHashMap.this.remove(last.getKey()); }
                };
            }
        };
    }
}
