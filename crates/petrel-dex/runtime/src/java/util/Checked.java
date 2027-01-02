// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.UnaryOperator;

/** Collections that take nothing of a wrong kind, even from those who do not care about types. */
final class Checked {
    private Checked() {}

    static <E> E typed(E item, Class<?> type, String what) {
        if (item != null && !type.isInstance(item)) throw new ClassCastException("Attempt to insert " + item.getClass() + " " + what + type);
        return item;
    }

    private static final String ELEMENT = "element into collection with element type ";

    static class Plain<E> extends AbstractCollection<E> implements java.io.Serializable {
        final Collection<E> on;
        final Class<E> type;
        Plain(Collection<E> on, Class<E> type) { this.on = Objects.requireNonNull(on); this.type = Objects.requireNonNull(type, "type"); }
        final E typed(E item) { return Checked.typed(item, type, ELEMENT); }
        final Collection<E> all(Collection<? extends E> more) { ArrayList<E> out = new ArrayList<>(more); for (E one : out) typed(one); return out; }
        public int size() { return on.size(); }
        public boolean isEmpty() { return on.isEmpty(); }
        public boolean contains(Object item) { return on.contains(item); }
        public boolean add(E item) { return on.add(typed(item)); }
        public boolean addAll(Collection<? extends E> more) { return on.addAll(all(more)); }
        public boolean remove(Object item) { return on.remove(item); }
        public void clear() { on.clear(); }
        public Iterator<E> iterator() { return on.iterator(); }
        public Object[] toArray() { return on.toArray(); }
        public <T> T[] toArray(T[] out) { return on.toArray(out); }
        public String toString() { return on.toString(); }
    }

    static final class OfQueue<E> extends Plain<E> implements Queue<E> {
        private final Queue<E> on;
        OfQueue(Queue<E> on, Class<E> type) { super(on, type); this.on = on; }
        public boolean offer(E item) { return on.offer(typed(item)); }
        public E poll() { return on.poll(); }
        public E remove() { return on.remove(); }
        public E peek() { return on.peek(); }
        public E element() { return on.element(); }
    }

    static class OfSet<E> extends Plain<E> implements Set<E> {
        OfSet(Collection<E> on, Class<E> type) { super(on, type); }
        public boolean equals(Object other) { return other == this || on.equals(other); }
        public int hashCode() { return on.hashCode(); }
    }

    static class Sorted<E> extends OfSet<E> implements SortedSet<E> {
        private final SortedSet<E> on;
        Sorted(SortedSet<E> on, Class<E> type) { super(on, type); this.on = on; }
        public Comparator<? super E> comparator() { return on.comparator(); }
        public E first() { return on.first(); }
        public E last() { return on.last(); }
        public SortedSet<E> subSet(E from, E to) { return new Sorted<>(on.subSet(from, to), type); }
        public SortedSet<E> headSet(E to) { return new Sorted<>(on.headSet(to), type); }
        public SortedSet<E> tailSet(E from) { return new Sorted<>(on.tailSet(from), type); }
    }

    static final class Navigable<E> extends Sorted<E> implements NavigableSet<E> {
        private final NavigableSet<E> on;
        Navigable(NavigableSet<E> on, Class<E> type) { super(on, type); this.on = on; }
        public E lower(E e) { return on.lower(e); }
        public E floor(E e) { return on.floor(e); }
        public E ceiling(E e) { return on.ceiling(e); }
        public E higher(E e) { return on.higher(e); }
        public E pollFirst() { return on.pollFirst(); }
        public E pollLast() { return on.pollLast(); }
        public Iterator<E> descendingIterator() { return on.descendingIterator(); }
        public NavigableSet<E> descendingSet() { return new Navigable<>(on.descendingSet(), type); }
        public NavigableSet<E> subSet(E from, boolean with, E to, boolean and) { return new Navigable<>(on.subSet(from, with, to, and), type); }
        public NavigableSet<E> headSet(E to, boolean and) { return new Navigable<>(on.headSet(to, and), type); }
        public NavigableSet<E> tailSet(E from, boolean with) { return new Navigable<>(on.tailSet(from, with), type); }
        public NavigableSet<E> subSet(E from, E to) { return subSet(from, true, to, false); }
        public NavigableSet<E> headSet(E to) { return headSet(to, false); }
        public NavigableSet<E> tailSet(E from) { return tailSet(from, true); }
    }

    static class OfList<E> extends AbstractList<E> implements java.io.Serializable {
        final List<E> on;
        final Class<E> type;
        OfList(List<E> on, Class<E> type) { this.on = Objects.requireNonNull(on); this.type = Objects.requireNonNull(type, "type"); }
        private E typed(E item) { return Checked.typed(item, type, ELEMENT); }
        public int size() { return on.size(); }
        public E get(int index) { return on.get(index); }
        public E set(int index, E item) { return on.set(index, typed(item)); }
        public void add(int index, E item) { on.add(index, typed(item)); modCount++; }
        public E remove(int index) { modCount++; return on.remove(index); }
        public boolean addAll(int index, Collection<? extends E> more) { ArrayList<E> out = new ArrayList<>(more); for (E one : out) typed(one); modCount++; return on.addAll(index, out); }
        public boolean addAll(Collection<? extends E> more) { return addAll(size(), more); }
        public void replaceAll(UnaryOperator<E> change) { on.replaceAll(one -> typed(change.apply(one))); }
        public void sort(Comparator<? super E> order) { on.sort(order); }
        public void clear() { modCount++; on.clear(); }
    }

