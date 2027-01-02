// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Collections that only one thread at a time uses. */
final class Guarded {
    private Guarded() {}

    static class Plain<E> implements Collection<E>, java.io.Serializable {
        final Collection<E> on;
        final Object lock;

        Plain(Collection<E> on, Object lock) {
            this.on = Objects.requireNonNull(on);
            this.lock = lock == null ? this : lock;
        }

        public int size() { synchronized (lock) { return on.size(); } }
        public boolean isEmpty() { synchronized (lock) { return on.isEmpty(); } }
        public boolean contains(Object o) { synchronized (lock) { return on.contains(o); } }
        public Object[] toArray() { synchronized (lock) { return on.toArray(); } }
        public <T> T[] toArray(T[] out) { synchronized (lock) { return on.toArray(out); } }
        public boolean add(E e) { synchronized (lock) { return on.add(e); } }
        public boolean remove(Object o) { synchronized (lock) { return on.remove(o); } }
        public boolean containsAll(Collection<?> all) { synchronized (lock) { return on.containsAll(all); } }
        public boolean addAll(Collection<? extends E> all) { synchronized (lock) { return on.addAll(all); } }
        public boolean removeAll(Collection<?> all) { synchronized (lock) { return on.removeAll(all); } }
        public boolean retainAll(Collection<?> all) { synchronized (lock) { return on.retainAll(all); } }
        public void clear() { synchronized (lock) { on.clear(); } }
        public void forEach(Consumer<? super E> f) { synchronized (lock) { on.forEach(f); } }
        public boolean removeIf(Predicate<? super E> f) { synchronized (lock) { return on.removeIf(f); } }
        public String toString() { synchronized (lock) { return on.toString(); } }
        public Iterator<E> iterator() { return on.iterator(); }
        public Spliterator<E> spliterator() { return on.spliterator(); }
        public Stream<E> stream() { return on.stream(); }
        public Stream<E> parallelStream() { return on.parallelStream(); }
    }

    static class OfSet<E> extends Plain<E> implements Set<E> {
        OfSet(Set<E> on, Object lock) { super(on, lock); }
        public boolean equals(Object o) { if (this == o) return true; synchronized (lock) { return on.equals(o); } }
        public int hashCode() { synchronized (lock) { return on.hashCode(); } }
    }

    static class Sorted<E> extends OfSet<E> implements SortedSet<E> {
        private final SortedSet<E> on;

        Sorted(SortedSet<E> on, Object lock) {
            super(on, lock);
            this.on = on;
        }

        public Comparator<? super E> comparator() { synchronized (lock) { return on.comparator(); } }
        public E first() { synchronized (lock) { return on.first(); } }
        public E last() { synchronized (lock) { return on.last(); } }
        public SortedSet<E> subSet(E from, E to) { synchronized (lock) { return new Sorted<>(on.subSet(from, to), lock); } }
        public SortedSet<E> headSet(E to) { synchronized (lock) { return new Sorted<>(on.headSet(to), lock); } }
        public SortedSet<E> tailSet(E from) { synchronized (lock) { return new Sorted<>(on.tailSet(from), lock); } }
    }

    static final class Navigable<E> extends Sorted<E> implements NavigableSet<E> {
        private final NavigableSet<E> on;

        Navigable(NavigableSet<E> on, Object lock) {
            super(on, lock);
            this.on = on;
        }

        public E lower(E e) { synchronized (lock) { return on.lower(e); } }
        public E floor(E e) { synchronized (lock) { return on.floor(e); } }
        public E ceiling(E e) { synchronized (lock) { return on.ceiling(e); } }
        public E higher(E e) { synchronized (lock) { return on.higher(e); } }
        public E pollFirst() { synchronized (lock) { return on.pollFirst(); } }
        public E pollLast() { synchronized (lock) { return on.pollLast(); } }
        public Iterator<E> descendingIterator() { return descendingSet().iterator(); }
        public NavigableSet<E> descendingSet() { synchronized (lock) { return new Navigable<>(on.descendingSet(), lock); } }
        public NavigableSet<E> subSet(E from, boolean with, E to, boolean and) { synchronized (lock) { return new Navigable<>(on.subSet(from, with, to, and), lock); } }
        public NavigableSet<E> headSet(E to, boolean and) { synchronized (lock) { return new Navigable<>(on.headSet(to, and), lock); } }
        public NavigableSet<E> tailSet(E from, boolean with) { synchronized (lock) { return new Navigable<>(on.tailSet(from, with), lock); } }
        public SortedSet<E> subSet(E from, E to) { return subSet(from, true, to, false); }
        public SortedSet<E> headSet(E to) { return headSet(to, false); }
        public SortedSet<E> tailSet(E from) { return tailSet(from, true); }
    }

