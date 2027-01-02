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
    private float load = 0.75f;
    int changes;

    public HashMap() {
        this(16);
    }

    @SuppressWarnings("unchecked")
    public HashMap(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Illegal initial capacity: " + capacity);
        int room = 1;
        while (room < capacity && room < 1 << 20) room <<= 1;
        table = new Node[room];
    }

    public HashMap(int capacity, float load) {
        this(capacity);
        if (!(load > 0)) throw new IllegalArgumentException("Illegal load factor: " + load);
        this.load = load;
    }

    /** With room for so many. */
    public static <K, V> HashMap<K, V> newHashMap(int count) { return new HashMap<>(room(count)); }

    static int room(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative number of mappings: " + count);
        return (int) Math.ceil(count / 0.75);
    }

    public HashMap(Map<? extends K, ? extends V> other) {
        this((int) (other.size() / 0.75f + 1));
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
        int hash = hash(key), spot = hash & table.length - 1;
        node = new Node<>(key, hash, value, null);
        Node<K, V> last = table[spot];
        if (last == null) {
            table[spot] = node;
        } else {
            while (last.next != null) last = last.next;
            last.next = node;
        }
        if (++size > (int) (table.length * load)) grow();
        changes++;
        added(node);
        return null;
    }

    @SuppressWarnings("unchecked")
    private void grow() {
        int length = table.length;
        Node<K, V>[] larger = new Node[length * 2];
        for (int i = 0; i < length; i++) {
            // Each place becomes two, and all stay in their order.
            Node<K, V> low = null, high = null, next;
            for (Node<K, V> node = table[i]; node != null; node = next) {
                next = node.next;
                node.next = null;
                if ((node.hash & length) == 0) {
                    if (low == null) larger[i] = node;
                    else low.next = node;
                    low = node;
                } else {
                    if (high == null) larger[i + length] = node;
                    else high.next = node;
                    high = node;
                }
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
