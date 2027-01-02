// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Comparator;
import java.util.Iterator;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;

/** A tree behind a lock. Who goes through it asks for the next key each time, so others may change it meanwhile. */
public class ConcurrentSkipListMap<K, V> extends AbstractMap<K, V> implements ConcurrentNavigableMap<K, V>, Cloneable, java.io.Serializable {
    private final NavigableMap<K, V> on;
    private final Object lock;

    private ConcurrentSkipListMap(NavigableMap<K, V> on, Object lock) {
        this.on = on;
        this.lock = lock;
    }

    public ConcurrentSkipListMap() { this(new TreeMap<K, V>(), new Object()); }
    public ConcurrentSkipListMap(Comparator<? super K> order) { this(new TreeMap<K, V>(order), new Object()); }

    public ConcurrentSkipListMap(Map<? extends K, ? extends V> other) {
        this();
        putAll(other);
    }

    public ConcurrentSkipListMap(SortedMap<K, ? extends V> other) {
        this(other.comparator());
        putAll(other);
    }

    public ConcurrentSkipListMap<K, V> clone() { return new ConcurrentSkipListMap<>((SortedMap<K, V>) this); }

    private static <T> T some(T value) {
        if (value == null) throw new NullPointerException();
        return value;
    }

    private Map.Entry<K, V> still(Map.Entry<K, V> one) { return one == null ? null : new SimpleImmutableEntry<>(one.getKey(), one.getValue()); }

    public int size() { synchronized (lock) { return on.size(); } }
    public boolean isEmpty() { synchronized (lock) { return on.isEmpty(); } }
    public boolean containsKey(Object key) { some(key); synchronized (lock) { return on.containsKey(key); } }
    public V get(Object key) { some(key); synchronized (lock) { return on.get(key); } }
    public V getOrDefault(Object key, V or) { V out = get(key); return out == null ? or : out; }
    public V put(K key, V value) { some(key); some(value); synchronized (lock) { return on.put(key, value); } }
    public V remove(Object key) { some(key); synchronized (lock) { return on.remove(key); } }
    public void clear() { synchronized (lock) { on.clear(); } }
    public V putIfAbsent(K key, V value) { some(key); some(value); synchronized (lock) { return on.putIfAbsent(key, value); } }
    public boolean remove(Object key, Object value) { some(key); synchronized (lock) { return value != null && on.remove(key, value); } }
    public V replace(K key, V value) { some(key); some(value); synchronized (lock) { return on.replace(key, value); } }
    public boolean replace(K key, V from, V to) { some(key); some(from); some(to); synchronized (lock) { return on.replace(key, from, to); } }
    public V computeIfAbsent(K key, Function<? super K, ? extends V> f) { some(key); synchronized (lock) { return on.computeIfAbsent(key, f); } }
    public V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> f) { some(key); synchronized (lock) { return on.computeIfPresent(key, f); } }
    public V compute(K key, BiFunction<? super K, ? super V, ? extends V> f) { some(key); synchronized (lock) { return on.compute(key, f); } }
    public V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> f) { some(key); synchronized (lock) { return on.merge(key, value, f); } }

    public Set<Map.Entry<K, V>> entrySet() {
        return new AbstractSet<Map.Entry<K, V>>() {
            public int size() { return ConcurrentSkipListMap.this.size(); }
            public void clear() { ConcurrentSkipListMap.this.clear(); }

            public Iterator<Map.Entry<K, V>> iterator() {
                return new Iterator<Map.Entry<K, V>>() {
                    private Map.Entry<K, V> next = firstEntry(), last;
                    public boolean hasNext() { return next != null; }

                    public Map.Entry<K, V> next() {
                        if (next == null) throw new NoSuchElementException();
                        last = next;
                        next = higherEntry(last.getKey());
                        return last;
                    }

                    public void remove() {
                        if (last == null) throw new IllegalStateException();
                        ConcurrentSkipListMap.this.remove(last.getKey());
                        last = null;
                    }
                };
            }
        };
    }

    public Comparator<? super K> comparator() { return on.comparator(); }
    public K firstKey() { synchronized (lock) { return on.firstKey(); } }
    public K lastKey() { synchronized (lock) { return on.lastKey(); } }
    public Map.Entry<K, V> firstEntry() { synchronized (lock) { return still(on.firstEntry()); } }
    public Map.Entry<K, V> lastEntry() { synchronized (lock) { return still(on.lastEntry()); } }
    public Map.Entry<K, V> pollFirstEntry() { synchronized (lock) { return still(on.pollFirstEntry()); } }
    public Map.Entry<K, V> pollLastEntry() { synchronized (lock) { return still(on.pollLastEntry()); } }
    public Map.Entry<K, V> lowerEntry(K key) { synchronized (lock) { return still(on.lowerEntry(some(key))); } }
    public Map.Entry<K, V> floorEntry(K key) { synchronized (lock) { return still(on.floorEntry(some(key))); } }
    public Map.Entry<K, V> ceilingEntry(K key) { synchronized (lock) { return still(on.ceilingEntry(some(key))); } }
    public Map.Entry<K, V> higherEntry(K key) { synchronized (lock) { return still(on.higherEntry(some(key))); } }
    public K lowerKey(K key) { synchronized (lock) { return on.lowerKey(some(key)); } }
    public K floorKey(K key) { synchronized (lock) { return on.floorKey(some(key)); } }
    public K ceilingKey(K key) { synchronized (lock) { return on.ceilingKey(some(key)); } }
    public K higherKey(K key) { synchronized (lock) { return on.higherKey(some(key)); } }
    public NavigableSet<K> keySet() { return navigableKeySet(); }
    public NavigableSet<K> navigableKeySet() { return ConcurrentSkipListSet.petrelKeys(this); }
    public NavigableSet<K> descendingKeySet() { return descendingMap().navigableKeySet(); }
    public ConcurrentNavigableMap<K, V> descendingMap() { return new ConcurrentSkipListMap<>(on.descendingMap(), lock); }
    public ConcurrentNavigableMap<K, V> subMap(K from, boolean with, K to, boolean and) { return new ConcurrentSkipListMap<>(on.subMap(some(from), with, some(to), and), lock); }
    public ConcurrentNavigableMap<K, V> headMap(K to, boolean and) { return new ConcurrentSkipListMap<>(on.headMap(some(to), and), lock); }
    public ConcurrentNavigableMap<K, V> tailMap(K from, boolean with) { return new ConcurrentSkipListMap<>(on.tailMap(some(from), with), lock); }
    public ConcurrentNavigableMap<K, V> subMap(K from, K to) { return subMap(from, true, to, false); }
    public ConcurrentNavigableMap<K, V> headMap(K to) { return headMap(to, false); }
    public ConcurrentNavigableMap<K, V> tailMap(K from) { return tailMap(from, true); }
}
