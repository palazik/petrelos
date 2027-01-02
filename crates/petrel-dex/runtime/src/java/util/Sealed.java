// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Sorted collections that nobody can change through them. */
final class Sealed {
    private Sealed() {}

    static class Sorted<E> extends Collections.FixedSet<E> implements SortedSet<E> {
        private final SortedSet<E> on;

        Sorted(SortedSet<E> on) {
            super(on);
            this.on = on;
        }

        public Comparator<? super E> comparator() { return on.comparator(); }
        public E first() { return on.first(); }
        public E last() { return on.last(); }
        public SortedSet<E> subSet(E from, E to) { return new Sorted<>(on.subSet(from, to)); }
        public SortedSet<E> headSet(E to) { return new Sorted<>(on.headSet(to)); }
        public SortedSet<E> tailSet(E from) { return new Sorted<>(on.tailSet(from)); }
    }

    static final class Navigable<E> extends Sorted<E> implements NavigableSet<E> {
        private final NavigableSet<E> on;

        Navigable(NavigableSet<E> on) {
            super(on);
            this.on = on;
        }

        public E lower(E e) { return on.lower(e); }
        public E floor(E e) { return on.floor(e); }
        public E ceiling(E e) { return on.ceiling(e); }
        public E higher(E e) { return on.higher(e); }
        public E pollFirst() { throw new UnsupportedOperationException(); }
        public E pollLast() { throw new UnsupportedOperationException(); }
        public Iterator<E> descendingIterator() { return descendingSet().iterator(); }
        public NavigableSet<E> descendingSet() { return new Navigable<>(on.descendingSet()); }
        public NavigableSet<E> subSet(E from, boolean with, E to, boolean and) { return new Navigable<>(on.subSet(from, with, to, and)); }
        public NavigableSet<E> headSet(E to, boolean and) { return new Navigable<>(on.headSet(to, and)); }
        public NavigableSet<E> tailSet(E from, boolean with) { return new Navigable<>(on.tailSet(from, with)); }
    }

    static class SortedOf<K, V> extends Collections.FixedMap<K, V> implements SortedMap<K, V> {
        private final SortedMap<K, ? extends V> on;

        SortedOf(SortedMap<K, ? extends V> on) {
            super(on);
            this.on = on;
        }

        public Comparator<? super K> comparator() { return on.comparator(); }
        public K firstKey() { return on.firstKey(); }
        public K lastKey() { return on.lastKey(); }
        public SortedMap<K, V> subMap(K from, K to) { return new SortedOf<K, V>(on.subMap(from, to)); }
        public SortedMap<K, V> headMap(K to) { return new SortedOf<K, V>(on.headMap(to)); }
        public SortedMap<K, V> tailMap(K from) { return new SortedOf<K, V>(on.tailMap(from)); }
    }

    static final class NavigableOf<K, V> extends SortedOf<K, V> implements NavigableMap<K, V> {
        private final NavigableMap<K, ? extends V> on;

        NavigableOf(NavigableMap<K, ? extends V> on) {
            super(on);
            this.on = on;
        }

        private Map.Entry<K, V> fixed(Map.Entry<K, ? extends V> one) { return one == null ? null : new AbstractMap.SimpleImmutableEntry<K, V>(one.getKey(), one.getValue()); }
        public Map.Entry<K, V> lowerEntry(K key) { return fixed(on.lowerEntry(key)); }
        public K lowerKey(K key) { return on.lowerKey(key); }
        public Map.Entry<K, V> floorEntry(K key) { return fixed(on.floorEntry(key)); }
        public K floorKey(K key) { return on.floorKey(key); }
        public Map.Entry<K, V> ceilingEntry(K key) { return fixed(on.ceilingEntry(key)); }
        public K ceilingKey(K key) { return on.ceilingKey(key); }
        public Map.Entry<K, V> higherEntry(K key) { return fixed(on.higherEntry(key)); }
        public K higherKey(K key) { return on.higherKey(key); }
        public Map.Entry<K, V> firstEntry() { return fixed(on.firstEntry()); }
        public Map.Entry<K, V> lastEntry() { return fixed(on.lastEntry()); }
        public Map.Entry<K, V> pollFirstEntry() { throw new UnsupportedOperationException(); }
        public Map.Entry<K, V> pollLastEntry() { throw new UnsupportedOperationException(); }
        public NavigableMap<K, V> descendingMap() { return new NavigableOf<K, V>(on.descendingMap()); }
        public NavigableSet<K> navigableKeySet() { return new Navigable<>(on.navigableKeySet()); }
        public NavigableSet<K> descendingKeySet() { return new Navigable<>(on.descendingKeySet()); }
        public NavigableMap<K, V> subMap(K from, boolean with, K to, boolean and) { return new NavigableOf<K, V>(on.subMap(from, with, to, and)); }
        public NavigableMap<K, V> headMap(K to, boolean and) { return new NavigableOf<K, V>(on.headMap(to, and)); }
        public NavigableMap<K, V> tailMap(K from, boolean with) { return new NavigableOf<K, V>(on.tailMap(from, with)); }
    }
}
