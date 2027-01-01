// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class AbstractMap<K, V> implements Map<K, V> {
    protected AbstractMap() {}

    public abstract Set<Entry<K, V>> entrySet();

    public static class SimpleEntry<K, V> implements Entry<K, V>, java.io.Serializable {
        private final K key;
        private V value;

        public SimpleEntry(K key, V value) {
            this.key = key;
            this.value = value;
        }

        public SimpleEntry(Entry<? extends K, ? extends V> other) {
            this(other.getKey(), other.getValue());
        }

        public K getKey() { return key; }
        public V getValue() { return value; }

        public V setValue(V value) {
            V old = this.value;
            this.value = value;
            return old;
        }

        public boolean equals(Object other) { return same(this, other); }
        public int hashCode() { return hash(this); }
        public String toString() { return key + "=" + value; }
    }

    public static class SimpleImmutableEntry<K, V> extends SimpleEntry<K, V> {
        public SimpleImmutableEntry(K key, V value) {
            super(key, value);
        }

        public SimpleImmutableEntry(Entry<? extends K, ? extends V> other) {
            super(other);
        }

        public V setValue(V value) {
            throw new UnsupportedOperationException();
        }
    }

    static boolean same(Entry<?, ?> own, Object other) {
        if (!(other instanceof Entry)) return false;
        Entry<?, ?> entry = (Entry<?, ?>) other;
        return Objects.equals(own.getKey(), entry.getKey()) && Objects.equals(own.getValue(), entry.getValue());
    }

    static int hash(Entry<?, ?> own) {
        return Objects.hashCode(own.getKey()) ^ Objects.hashCode(own.getValue());
    }

    private Entry<K, V> find(Object key) {
        for (Entry<K, V> entry : entrySet()) {
            if (Objects.equals(key, entry.getKey())) return entry;
        }
        return null;
    }

    public int size() { return entrySet().size(); }
    public boolean isEmpty() { return size() == 0; }
    public boolean containsKey(Object key) { return find(key) != null; }
    public void clear() { entrySet().clear(); }

    public boolean containsValue(Object value) {
        for (Entry<K, V> entry : entrySet()) {
            if (Objects.equals(value, entry.getValue())) return true;
        }
        return false;
    }

    public V get(Object key) {
        Entry<K, V> entry = find(key);
        return entry == null ? null : entry.getValue();
    }

    public V put(K key, V value) {
        throw new UnsupportedOperationException();
    }

    public V remove(Object key) {
        Iterator<Entry<K, V>> all = entrySet().iterator();
        while (all.hasNext()) {
            Entry<K, V> entry = all.next();
            if (Objects.equals(key, entry.getKey())) {
                V old = entry.getValue();
                all.remove();
                return old;
            }
        }
        return null;
    }

    public void putAll(Map<? extends K, ? extends V> other) {
        for (Entry<? extends K, ? extends V> entry : other.entrySet()) put(entry.getKey(), entry.getValue());
    }

    public Set<K> keySet() {
        return new AbstractSet<K>() {
            public int size() { return AbstractMap.this.size(); }
            public boolean contains(Object key) { return containsKey(key); }
            public void clear() { AbstractMap.this.clear(); }

            public boolean remove(Object key) {
                if (!containsKey(key)) return false;
                AbstractMap.this.remove(key);
                return true;
            }

            public Iterator<K> iterator() {
                final Iterator<Entry<K, V>> all = entrySet().iterator();
                return new Iterator<K>() {
                    public boolean hasNext() { return all.hasNext(); }
                    public K next() { return all.next().getKey(); }
                    public void remove() { all.remove(); }
                };
            }
        };
    }

    public Collection<V> values() {
        return new AbstractCollection<V>() {
            public int size() { return AbstractMap.this.size(); }
            public void clear() { AbstractMap.this.clear(); }

            public Iterator<V> iterator() {
                final Iterator<Entry<K, V>> all = entrySet().iterator();
                return new Iterator<V>() {
                    public boolean hasNext() { return all.hasNext(); }
                    public V next() { return all.next().getValue(); }
                    public void remove() { all.remove(); }
                };
            }
        };
    }

    public boolean equals(Object other) {
        if (other == this) return true;
        if (!(other instanceof Map) || ((Map<?, ?>) other).size() != size()) return false;
        Map<?, ?> map = (Map<?, ?>) other;
        for (Entry<K, V> entry : entrySet()) {
            K key = entry.getKey();
            if (!Objects.equals(entry.getValue(), map.get(key)) || !map.containsKey(key)) return false;
        }
        return true;
    }

    public int hashCode() {
        int hash = 0;
        for (Entry<K, V> entry : entrySet()) hash += entry.hashCode();
        return hash;
    }

    public String toString() {
        StringBuilder out = new StringBuilder("{");
        for (Entry<K, V> entry : entrySet()) {
            if (out.length() > 1) out.append(", ");
            K key = entry.getKey();
            V value = entry.getValue();
            out.append(key == this ? "(this Map)" : key).append('=').append(value == this ? "(this Map)" : value);
        }
        return out.append('}').toString();
    }
}
