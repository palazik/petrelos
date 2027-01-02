// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.AbstractSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.NavigableSet;
import java.util.SortedSet;

public class ConcurrentSkipListSet<E> extends AbstractSet<E> implements NavigableSet<E>, Cloneable, java.io.Serializable {
    private final ConcurrentNavigableMap<E, Object> map;

    public ConcurrentSkipListSet() { map = new ConcurrentSkipListMap<>(); }
    public ConcurrentSkipListSet(Comparator<? super E> order) { map = new ConcurrentSkipListMap<>(order); }

    public ConcurrentSkipListSet(Collection<? extends E> all) {
        this();
        addAll(all);
    }

    public ConcurrentSkipListSet(SortedSet<E> all) {
        this(all.comparator());
        addAll(all);
    }

    private ConcurrentSkipListSet(java.util.NavigableMap<E, Object> map) { this.map = (ConcurrentNavigableMap<E, Object>) map; }

    public ConcurrentSkipListSet<E> clone() { return new ConcurrentSkipListSet<>((SortedSet<E>) this); }
    /** The keys of a map. Nothing can be added to them. */
    @SuppressWarnings("unchecked") static <K> ConcurrentSkipListSet<K> petrelKeys(ConcurrentNavigableMap<K, ?> map) {
        return new ConcurrentSkipListSet<K>((java.util.NavigableMap<K, Object>) map) {
            public boolean add(K key) { throw new UnsupportedOperationException(); }
        };
    }

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public boolean contains(Object o) { return map.containsKey(o); }
    public boolean add(E e) { return map.putIfAbsent(e, Boolean.TRUE) == null; }
    public boolean remove(Object o) { return map.remove(o) != null; }
    public void clear() { map.clear(); }
    public Iterator<E> iterator() { return keys(map); }
    public Iterator<E> descendingIterator() { return keys(map.descendingMap()); }

    private Iterator<E> keys(ConcurrentNavigableMap<E, Object> map) {
        Iterator<java.util.Map.Entry<E, Object>> all = map.entrySet().iterator();
        return new Iterator<E>() {
            public boolean hasNext() { return all.hasNext(); }
            public E next() { return all.next().getKey(); }
            public void remove() { all.remove(); }
        };
    }

    public E lower(E e) { return map.lowerKey(e); }
    public E floor(E e) { return map.floorKey(e); }
    public E ceiling(E e) { return map.ceilingKey(e); }
    public E higher(E e) { return map.higherKey(e); }

    public E pollFirst() {
        java.util.Map.Entry<E, Object> out = map.pollFirstEntry();
        return out == null ? null : out.getKey();
    }

    public E pollLast() {
        java.util.Map.Entry<E, Object> out = map.pollLastEntry();
        return out == null ? null : out.getKey();
    }

    public Comparator<? super E> comparator() { return map.comparator(); }
    public E first() { return map.firstKey(); }
    public E last() { return map.lastKey(); }
    public NavigableSet<E> subSet(E from, boolean with, E to, boolean and) { return new ConcurrentSkipListSet<E>(map.subMap(from, with, to, and)); }
    public NavigableSet<E> headSet(E to, boolean and) { return new ConcurrentSkipListSet<E>(map.headMap(to, and)); }
    public NavigableSet<E> tailSet(E from, boolean with) { return new ConcurrentSkipListSet<E>(map.tailMap(from, with)); }
    public NavigableSet<E> subSet(E from, E to) { return subSet(from, true, to, false); }
    public NavigableSet<E> headSet(E to) { return headSet(to, false); }
    public NavigableSet<E> tailSet(E from) { return tailSet(from, true); }
    public NavigableSet<E> descendingSet() { return new ConcurrentSkipListSet<E>(map.descendingMap()); }
}
