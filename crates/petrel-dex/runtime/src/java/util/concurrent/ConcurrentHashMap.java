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

    /** The keys, and for `newKeySet` also a way to add some. */
    public static final class KeySetView<K, V> extends java.util.AbstractSet<K> implements Set<K>, java.io.Serializable {
        private final ConcurrentHashMap<K, V> map;
        private final V value;

        KeySetView(ConcurrentHashMap<K, V> map, V value) {
            this.map = map;
            this.value = value;
        }

        public ConcurrentHashMap<K, V> getMap() { return map; }
        public V getMappedValue() { return value; }
        public int size() { return map.size(); }
        public boolean contains(Object key) { return map.containsKey(key); }
        public boolean remove(Object key) { return map.remove(key) != null; }
        public void clear() { map.clear(); }

        public boolean add(K key) {
            if (value == null) throw new UnsupportedOperationException();
            return map.putIfAbsent(key, value) == null;
        }

        public Iterator<K> iterator() {
            Iterator<Entry<K, V>> all = map.entrySet().iterator();
            return new Iterator<K>() {
                public boolean hasNext() { return all.hasNext(); }
                public K next() { return all.next().getKey(); }
                public void remove() { all.remove(); }
            };
        }
    }

    public static <T> KeySetView<T, Boolean> newKeySet() { return new KeySetView<>(new ConcurrentHashMap<T, Boolean>(), Boolean.TRUE); }
    public static <T> KeySetView<T, Boolean> newKeySet(int size) { return newKeySet(); }
    public KeySetView<K, V> keySet() { return new KeySetView<>(this, null); }
    public KeySetView<K, V> keySet(V value) { return new KeySetView<>(this, Objects.requireNonNull(value)); }
    public long mappingCount() { return size(); }
    public synchronized V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> join) { return ConcurrentMap.super.merge(key, value, join); }
    public synchronized V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> change) { return ConcurrentMap.super.computeIfPresent(key, change); }
    public V getOrDefault(Object key, V or) { V out = get(key); return out == null ? or : out; }

    public int size() { return map.size(); }
    public boolean contains(Object value) { return containsValue(value); }
    public synchronized V get(Object key) { return map.get(Objects.requireNonNull(key)); }
    public synchronized boolean containsKey(Object key) { return map.containsKey(Objects.requireNonNull(key)); }
    public synchronized V put(K key, V value) { return map.put(Objects.requireNonNull(key), Objects.requireNonNull(value)); }
    public synchronized V remove(Object key) { return map.remove(Objects.requireNonNull(key)); }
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
    public void forEach(long many, java.util.function.BiConsumer<? super K, ? super V> f) { forEach(f); }
    public <U> void forEach(long many, BiFunction<? super K, ? super V, ? extends U> change, java.util.function.Consumer<? super U> f) { for (Entry<K, V> one : entrySet()) { U made = change.apply(one.getKey(), one.getValue()); if (made != null) f.accept(made); } }
    public <U> U search(long many, BiFunction<? super K, ? super V, ? extends U> f) { for (Entry<K, V> one : entrySet()) { U found = f.apply(one.getKey(), one.getValue()); if (found != null) return found; } return null; }
    public <U> U reduce(long many, BiFunction<? super K, ? super V, ? extends U> change, BiFunction<? super U, ? super U, ? extends U> join) { U out = null; for (Entry<K, V> one : entrySet()) { U made = change.apply(one.getKey(), one.getValue()); if (made != null) out = out == null ? made : join.apply(out, made); } return out; }
    public double reduceToDouble(long many, java.util.function.ToDoubleBiFunction<? super K, ? super V> change, double first, java.util.function.DoubleBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsDouble(first, change.applyAsDouble(one.getKey(), one.getValue())); return first; }
    public long reduceToLong(long many, java.util.function.ToLongBiFunction<? super K, ? super V> change, long first, java.util.function.LongBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsLong(first, change.applyAsLong(one.getKey(), one.getValue())); return first; }
    public int reduceToInt(long many, java.util.function.ToIntBiFunction<? super K, ? super V> change, int first, java.util.function.IntBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsInt(first, change.applyAsInt(one.getKey(), one.getValue())); return first; }
    public void forEachKey(long many, java.util.function.Consumer<? super K> f) { for (K one : keySet()) f.accept(one); }
    public <U> void forEachKey(long many, Function<? super K, ? extends U> change, java.util.function.Consumer<? super U> f) { for (K one : keySet()) { U made = change.apply(one); if (made != null) f.accept(made); } }
    public <U> U searchKeys(long many, Function<? super K, ? extends U> f) { for (K one : keySet()) { U found = f.apply(one); if (found != null) return found; } return null; }
    public K reduceKeys(long many, BiFunction<? super K, ? super K, ? extends K> join) { K out = null; for (K one : keySet()) out = out == null ? one : join.apply(out, one); return out; }
    public <U> U reduceKeys(long many, Function<? super K, ? extends U> change, BiFunction<? super U, ? super U, ? extends U> join) { U out = null; for (K one : keySet()) { U made = change.apply(one); if (made != null) out = out == null ? made : join.apply(out, made); } return out; }
    public double reduceKeysToDouble(long many, java.util.function.ToDoubleFunction<? super K> change, double first, java.util.function.DoubleBinaryOperator join) { for (K one : keySet()) first = join.applyAsDouble(first, change.applyAsDouble(one)); return first; }
    public long reduceKeysToLong(long many, java.util.function.ToLongFunction<? super K> change, long first, java.util.function.LongBinaryOperator join) { for (K one : keySet()) first = join.applyAsLong(first, change.applyAsLong(one)); return first; }
    public int reduceKeysToInt(long many, java.util.function.ToIntFunction<? super K> change, int first, java.util.function.IntBinaryOperator join) { for (K one : keySet()) first = join.applyAsInt(first, change.applyAsInt(one)); return first; }
    public void forEachValue(long many, java.util.function.Consumer<? super V> f) { for (V one : values()) f.accept(one); }
    public <U> void forEachValue(long many, Function<? super V, ? extends U> change, java.util.function.Consumer<? super U> f) { for (V one : values()) { U made = change.apply(one); if (made != null) f.accept(made); } }
    public <U> U searchValues(long many, Function<? super V, ? extends U> f) { for (V one : values()) { U found = f.apply(one); if (found != null) return found; } return null; }
    public V reduceValues(long many, BiFunction<? super V, ? super V, ? extends V> join) { V out = null; for (V one : values()) out = out == null ? one : join.apply(out, one); return out; }
    public <U> U reduceValues(long many, Function<? super V, ? extends U> change, BiFunction<? super U, ? super U, ? extends U> join) { U out = null; for (V one : values()) { U made = change.apply(one); if (made != null) out = out == null ? made : join.apply(out, made); } return out; }
    public double reduceValuesToDouble(long many, java.util.function.ToDoubleFunction<? super V> change, double first, java.util.function.DoubleBinaryOperator join) { for (V one : values()) first = join.applyAsDouble(first, change.applyAsDouble(one)); return first; }
    public long reduceValuesToLong(long many, java.util.function.ToLongFunction<? super V> change, long first, java.util.function.LongBinaryOperator join) { for (V one : values()) first = join.applyAsLong(first, change.applyAsLong(one)); return first; }
    public int reduceValuesToInt(long many, java.util.function.ToIntFunction<? super V> change, int first, java.util.function.IntBinaryOperator join) { for (V one : values()) first = join.applyAsInt(first, change.applyAsInt(one)); return first; }
    public void forEachEntry(long many, java.util.function.Consumer<? super Entry<K, V>> f) { for (Entry<K, V> one : entrySet()) f.accept(one); }
    public <U> void forEachEntry(long many, Function<Entry<K, V>, ? extends U> change, java.util.function.Consumer<? super U> f) { for (Entry<K, V> one : entrySet()) { U made = change.apply(one); if (made != null) f.accept(made); } }
    public <U> U searchEntries(long many, Function<Entry<K, V>, ? extends U> f) { for (Entry<K, V> one : entrySet()) { U found = f.apply(one); if (found != null) return found; } return null; }
    public Entry<K, V> reduceEntries(long many, BiFunction<Entry<K, V>, Entry<K, V>, ? extends Entry<K, V>> join) { Entry<K, V> out = null; for (Entry<K, V> one : entrySet()) out = out == null ? one : join.apply(out, one); return out; }
    public <U> U reduceEntries(long many, Function<Entry<K, V>, ? extends U> change, BiFunction<? super U, ? super U, ? extends U> join) { U out = null; for (Entry<K, V> one : entrySet()) { U made = change.apply(one); if (made != null) out = out == null ? made : join.apply(out, made); } return out; }
    public double reduceEntriesToDouble(long many, java.util.function.ToDoubleFunction<Entry<K, V>> change, double first, java.util.function.DoubleBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsDouble(first, change.applyAsDouble(one)); return first; }
    public long reduceEntriesToLong(long many, java.util.function.ToLongFunction<Entry<K, V>> change, long first, java.util.function.LongBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsLong(first, change.applyAsLong(one)); return first; }
    public int reduceEntriesToInt(long many, java.util.function.ToIntFunction<Entry<K, V>> change, int first, java.util.function.IntBinaryOperator join) { for (Entry<K, V> one : entrySet()) first = join.applyAsInt(first, change.applyAsInt(one)); return first; }
}
