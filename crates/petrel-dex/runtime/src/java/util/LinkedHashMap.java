// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class LinkedHashMap<K, V> extends HashMap<K, V> implements SequencedMap<K, V> {
    private Node<K, V> first, last;
    private final boolean byUse;

    public LinkedHashMap() {
        byUse = false;
    }

    public LinkedHashMap(int capacity) {
        super(capacity);
        byUse = false;
    }

    public LinkedHashMap(int capacity, float load) {
        this(capacity, load, false);
    }

    public LinkedHashMap(int capacity, float load, boolean byUse) {
        super(capacity, load);
        this.byUse = byUse;
    }

    public LinkedHashMap(Map<? extends K, ? extends V> other) {
        this();
        putAll(other);
    }

    protected boolean removeEldestEntry(Entry<K, V> eldest) {
        return false;
    }

    private void append(Node<K, V> node) {
        node.before = last;
        node.after = null;
        if (last == null) first = node;
        else last.after = node;
        last = node;
    }

    void added(Node<K, V> node) {
        append(node);
        if (removeEldestEntry(first)) take(first.key);
    }

    void used(Node<K, V> node) {
        if (!byUse || node == last) return;
        removed(node);
        append(node);
        changes++;
    }

    void removed(Node<K, V> node) {
        if (node.before == null) first = node.after;
        else node.before.after = node.after;
        if (node.after == null) last = node.before;
        else node.after.before = node.before;
    }

    public void clear() {
        super.clear();
        first = last = null;
    }

    public Object clone() {
        return new LinkedHashMap<>(this);
    }

    Iterator<Entry<K, V>> walk() { return walk(false); }

    private Iterator<Entry<K, V>> walk(boolean back) {
        return new Iterator<Entry<K, V>>() {
            private Node<K, V> next = back ? last : first, given;
            private int expected = changes;

            public boolean hasNext() {
                return next != null;
            }

            public Entry<K, V> next() {
                if (changes != expected) throw new ConcurrentModificationException();
                if (next == null) throw new NoSuchElementException();
                given = next;
                next = back ? next.before : next.after;
                return given;
            }

            public void remove() {
                if (given == null) throw new IllegalStateException();
                if (changes != expected) throw new ConcurrentModificationException();
                take(given.key);
                given = null;
                expected = changes;
            }
        };
    }

    public static <K, V> LinkedHashMap<K, V> newLinkedHashMap(int count) { return new LinkedHashMap<>(HashMap.room(count)); }

    private V move(K key, V value, boolean front) {
        boolean had = containsKey(key);
        V old = put(key, value);
        Node<K, V> node = node(key);
        if (node == null || !had && !front) return old;
        removed(node);
        if (front && first != null) {
            node.before = null;
            node.after = first;
            first = first.before = node;
        } else {
            append(node);
        }
        return old;
    }

    public V putFirst(K key, V value) { return move(key, value, true); }
    public V putLast(K key, V value) { return move(key, value, false); }
    public SequencedMap<K, V> reversed() { return new Turned.OfMap<>(this, () -> walk(true)); }
}
