// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.BiFunction;
import java.util.function.Function;

/** The map of the first days: no `null`, one thread at a time, and the newest of the last place comes first. */
public class Hashtable<K, V> extends Dictionary<K, V> implements Map<K, V>, Cloneable, java.io.Serializable {
    private static final class Node<K, V> extends AbstractMap.SimpleEntry<K, V> {
        final int hash;
        Node<K, V> next;
        Node(K key, V value, int hash, Node<K, V> next) { super(key, value); this.hash = hash; this.next = next; }
        public V setValue(V value) { return super.setValue(Objects.requireNonNull(value)); }
    }

    private Node<K, V>[] table;
    private final float load;
    private int count, changes;

    public Hashtable() { this(11, 0.75f); }
    public Hashtable(int capacity) { this(capacity, 0.75f); }

    @SuppressWarnings("unchecked") public Hashtable(int capacity, float load) {
        if (capacity < 0) throw new IllegalArgumentException("Illegal Capacity: " + capacity);
        if (!(load > 0)) throw new IllegalArgumentException("Illegal Load: " + load);
        this.load = load;
        table = new Node[Math.max(1, capacity)];
    }

    public Hashtable(Map<? extends K, ? extends V> other) { this(Math.max(2 * other.size(), 11), 0.75f); putAll(other); }

    private static int spot(int hash, int length) { return (hash & 0x7fffffff) % length; }

    private Node<K, V> node(Object key) {
        int hash = key.hashCode();
        for (Node<K, V> node = table[spot(hash, table.length)]; node != null; node = node.next) if (node.hash == hash && node.getKey().equals(key)) return node;
        return null;
    }

    public synchronized int size() { return count; }
    public synchronized boolean isEmpty() { return count == 0; }
    public synchronized boolean containsKey(Object key) { return node(key) != null; }
    public boolean containsValue(Object value) { return contains(value); }

    public synchronized boolean contains(Object value) {
        Objects.requireNonNull(value);
        for (Iterator<Node<K, V>> all = walk(); all.hasNext(); ) if (all.next().getValue().equals(value)) return true;
        return false;
    }

    public synchronized V get(Object key) {
        Node<K, V> node = node(key);
        return node == null ? null : node.getValue();
    }

    @SuppressWarnings("unchecked") protected void rehash() {
        Node<K, V>[] old = table, more = new Node[old.length * 2 + 1];
        changes++;
        for (int i = old.length - 1; i >= 0; i--) {
            for (Node<K, V> node = old[i], next; node != null; node = next) {
                next = node.next;
                int spot = spot(node.hash, more.length);
                node.next = more[spot];
                more[spot] = node;
            }
        }
        table = more;
    }

    public synchronized V put(K key, V value) {
        Objects.requireNonNull(value);
        Node<K, V> node = node(key);
        if (node != null) return node.setValue(value);
        if (count >= (int) (table.length * load)) rehash();
        int hash = key.hashCode(), spot = spot(hash, table.length);
        table[spot] = new Node<>(key, value, hash, table[spot]);
        count++;
        changes++;
        return null;
    }

    public synchronized V remove(Object key) {
        Node<K, V> node = node(key);
        if (node == null) return null;
        int spot = spot(node.hash, table.length);
        Node<K, V> before = table[spot];
        if (before == node) {
            table[spot] = node.next;
        } else {
            while (before.next != node) before = before.next;
            before.next = node.next;
        }
        count--;
        changes++;
        return node.getValue();
    }

    public synchronized void putAll(Map<? extends K, ? extends V> other) { for (Entry<? extends K, ? extends V> one : other.entrySet()) put(one.getKey(), one.getValue()); }

    public synchronized void clear() {
        Arrays.fill(table, null);
        count = 0;
        changes++;
    }

    private Iterator<Node<K, V>> walk() {
        return new Iterator<Node<K, V>>() {
            private int spot = table.length, expected = changes;
            private Node<K, V> next, last;

            public boolean hasNext() {
                while (next == null && spot > 0) next = table[--spot];
                return next != null;
            }

            public Node<K, V> next() {
                if (changes != expected) throw new ConcurrentModificationException();
                if (!hasNext()) throw new NoSuchElementException("Hashtable Enumerator");
                last = next;
                next = next.next;
                return last;
            }

            public void remove() {
                if (last == null) throw new IllegalStateException("Hashtable Enumerator");
                if (changes != expected) throw new ConcurrentModificationException();
                Hashtable.this.remove(last.getKey());
                expected = changes;
                last = null;
            }
        };
    }