    static class OfList<E> extends Plain<E> implements List<E> {
        private final List<E> on;

        OfList(List<E> on, Object lock) {
            super(on, lock);
            this.on = on;
        }

        public boolean equals(Object o) { if (this == o) return true; synchronized (lock) { return on.equals(o); } }
        public int hashCode() { synchronized (lock) { return on.hashCode(); } }
        public E get(int index) { synchronized (lock) { return on.get(index); } }
        public E set(int index, E e) { synchronized (lock) { return on.set(index, e); } }
        public void add(int index, E e) { synchronized (lock) { on.add(index, e); } }
        public E remove(int index) { synchronized (lock) { return on.remove(index); } }
        public int indexOf(Object o) { synchronized (lock) { return on.indexOf(o); } }
        public int lastIndexOf(Object o) { synchronized (lock) { return on.lastIndexOf(o); } }
        public boolean addAll(int index, Collection<? extends E> all) { synchronized (lock) { return on.addAll(index, all); } }
        public void replaceAll(UnaryOperator<E> f) { synchronized (lock) { on.replaceAll(f); } }
        public void sort(Comparator<? super E> order) { synchronized (lock) { on.sort(order); } }
        public ListIterator<E> listIterator() { return on.listIterator(); }
        public ListIterator<E> listIterator(int index) { return on.listIterator(index); }
        public List<E> subList(int from, int to) { synchronized (lock) { return new OfList<>(on.subList(from, to), lock); } }
    }

    static final class Quick<E> extends OfList<E> implements RandomAccess {
        Quick(List<E> on, Object lock) { super(on, lock); }
    }

    static class OfMap<K, V> implements Map<K, V>, java.io.Serializable {
        private final Map<K, V> on;
        final Object lock;
        private Set<K> keys;
        private Set<Map.Entry<K, V>> entries;
        private Collection<V> values;

        OfMap(Map<K, V> on, Object lock) {
            this.on = Objects.requireNonNull(on);
            this.lock = lock == null ? this : lock;
        }