    static final class Quick<E> extends OfList<E> implements RandomAccess { Quick(List<E> on, Class<E> type) { super(on, type); } }

    static class OfMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
        final Map<K, V> on;
        final Class<K> keys;
        final Class<V> values;
        OfMap(Map<K, V> on, Class<K> keys, Class<V> values) { this.on = Objects.requireNonNull(on); this.keys = Objects.requireNonNull(keys); this.values = Objects.requireNonNull(values); }
        private K key(K key) { return typed(key, keys, "key into map with key type "); }
        private V value(V value) { return typed(value, values, "value into map with value type "); }
        public int size() { return on.size(); }
        public boolean containsKey(Object key) { return on.containsKey(key); }
        public V get(Object key) { return on.get(key); }
        public V put(K key, V value) { return on.put(key(key), value(value)); }
        public V remove(Object key) { return on.remove(key); }
        public void clear() { on.clear(); }

        public void putAll(Map<? extends K, ? extends V> more) {
            LinkedHashMap<K, V> out = new LinkedHashMap<>();
            for (Entry<? extends K, ? extends V> one : more.entrySet()) out.put(key(one.getKey()), value(one.getValue()));
            on.putAll(out);
        }

        public Set<Entry<K, V>> entrySet() {
            return new AbstractSet<Entry<K, V>>() {
                public int size() { return on.size(); }
                public void clear() { on.clear(); }

                public Iterator<Entry<K, V>> iterator() {
                    Iterator<Entry<K, V>> all = on.entrySet().iterator();
                    return new Iterator<Entry<K, V>>() {
                        public boolean hasNext() { return all.hasNext(); }
                        public void remove() { all.remove(); }

                        public Entry<K, V> next() {
                            Entry<K, V> one = all.next();
                            return new SimpleEntry<K, V>(one) {
                                public V setValue(V to) { one.setValue(value(to)); return super.setValue(to); }
                            };
                        }
                    };
                }
            };
        }
    }

    static class SortedOf<K, V> extends OfMap<K, V> implements SortedMap<K, V> {
        private final SortedMap<K, V> on;
        SortedOf(SortedMap<K, V> on, Class<K> keys, Class<V> values) { super(on, keys, values); this.on = on; }
        public Comparator<? super K> comparator() { return on.comparator(); }
        public K firstKey() { return on.firstKey(); }
        public K lastKey() { return on.lastKey(); }
        public SortedMap<K, V> subMap(K from, K to) { return new SortedOf<>(on.subMap(from, to), keys, values); }
        public SortedMap<K, V> headMap(K to) { return new SortedOf<>(on.headMap(to), keys, values); }
        public SortedMap<K, V> tailMap(K from) { return new SortedOf<>(on.tailMap(from), keys, values); }
    }

    static final class NavigableOf<K, V> extends SortedOf<K, V> implements NavigableMap<K, V> {
        private final NavigableMap<K, V> on;
        NavigableOf(NavigableMap<K, V> on, Class<K> keys, Class<V> values) { super(on, keys, values); this.on = on; }
        public Entry<K, V> lowerEntry(K key) { return on.lowerEntry(key); }
        public K lowerKey(K key) { return on.lowerKey(key); }
        public Entry<K, V> floorEntry(K key) { return on.floorEntry(key); }
        public K floorKey(K key) { return on.floorKey(key); }
        public Entry<K, V> ceilingEntry(K key) { return on.ceilingEntry(key); }
        public K ceilingKey(K key) { return on.ceilingKey(key); }
        public Entry<K, V> higherEntry(K key) { return on.higherEntry(key); }
        public K higherKey(K key) { return on.higherKey(key); }
        public Entry<K, V> firstEntry() { return on.firstEntry(); }
        public Entry<K, V> lastEntry() { return on.lastEntry(); }
        public Entry<K, V> pollFirstEntry() { return on.pollFirstEntry(); }
        public Entry<K, V> pollLastEntry() { return on.pollLastEntry(); }
        public NavigableMap<K, V> descendingMap() { return new NavigableOf<>(on.descendingMap(), keys, values); }
        public NavigableSet<K> navigableKeySet() { return new Navigable<>(on.navigableKeySet(), keys); }
        public NavigableSet<K> descendingKeySet() { return new Navigable<>(on.descendingKeySet(), keys); }
        public NavigableMap<K, V> subMap(K from, boolean with, K to, boolean and) { return new NavigableOf<>(on.subMap(from, with, to, and), keys, values); }
        public NavigableMap<K, V> headMap(K to, boolean and) { return new NavigableOf<>(on.headMap(to, and), keys, values); }
        public NavigableMap<K, V> tailMap(K from, boolean with) { return new NavigableOf<>(on.tailMap(from, with), keys, values); }
        public NavigableMap<K, V> subMap(K from, K to) { return subMap(from, true, to, false); }
        public NavigableMap<K, V> headMap(K to) { return headMap(to, false); }
        public NavigableMap<K, V> tailMap(K from) { return tailMap(from, true); }
    }
}
