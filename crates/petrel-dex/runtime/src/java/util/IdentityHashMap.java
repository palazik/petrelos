// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class IdentityHashMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    /** An object that is only the same as itself. */
    private static final class Same {
        final Object object;

        Same(Object object) {
            this.object = object;
        }

        public boolean equals(Object other) { return other instanceof Same && ((Same) other).object == object; }
        public int hashCode() { return System.identityHashCode(object); }
    }

    private final HashMap<Same, V> map = new HashMap<>();

    public IdentityHashMap() {}

    public IdentityHashMap(int capacity) {}

    public int size() { return map.size(); }
    public boolean containsKey(Object key) { return map.containsKey(new Same(key)); }
    public V get(Object key) { return map.get(new Same(key)); }
    public V put(K key, V value) { return map.put(new Same(key), value); }
    public V remove(Object key) { return map.remove(new Same(key)); }
    public void clear() { map.clear(); }

    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<Entry<K, V>>() {
            public int size() {
                return map.size();
            }

            public Iterator<Entry<K, V>> iterator() {
                final Iterator<Entry<Same, V>> all = map.entrySet().iterator();
                return new Iterator<Entry<K, V>>() {
                    public boolean hasNext() { return all.hasNext(); }
                    public void remove() { all.remove(); }

                    @SuppressWarnings("unchecked")
                    public Entry<K, V> next() {
                        final Entry<Same, V> entry = all.next();
                        return new SimpleEntry<K, V>((K) entry.getKey().object, entry.getValue()) {
                            public V setValue(V value) {
                                entry.setValue(value);
                                return super.setValue(value);
                            }
                        };
                    }
                };
            }
        };
    }
    public IdentityHashMap(Map<? extends K, ? extends V> other) { this(); putAll(other); }
}