        public int size() { synchronized (lock) { return on.size(); } }
        public boolean isEmpty() { synchronized (lock) { return on.isEmpty(); } }
        public boolean containsKey(Object key) { synchronized (lock) { return on.containsKey(key); } }
        public boolean containsValue(Object value) { synchronized (lock) { return on.containsValue(value); } }
        public V get(Object key) { synchronized (lock) { return on.get(key); } }
        public V put(K key, V value) { synchronized (lock) { return on.put(key, value); } }
        public V remove(Object key) { synchronized (lock) { return on.remove(key); } }
        public void putAll(Map<? extends K, ? extends V> all) { synchronized (lock) { on.putAll(all); } }
        public void clear() { synchronized (lock) { on.clear(); } }
        public V getOrDefault(Object key, V or) { synchronized (lock) { return on.getOrDefault(key, or); } }
        public void forEach(BiConsumer<? super K, ? super V> f) { synchronized (lock) { on.forEach(f); } }
        public void replaceAll(BiFunction<? super K, ? super V, ? extends V> f) { synchronized (lock) { on.replaceAll(f); } }
        public V putIfAbsent(K key, V value) { synchronized (lock) { return on.putIfAbsent(key, value); } }
        public boolean remove(Object key, Object value) { synchronized (lock) { return on.remove(key, value); } }
        public boolean replace(K key, V from, V to) { synchronized (lock) { return on.replace(key, from, to); } }
        public V replace(K key, V value) { synchronized (lock) { return on.replace(key, value); } }
        public V computeIfAbsent(K key, Function<? super K, ? extends V> f) { synchronized (lock) { return on.computeIfAbsent(key, f); } }
        public V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> f) { synchronized (lock) { return on.computeIfPresent(key, f); } }
        public V compute(K key, BiFunction<? super K, ? super V, ? extends V> f) { synchronized (lock) { return on.compute(key, f); } }
        public V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> f) { synchronized (lock) { return on.merge(key, value, f); } }
        public int hashCode() { synchronized (lock) { return on.hashCode(); } }
        public String toString() { synchronized (lock) { return on.toString(); } }
        public boolean equals(Object o) { if (this == o) return true; synchronized (lock) { return on.equals(o); } }
        public Set<K> keySet() { synchronized (lock) { return keys == null ? keys = new OfSet<>(on.keySet(), lock) : keys; } }
        public Set<Map.Entry<K, V>> entrySet() { synchronized (lock) { return entries == null ? entries = new OfSet<>(on.entrySet(), lock) : entries; } }
        public Collection<V> values() { synchronized (lock) { return values == null ? values = new Plain<>(on.values(), lock) : values; } }
    }

    static class SortedOf<K, V> extends OfMap<K, V> implements SortedMap<K, V> {
        private final SortedMap<K, V> on;

        SortedOf(SortedMap<K, V> on, Object lock) {
            super(on, lock);
            this.on = on;
        }

        public Comparator<? super K> comparator() { synchronized (lock) { return on.comparator(); } }
        public K firstKey() { synchronized (lock) { return on.firstKey(); } }
        public K lastKey() { synchronized (lock) { return on.lastKey(); } }
        public SortedMap<K, V> subMap(K from, K to) { synchronized (lock) { return new SortedOf<>(on.subMap(from, to), lock); } }
        public SortedMap<K, V> headMap(K to) { synchronized (lock) { return new SortedOf<>(on.headMap(to), lock); } }
        public SortedMap<K, V> tailMap(K from) { synchronized (lock) { return new SortedOf<>(on.tailMap(from), lock); } }
    }

    static final class NavigableOf<K, V> extends SortedOf<K, V> implements NavigableMap<K, V> {
        private final NavigableMap<K, V> on;

        NavigableOf(NavigableMap<K, V> on, Object lock) {
            super(on, lock);
            this.on = on;
        }

        public Map.Entry<K, V> lowerEntry(K key) { synchronized (lock) { return on.lowerEntry(key); } }
        public K lowerKey(K key) { synchronized (lock) { return on.lowerKey(key); } }
        public Map.Entry<K, V> floorEntry(K key) { synchronized (lock) { return on.floorEntry(key); } }
        public K floorKey(K key) { synchronized (lock) { return on.floorKey(key); } }
        public Map.Entry<K, V> ceilingEntry(K key) { synchronized (lock) { return on.ceilingEntry(key); } }
        public K ceilingKey(K key) { synchronized (lock) { return on.ceilingKey(key); } }
        public Map.Entry<K, V> higherEntry(K key) { synchronized (lock) { return on.higherEntry(key); } }
        public K higherKey(K key) { synchronized (lock) { return on.higherKey(key); } }
        public Map.Entry<K, V> firstEntry() { synchronized (lock) { return on.firstEntry(); } }
        public Map.Entry<K, V> lastEntry() { synchronized (lock) { return on.lastEntry(); } }
        public Map.Entry<K, V> pollFirstEntry() { synchronized (lock) { return on.pollFirstEntry(); } }
        public Map.Entry<K, V> pollLastEntry() { synchronized (lock) { return on.pollLastEntry(); } }
        public NavigableMap<K, V> descendingMap() { synchronized (lock) { return new NavigableOf<>(on.descendingMap(), lock); } }
        public NavigableSet<K> navigableKeySet() { synchronized (lock) { return new Navigable<>(on.navigableKeySet(), lock); } }
        public NavigableSet<K> descendingKeySet() { synchronized (lock) { return new Navigable<>(on.descendingKeySet(), lock); } }
        public Set<K> keySet() { return navigableKeySet(); }
        public NavigableMap<K, V> subMap(K from, boolean with, K to, boolean and) { synchronized (lock) { return new NavigableOf<>(on.subMap(from, with, to, and), lock); } }
        public NavigableMap<K, V> headMap(K to, boolean and) { synchronized (lock) { return new NavigableOf<>(on.headMap(to, and), lock); } }
        public NavigableMap<K, V> tailMap(K from, boolean with) { synchronized (lock) { return new NavigableOf<>(on.tailMap(from, with), lock); } }
        public SortedMap<K, V> subMap(K from, K to) { return subMap(from, true, to, false); }
        public SortedMap<K, V> headMap(K to) { return headMap(to, false); }
        public SortedMap<K, V> tailMap(K from) { return tailMap(from, true); }
    }
}
