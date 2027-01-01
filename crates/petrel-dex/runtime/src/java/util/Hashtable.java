// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class Hashtable<K, V> extends Dictionary<K, V> implements Map<K, V>, Cloneable, java.io.Serializable {
    private final HashMap<K, V> map = new HashMap<>();

    public Hashtable() {}

    public Hashtable(int capacity) {}

    public Hashtable(int capacity, float load) {}

    public Hashtable(Map<? extends K, ? extends V> other) {
        putAll(other);
    }

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public boolean containsKey(Object key) { return map.containsKey(Objects.requireNonNull(key)); }
    public boolean containsValue(Object value) { return map.containsValue(value); }
    public boolean contains(Object value) { return map.containsValue(value); }
    public V get(Object key) { return map.get(Objects.requireNonNull(key)); }
    public V put(K key, V value) { return map.put(Objects.requireNonNull(key), Objects.requireNonNull(value)); }
    public V remove(Object key) { return map.remove(key); }
    public void putAll(Map<? extends K, ? extends V> other) { map.putAll(other); }
    public void clear() { map.clear(); }
    public Set<K> keySet() { return map.keySet(); }
    public Collection<V> values() { return map.values(); }
    public Set<Entry<K, V>> entrySet() { return map.entrySet(); }
    public Enumeration<K> keys() { return Collections.enumeration(map.keySet()); }
    public Enumeration<V> elements() { return Collections.enumeration(map.values()); }
    public boolean equals(Object other) { return map.equals(other); }
    public int hashCode() { return map.hashCode(); }
    public String toString() { return map.toString(); }
    public Object clone() { return new Hashtable<>(map); }
}
