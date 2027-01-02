// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.lang.ref.WeakReference;

/** A map that does not keep its keys. Entries whose key is gone are dropped now and then. */
public class WeakHashMap<K, V> extends AbstractMap<K, V> {
    private static final class Weak extends WeakReference<Object> {
        final int hash;

        Weak(Object key) {
            super(key);
            hash = Objects.hashCode(key);
        }

        public int hashCode() {
            return hash;
        }

        public boolean equals(Object other) {
            if (other == this) return true;
            if (!(other instanceof Weak)) return false;
            Object key = get();
            return key != null && key.equals(((Weak) other).get());
        }
    }

    private static final Object NULL = new Object();

    private final HashMap<Weak, V> map = new HashMap<>();
    private int next = 32;

    public WeakHashMap() {}

    public WeakHashMap(int capacity) { if (capacity < 0) throw new IllegalArgumentException("Illegal Initial Capacity: " + capacity); }
    public static <K, V> WeakHashMap<K, V> newWeakHashMap(int count) { return new WeakHashMap<>(HashMap.room(count)); }

    private static Weak weak(Object key) {
        return new Weak(key == null ? NULL : key);
    }

    private void tidy() {
        Iterator<Weak> all = map.keySet().iterator();
        while (all.hasNext()) {
            if (all.next().get() == null) all.remove();
        }
        next = map.size() * 2 + 32;
    }

    public int size() { tidy(); return map.size(); }
    public boolean containsKey(Object key) { return map.containsKey(weak(key)); }
    public V get(Object key) { return map.get(weak(key)); }
    public V remove(Object key) { return map.remove(weak(key)); }
    public void clear() { map.clear(); }

    public V put(K key, V value) {
        if (map.size() >= next) tidy();
        return map.put(weak(key), value);
    }

    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<Entry<K, V>>() {
            public int size() {
                return WeakHashMap.this.size();
            }

            @SuppressWarnings("unchecked")
            public Iterator<Entry<K, V>> iterator() {
                final ArrayList<Entry<K, V>> all = new ArrayList<>();
                for (Entry<Weak, V> entry : map.entrySet()) {
                    Object key = entry.getKey().get();
                    if (key != null) all.add(new SimpleEntry<>((K) (key == NULL ? null : key), entry.getValue()));
                }
                return new Iterator<Entry<K, V>>() {
                    int at;

                    public boolean hasNext() { return at < all.size(); }
                    public Entry<K, V> next() { return all.get(at++); }
                    public void remove() { WeakHashMap.this.remove(all.get(at - 1).getKey()); }
                };
            }
        };
    }
    public WeakHashMap(int size, float load) { this(); }
    public WeakHashMap(Map<? extends K, ? extends V> other) { this(); putAll(other); }
}
