// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class HashMap<K, V> extends AbstractMap<K, V> implements Cloneable, java.io.Serializable {
    static class Node<K, V> implements Entry<K, V> {
        final K key;
        final int hash;
        V value;
        Node<K, V> next;
        /** The entries before and after it, if the map keeps an order. */
        Node<K, V> before, after;

        Node(K key, int hash, V value, Node<K, V> next) {
            this.key = key;
            this.hash = hash;
            this.value = value;
            this.next = next;
        }

        public K getKey() { return key; }
        public V getValue() { return value; }

        public V setValue(V value) {
            V old = this.value;
            this.value = value;
            return old;
        }

        public boolean equals(Object other) { return same(this, other); }
        public int hashCode() { return AbstractMap.hash(this); }
        public String toString() { return key + "=" + value; }
    }

    private Node<K, V>[] table;
    private int size;
    int changes;

    public HashMap() {
        this(8);
    }

    @SuppressWarnings("unchecked")
    public HashMap(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Illegal initial capacity: " + capacity);
        int room = 16;
        while (room < capacity && room < 1 << 20) room <<= 1;
        table = new Node[room];
    }

    public HashMap(int capacity, float load) {
        this(capacity);
    }

    public HashMap(Map<? extends K, ? extends V> other) {
        this(other.size() * 2);
        putAll(other);
    }

    private static int hash(Object key) {
        if (key == null) return 0;
        int hash = key.hashCode();
        return hash ^ hash >>> 16;
    }

    final Node<K, V> node(Object key) {
        int hash = hash(key);
        Node<K, V>[] table = this.table;
        for (Node<K, V> node = table[hash & table.length - 1]; node != null; node = node.next) {
            if (node.hash == hash && (node.key == key || key != null && key.equals(node.key))) return node;
        }
        return null;
    }

    /** What a map that keeps an order does for a new entry, one that was used, and one that goes. */
    void added(Node<K, V> node) {}
    void used(Node<K, V> node) {}
    void removed(Node<K, V> node) {}

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
    public boolean containsKey(Object key) { return node(key) != null; }

    public V get(Object key) {
        Node<K, V> node = node(key);
        if (node == null) return null;
        used(node);
        return node.value;
    }

    public V put(K key, V value) {
        Node<K, V> node = node(key);
        if (node != null) {
            V old = node.value;
            node.value = value;
            used(node);
            return old;
        }
        if (size >= table.length * 3 / 4) grow();
        int hash = hash(key), spot = hash & table.length - 1;
        table[spot] = node = new Node<>(key, hash, value, table[spot]);
        size++;
        changes++;
        added(node);
        return null;
    }

    @SuppressWarnings("unchecked")
    private void grow() {
        Node<K, V>[] larger = new Node[table.length * 2];
        for (Node<K, V> first : table) {
            while (first != null) {
                Node<K, V> next = first.next;
                int spot = first.hash & larger.length - 1;
                first.next = larger[spot];
                larger[spot] = first;
                first = next;
            }
        }
        table = larger;
    }

    final Node<K, V> take(Object key) {
        Node<K, V> node = node(key);
        if (node == null) return null;
        int spot = node.hash & table.length - 1;
        if (table[spot] == node) {
            table[spot] = node.next;
        } else {
            Node<K, V> before = table[spot];
            while (before.next != node) before = before.next;
            before.next = node.next;
        }
        size--;
        changes++;
        removed(node);
        return node;
    }

    public V remove(Object key) {
        Node<K, V> node = take(key);
        return node == null ? null : node.value;
    }

    public void clear() {
        for (int i = 0; i < table.length; i++) table[i] = null;
        size = 0;
        changes++;
    }

    public Object clone() {
        return new HashMap<>(this);
    }

    Iterator<Entry<K, V>> walk() {
        return new Walk();
    }

    private final class Walk implements Iterator<Entry<K, V>> {
        private int spot;
        private Node<K, V> next, last;
        private int expected = changes;

        Walk() {
            search();
        }

        private void search() {
            while (next == null && spot < table.length) next = table[spot++];
        }

        public boolean hasNext() {
            return next != null;
        }

        public Entry<K, V> next() {
            if (changes != expected) throw new ConcurrentModificationException();
            if (next == null) throw new NoSuchElementException();
            last = next;
            next = next.next;
            search();
            return last;
        }

        public void remove() {
            if (last == null) throw new IllegalStateException();
            if (changes != expected) throw new ConcurrentModificationException();
            take(last.key);
            last = null;
            expected = changes;
        }
    }

    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<Entry<K, V>>() {
            public int size() { return size; }
            public void clear() { HashMap.this.clear(); }
            public Iterator<Entry<K, V>> iterator() { return walk(); }

            public boolean contains(Object other) {
                if (!(other instanceof Entry)) return false;
                Node<K, V> node = node(((Entry<?, ?>) other).getKey());
                return node != null && node.equals(other);
            }
        };
    }
}