    /** Goes the same way with a part of each entry. */
    private <T> Iterator<T> walk(Function<Node<K, V>, T> part) {
        Iterator<Node<K, V>> all = walk();
        return new Iterator<T>() {
            public boolean hasNext() { return all.hasNext(); }
            public T next() { return part.apply(all.next()); }
            public void remove() { all.remove(); }
        };
    }

    private <T> Enumeration<T> list(Function<Node<K, V>, T> part) {
        Node<K, V>[] now = table;
        return new Enumeration<T>() {
            private int spot = now.length;
            private Node<K, V> next;

            public boolean hasMoreElements() {
                while (next == null && spot > 0) next = now[--spot];
                return next != null;
            }

            public T nextElement() {
                if (!hasMoreElements()) throw new NoSuchElementException("Hashtable Enumerator");
                Node<K, V> one = next;
                next = next.next;
                return part.apply(one);
            }
        };
    }

    public synchronized Enumeration<K> keys() { return list(Node::getKey); }
    public synchronized Enumeration<V> elements() { return list(Node::getValue); }

    public Set<K> keySet() {
        return Collections.synchronizedSet(new AbstractSet<K>() {
            public int size() { return count; }
            public void clear() { Hashtable.this.clear(); }
            public boolean contains(Object key) { return containsKey(key); }
            public boolean remove(Object key) { return Hashtable.this.remove(key) != null; }
            public Iterator<K> iterator() { return walk(Node::getKey); }
        });
    }

    public Collection<V> values() {
        return Collections.synchronizedCollection(new AbstractCollection<V>() {
            public int size() { return count; }
            public void clear() { Hashtable.this.clear(); }
            public Iterator<V> iterator() { return walk(Node::getValue); }
        });
    }

    public Set<Entry<K, V>> entrySet() {
        return Collections.synchronizedSet(new AbstractSet<Entry<K, V>>() {
            public int size() { return count; }
            public void clear() { Hashtable.this.clear(); }
            public Iterator<Entry<K, V>> iterator() { return walk(one -> one); }

            public boolean contains(Object one) {
                Node<K, V> node = one instanceof Entry ? node(((Entry<?, ?>) one).getKey()) : null;
                return node != null && node.equals(one);
            }
        });
    }

    public synchronized boolean equals(Object other) {
        if (other == this) return true;
        if (!(other instanceof Map) || ((Map<?, ?>) other).size() != size()) return false;
        for (Entry<K, V> one : entrySet()) if (!one.getValue().equals(((Map<?, ?>) other).get(one.getKey()))) return false;
        return true;
    }

    public synchronized int hashCode() {
        int hash = 0;
        for (Entry<K, V> one : entrySet()) hash += one.hashCode();
        return hash;
    }

    public synchronized String toString() {
        StringJoiner out = new StringJoiner(", ", "{", "}");
        for (Entry<K, V> one : entrySet()) out.add((one.getKey() == this ? "(this Map)" : one.getKey()) + "=" + (one.getValue() == this ? "(this Map)" : one.getValue()));
        return out.toString();
    }

    public synchronized Object clone() {
        Hashtable<K, V> out = new Hashtable<>(table.length, load);
        // From the oldest to the newest in each place, so that all stay where they are.
        for (int i = 0; i < table.length; i++) {
            ArrayList<Node<K, V>> place = new ArrayList<>();
            for (Node<K, V> node = table[i]; node != null; node = node.next) place.add(node);
            for (int k = place.size() - 1; k >= 0; k--) out.put(place.get(k).getKey(), place.get(k).getValue());
        }
        return out;
    }

    public synchronized V getOrDefault(Object key, V or) { V value = get(key); return value == null ? or : value; }
    public synchronized V putIfAbsent(K key, V value) { Objects.requireNonNull(value); return Map.super.putIfAbsent(key, value); }
    public synchronized boolean remove(Object key, Object value) { Objects.requireNonNull(value); return Map.super.remove(key, value); }
    public synchronized boolean replace(K key, V from, V to) { Objects.requireNonNull(from); Objects.requireNonNull(to); return Map.super.replace(key, from, to); }
    public synchronized V replace(K key, V value) { Objects.requireNonNull(value); return Map.super.replace(key, value); }
    public synchronized V computeIfAbsent(K key, Function<? super K, ? extends V> make) { return Map.super.computeIfAbsent(key, make); }
    public synchronized V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> change) { return Map.super.computeIfPresent(key, change); }
    public synchronized V compute(K key, BiFunction<? super K, ? super V, ? extends V> change) { return Map.super.compute(key, change); }
    public synchronized V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> join) { return Map.super.merge(key, value, join); }
}
