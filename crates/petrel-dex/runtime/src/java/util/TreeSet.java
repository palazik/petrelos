// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** A set in order. It is the keys of a map. */
public class TreeSet<E> extends AbstractSet<E> implements NavigableSet<E>, Cloneable, java.io.Serializable {
    private final NavigableMap<E, Object> map;

    public TreeSet() {
        map = new TreeMap<>();
    }

    public TreeSet(Comparator<? super E> order) {
        map = new TreeMap<>(order);
    }

    public TreeSet(Collection<? extends E> other) {
        this();
        addAll(other);
    }

    public TreeSet(SortedSet<E> other) {
        this(other.comparator());
        addAll(other);
    }

    @SuppressWarnings("unchecked")
    TreeSet(NavigableMap<E, ?> map, Void mark) {
        this.map = (NavigableMap<E, Object>) map;
    }

    private static <E> E key(Map.Entry<E, ?> entry) {
        return entry == null ? null : entry.getKey();
    }

    public int size() { return map.size(); }
    public boolean contains(Object item) { return map.containsKey(item); }
    public void clear() { map.clear(); }

    public boolean add(E item) {
        if (map.containsKey(item)) return false;
        map.put(item, Boolean.TRUE);
        return true;
    }

    public boolean remove(Object item) {
        if (!map.containsKey(item)) return false;
        map.remove(item);
        return true;
    }

    public Iterator<E> iterator() {
        final Iterator<Map.Entry<E, Object>> all = map.entrySet().iterator();
        return new Iterator<E>() {
            public boolean hasNext() { return all.hasNext(); }
            public E next() { return all.next().getKey(); }
            public void remove() { all.remove(); }
        };
    }

    private NavigableSet<E> view(NavigableMap<E, Object> part) {
        return new TreeSet<E>(part, null);
    }

    public Comparator<? super E> comparator() { return map.comparator(); }
    public E first() { return map.firstKey(); }
    public E last() { return map.lastKey(); }
    public E lower(E item) { return map.lowerKey(item); }
    public E floor(E item) { return map.floorKey(item); }
    public E ceiling(E item) { return map.ceilingKey(item); }
    public E higher(E item) { return map.higherKey(item); }
    public E pollFirst() { return key(map.pollFirstEntry()); }
    public E pollLast() { return key(map.pollLastEntry()); }
    public NavigableSet<E> descendingSet() { return view(map.descendingMap()); }
    public Iterator<E> descendingIterator() { return descendingSet().iterator(); }
    public NavigableSet<E> headSet(E to, boolean with) { return view(map.headMap(to, with)); }
    public NavigableSet<E> tailSet(E from, boolean with) { return view(map.tailMap(from, with)); }
    public SortedSet<E> subSet(E from, E to) { return subSet(from, true, to, false); }
    public SortedSet<E> headSet(E to) { return headSet(to, false); }
    public SortedSet<E> tailSet(E from) { return tailSet(from, true); }

    public NavigableSet<E> subSet(E from, boolean with, E to, boolean withTo) {
        return view(map.subMap(from, with, to, withTo));
    }

    public Object clone() {
        return new TreeSet<E>((SortedSet<E>) this);
    }
}
