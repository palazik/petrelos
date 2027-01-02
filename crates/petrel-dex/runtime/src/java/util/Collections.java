// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class Collections {
    private Collections() {}

    /** Collections that refuse every change. */
    static class Fixed<E> extends AbstractCollection<E> {
        final Collection<? extends E> all;

        Fixed(Collection<? extends E> all) {
            this.all = Objects.requireNonNull(all);
        }

        public int size() { return all.size(); }
        public boolean contains(Object item) { return all.contains(item); }
        public boolean add(E item) { throw new UnsupportedOperationException(); }
        public boolean remove(Object item) { throw new UnsupportedOperationException(); }
        public void clear() { throw new UnsupportedOperationException(); }
        public boolean addAll(Collection<? extends E> more) { throw new UnsupportedOperationException(); }
        public boolean removeAll(Collection<?> less) { throw new UnsupportedOperationException(); }
        public boolean retainAll(Collection<?> less) { throw new UnsupportedOperationException(); }
        public boolean removeIf(java.util.function.Predicate<? super E> test) { throw new UnsupportedOperationException(); }
        public Iterator<E> iterator() { return fixed(all.iterator()); }
    }

    private static <E> Iterator<E> fixed(final Iterator<? extends E> all) {
        return new Iterator<E>() {
            public boolean hasNext() { return all.hasNext(); }
            public E next() { return all.next(); }
            public void remove() { throw new UnsupportedOperationException(); }
        };
    }

    static class FixedSet<E> extends Fixed<E> implements Set<E> {
        FixedSet(Collection<? extends E> all) {
            super(all);
        }

        public boolean equals(Object other) { return other == this || all.equals(other); }
        public int hashCode() { return all.hashCode(); }
    }

    private static class FixedList<E> extends AbstractList<E> implements RandomAccess {
        final List<? extends E> all;

        FixedList(List<? extends E> all) {
            this.all = Objects.requireNonNull(all);
        }

        public int size() { return all.size(); }
        public E get(int index) { return all.get(index); }
        public boolean contains(Object item) { return all.contains(item); }
        public boolean remove(Object item) { throw new UnsupportedOperationException(); }
        public void clear() { throw new UnsupportedOperationException(); }
        public void sort(Comparator<? super E> order) { throw new UnsupportedOperationException(); }
        public boolean addAll(Collection<? extends E> more) { throw new UnsupportedOperationException(); }
        public boolean addAll(int index, Collection<? extends E> more) { throw new UnsupportedOperationException(); }
        public boolean removeAll(Collection<?> less) { throw new UnsupportedOperationException(); }
        public boolean retainAll(Collection<?> less) { throw new UnsupportedOperationException(); }
        public boolean removeIf(java.util.function.Predicate<? super E> test) { throw new UnsupportedOperationException(); }
        public void replaceAll(java.util.function.UnaryOperator<E> change) { throw new UnsupportedOperationException(); }
    }

    static class FixedMap<K, V> extends AbstractMap<K, V> {
        final Map<? extends K, ? extends V> all;

        FixedMap(Map<? extends K, ? extends V> all) {
            this.all = Objects.requireNonNull(all);
        }

        public int size() { return all.size(); }
        public boolean containsKey(Object key) { return all.containsKey(key); }
        public V get(Object key) { return all.get(key); }
        public V remove(Object key) { throw new UnsupportedOperationException(); }
        public void clear() { throw new UnsupportedOperationException(); }
        public void putAll(Map<? extends K, ? extends V> more) { throw new UnsupportedOperationException(); }
        public void replaceAll(java.util.function.BiFunction<? super K, ? super V, ? extends V> change) { throw new UnsupportedOperationException(); }
        public V putIfAbsent(K key, V value) { throw new UnsupportedOperationException(); }
        public boolean remove(Object key, Object value) { throw new UnsupportedOperationException(); }
        public boolean replace(K key, V from, V to) { throw new UnsupportedOperationException(); }
        public V replace(K key, V value) { throw new UnsupportedOperationException(); }
        public V computeIfAbsent(K key, java.util.function.Function<? super K, ? extends V> make) { throw new UnsupportedOperationException(); }
        public V computeIfPresent(K key, java.util.function.BiFunction<? super K, ? super V, ? extends V> change) { throw new UnsupportedOperationException(); }
        public V compute(K key, java.util.function.BiFunction<? super K, ? super V, ? extends V> change) { throw new UnsupportedOperationException(); }
        public V merge(K key, V value, java.util.function.BiFunction<? super V, ? super V, ? extends V> join) { throw new UnsupportedOperationException(); }

        public Set<Entry<K, V>> entrySet() {
            return new AbstractSet<Entry<K, V>>() {
                public int size() { return all.size(); }
                public void clear() { throw new UnsupportedOperationException(); }

                public Iterator<Entry<K, V>> iterator() {
                    final Iterator<? extends Entry<? extends K, ? extends V>> entries = all.entrySet().iterator();
                    return new Iterator<Entry<K, V>>() {
                        public boolean hasNext() { return entries.hasNext(); }
                        public Entry<K, V> next() { return new AbstractMap.SimpleImmutableEntry<K, V>(entries.next()); }
                    };
                }
            };
        }
    }

    public static final List EMPTY_LIST = new FixedList<>(new ArrayList<>(0));
    public static final Set EMPTY_SET = new FixedSet<>(new HashSet<>());
    public static final Map EMPTY_MAP = new FixedMap<>(new HashMap<>());

    public static <T> List<T> emptyList() { return (List<T>) EMPTY_LIST; }
    public static <T> Set<T> emptySet() { return (Set<T>) EMPTY_SET; }
    public static <K, V> Map<K, V> emptyMap() { return (Map<K, V>) EMPTY_MAP; }
    public static <T> Iterator<T> emptyIterator() { return Collections.<T>emptyList().iterator(); }
    public static <T> ListIterator<T> emptyListIterator() { return Collections.<T>emptyList().listIterator(); }
    public static <T> Enumeration<T> emptyEnumeration() { return enumeration(Collections.<T>emptyList()); }
    public static <T> Collection<T> unmodifiableCollection(Collection<? extends T> all) { return new Fixed<T>(all); }
    public static <T> List<T> unmodifiableList(List<? extends T> all) { return new FixedList<T>(all); }
    public static <T> Set<T> unmodifiableSet(Set<? extends T> all) { return new FixedSet<T>(all); }
    public static <T> SortedSet<T> unmodifiableSortedSet(SortedSet<T> all) { return new Sealed.Sorted<>(all); }
    public static <K, V> Map<K, V> unmodifiableMap(Map<? extends K, ? extends V> all) { return new FixedMap<K, V>(all); }
    public static <K, V> SortedMap<K, V> unmodifiableSortedMap(SortedMap<K, ? extends V> all) { return new Sealed.SortedOf<K, V>(all); }

    public static <T> NavigableSet<T> unmodifiableNavigableSet(NavigableSet<T> all) { return new Sealed.Navigable<>(all); }
    public static <K, V> NavigableMap<K, V> unmodifiableNavigableMap(NavigableMap<K, ? extends V> all) { return new Sealed.NavigableOf<K, V>(all); }
    public static <T> SortedSet<T> emptySortedSet() { return new Sealed.Navigable<>(new TreeSet<T>()); }
    public static <T> NavigableSet<T> emptyNavigableSet() { return new Sealed.Navigable<>(new TreeSet<T>()); }
    public static <K, V> SortedMap<K, V> emptySortedMap() { return new Sealed.NavigableOf<K, V>(new TreeMap<K, V>()); }
    public static <K, V> NavigableMap<K, V> emptyNavigableMap() { return new Sealed.NavigableOf<K, V>(new TreeMap<K, V>()); }
    public static <T> Collection<T> synchronizedCollection(Collection<T> all) { return new Guarded.Plain<>(all, null); }
    public static <T> List<T> synchronizedList(List<T> all) { return all instanceof RandomAccess ? new Guarded.Quick<>(all, null) : new Guarded.OfList<>(all, null); }
    public static <T> Set<T> synchronizedSet(Set<T> all) { return new Guarded.OfSet<>(all, null); }
    public static <K, V> Map<K, V> synchronizedMap(Map<K, V> all) { return new Guarded.OfMap<>(all, null); }
    public static <K, V> SortedMap<K, V> synchronizedSortedMap(SortedMap<K, V> all) { return new Guarded.SortedOf<>(all, null); }
    public static <K, V> NavigableMap<K, V> synchronizedNavigableMap(NavigableMap<K, V> all) { return new Guarded.NavigableOf<>(all, null); }
    public static <T> SortedSet<T> synchronizedSortedSet(SortedSet<T> all) { return new Guarded.Sorted<>(all, null); }
    public static <T> NavigableSet<T> synchronizedNavigableSet(NavigableSet<T> all) { return new Guarded.Navigable<>(all, null); }
    public static <T> Collection<T> checkedCollection(Collection<T> all, Class<T> type) { return new Checked.Plain<>(all, type); }
    public static <T> List<T> checkedList(List<T> all, Class<T> type) { return all instanceof RandomAccess ? new Checked.Quick<>(all, type) : new Checked.OfList<>(all, type); }
    public static <T> Set<T> checkedSet(Set<T> all, Class<T> type) { return new Checked.OfSet<>(all, type); }
    public static <T> SortedSet<T> checkedSortedSet(SortedSet<T> all, Class<T> type) { return new Checked.Sorted<>(all, type); }
    public static <T> NavigableSet<T> checkedNavigableSet(NavigableSet<T> all, Class<T> type) { return new Checked.Navigable<>(all, type); }
    public static <T> Queue<T> checkedQueue(Queue<T> all, Class<T> type) { return new Checked.OfQueue<>(all, type); }
    public static <K, V> Map<K, V> checkedMap(Map<K, V> all, Class<K> key, Class<V> value) { return new Checked.OfMap<>(all, key, value); }
    public static <K, V> SortedMap<K, V> checkedSortedMap(SortedMap<K, V> all, Class<K> key, Class<V> value) { return new Checked.SortedOf<>(all, key, value); }
    public static <K, V> NavigableMap<K, V> checkedNavigableMap(NavigableMap<K, V> all, Class<K> key, Class<V> value) { return new Checked.NavigableOf<>(all, key, value); }

    /** Fixed ones that can be turned. */
    private static class FixedRow<E> extends Fixed<E> implements SequencedCollection<E> {
        private final SequencedCollection<? extends E> row;
        FixedRow(SequencedCollection<? extends E> row) { super(row); this.row = row; }
        public SequencedCollection<E> reversed() { return new FixedRow<>(row.reversed()); }
        public E getFirst() { return row.getFirst(); }
        public E getLast() { return row.getLast(); }
        public E removeFirst() { throw new UnsupportedOperationException(); }
        public E removeLast() { throw new UnsupportedOperationException(); }
    }

    private static final class FixedRowSet<E> extends FixedSet<E> implements SequencedSet<E> {
        private final SequencedSet<? extends E> row;
        FixedRowSet(SequencedSet<? extends E> row) { super(row); this.row = row; }
        public SequencedSet<E> reversed() { return new FixedRowSet<>(row.reversed()); }
        public E getFirst() { return row.getFirst(); }
        public E getLast() { return row.getLast(); }
        public E removeFirst() { throw new UnsupportedOperationException(); }
        public E removeLast() { throw new UnsupportedOperationException(); }
    }

    private static final class FixedRowMap<K, V> extends FixedMap<K, V> implements SequencedMap<K, V> {
        private final SequencedMap<? extends K, ? extends V> row;
        FixedRowMap(SequencedMap<? extends K, ? extends V> row) { super(row); this.row = row; }
        public SequencedMap<K, V> reversed() { return new FixedRowMap<K, V>(row.reversed()); }
        public Entry<K, V> pollFirstEntry() { throw new UnsupportedOperationException(); }
        public Entry<K, V> pollLastEntry() { throw new UnsupportedOperationException(); }
    }

    public static <T> SequencedCollection<T> unmodifiableSequencedCollection(SequencedCollection<? extends T> all) { return new FixedRow<T>(all); }
    public static <T> SequencedSet<T> unmodifiableSequencedSet(SequencedSet<? extends T> all) { return new FixedRowSet<T>(all); }
    public static <K, V> SequencedMap<K, V> unmodifiableSequencedMap(SequencedMap<? extends K, ? extends V> all) { return new FixedRowMap<K, V>(all); }

    public static <E> SequencedSet<E> newSequencedSetFromMap(SequencedMap<E, Boolean> map) {
        if (!map.isEmpty()) throw new IllegalArgumentException("Map is non-empty");
        return new RowSet<>(map);
    }

    private static final class RowSet<E> extends AbstractSet<E> implements SequencedSet<E> {
        private final SequencedMap<E, Boolean> map;
        RowSet(SequencedMap<E, Boolean> map) { this.map = map; }
        public int size() { return map.size(); }
        public boolean contains(Object item) { return map.containsKey(item); }
        public boolean add(E item) { return map.put(item, Boolean.TRUE) == null; }
        public boolean remove(Object item) { return map.remove(item) != null; }
        public void clear() { map.clear(); }
        public Iterator<E> iterator() { return map.keySet().iterator(); }
        public void addFirst(E item) { map.putFirst(item, Boolean.TRUE); }
        public void addLast(E item) { map.putLast(item, Boolean.TRUE); }
        public SequencedSet<E> reversed() { return new RowSet<>(map.reversed()); }
    }

    public static int indexOfSubList(List<?> all, List<?> part) {
        for (int i = 0; i + part.size() <= all.size(); i++) if (all.subList(i, i + part.size()).equals(part)) return i;
        return -1;
    }

    public static int lastIndexOfSubList(List<?> all, List<?> part) {
        for (int i = all.size() - part.size(); i >= 0; i--) if (all.subList(i, i + part.size()).equals(part)) return i;
        return -1;
    }

    public static <T> List<T> singletonList(T item) { return unmodifiableList(Arrays.asList(item)); }

    public static <T> Set<T> singleton(T item) {
        HashSet<T> set = new HashSet<>();
        set.add(item);
        return unmodifiableSet(set);
    }

    public static <K, V> Map<K, V> singletonMap(K key, V value) {
        HashMap<K, V> map = new HashMap<>();
        map.put(key, value);
        return unmodifiableMap(map);
    }

    public static <E> Set<E> newSetFromMap(final Map<E, Boolean> map) {
        if (!map.isEmpty()) throw new IllegalArgumentException("Map is non-empty");
        return new AbstractSet<E>() {
            public int size() { return map.size(); }
            public boolean contains(Object item) { return map.containsKey(item); }
            public boolean add(E item) { return map.put(item, Boolean.TRUE) == null; }
            public boolean remove(Object item) { return map.remove(item) != null; }
            public void clear() { map.clear(); }
            public Iterator<E> iterator() { return map.keySet().iterator(); }
        };
    }

    public static <T> Queue<T> asLifoQueue(final Deque<T> deque) {
        return new AbstractQueue<T>() {
            public int size() { return deque.size(); }
            public boolean offer(T item) { return deque.offerFirst(item); }
            public T poll() { return deque.pollFirst(); }
            public T peek() { return deque.peekFirst(); }
            public Iterator<T> iterator() { return deque.iterator(); }
        };
    }

    public static <T> List<T> nCopies(int count, T item) {
        if (count < 0) throw new IllegalArgumentException("List length = " + count);
        ArrayList<T> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) out.add(item);
        return unmodifiableList(out);
    }

    public static <T> Enumeration<T> enumeration(Collection<T> items) {
        final Iterator<T> all = items.iterator();
        return new Enumeration<T>() {
            public boolean hasMoreElements() { return all.hasNext(); }
            public T nextElement() { return all.next(); }
        };
    }

    public static <T> ArrayList<T> list(Enumeration<T> all) {
        ArrayList<T> out = new ArrayList<>();
        while (all.hasMoreElements()) out.add(all.nextElement());
        return out;
    }

    public static <T extends Comparable<? super T>> void sort(List<T> list) { list.sort(null); }
    public static <T> void sort(List<T> list, Comparator<? super T> order) { list.sort(order); }
    public static <T> Comparator<T> reverseOrder() { return Comparator.<T>petrelNatural().reversed(); }

    public static <T> Comparator<T> reverseOrder(Comparator<T> order) {
        return order == null ? Collections.<T>reverseOrder() : order.reversed();
    }

    public static <T> int binarySearch(List<? extends Comparable<? super T>> list, T key) {
        return binarySearch((List<Object>) (List) list, key, (Comparator<Object>) null);
    }

    public static <T> int binarySearch(List<? extends T> list, T key, Comparator<? super T> order) {
        if (order == null) order = Comparator.petrelNatural();
        int low = 0, high = list.size() - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = order.compare(list.get(middle), key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static void reverse(List<?> list) {
        for (int i = 0, j = list.size() - 1; i < j; i++, j--) swap(list, i, j);
    }

    public static void swap(List<?> list, int i, int j) {
        List<Object> all = (List<Object>) list;
        all.set(i, all.set(j, all.get(i)));
    }

    public static void shuffle(List<?> list) {
        shuffle(list, new Random());
    }

    public static void shuffle(List<?> list, Random random) {
        for (int i = list.size(); i > 1; i--) swap(list, i - 1, random.nextInt(i));
    }

    public static void shuffle(List<?> list, java.util.random.RandomGenerator random) {
        for (int i = list.size(); i > 1; i--) swap(list, i - 1, random.nextInt(i));
    }

    public static void rotate(List<?> list, int by) {
        List<Object> all = (List<Object>) list;
        int size = all.size();
        if (size == 0) return;
        ArrayList<Object> old = new ArrayList<>(all);
        for (int i = 0; i < size; i++) all.set(Math.floorMod(i + by, size), old.get(i));
    }

    public static <T> void fill(List<? super T> list, T item) {
        for (int i = 0; i < list.size(); i++) list.set(i, item);
    }

    public static <T> void copy(List<? super T> to, List<? extends T> from) {
        if (from.size() > to.size()) throw new IndexOutOfBoundsException("Source does not fit in dest");
        for (int i = 0; i < from.size(); i++) to.set(i, from.get(i));
    }

    public static <T> boolean addAll(Collection<? super T> all, T... items) {
        boolean changed = false;
        for (T item : items) changed |= all.add(item);
        return changed;
    }

    public static <T extends Object & Comparable<? super T>> T min(Collection<? extends T> all) {
        return min(all, null);
    }

    public static <T> T min(Collection<? extends T> all, Comparator<? super T> order) {
        if (order == null) order = Comparator.petrelNatural();
        Iterator<? extends T> items = all.iterator();
        T best = items.next();
        while (items.hasNext()) {
            T item = items.next();
            if (order.compare(item, best) < 0) best = item;
        }
        return best;
    }

    public static <T extends Object & Comparable<? super T>> T max(Collection<? extends T> all) {
        return max(all, null);
    }

    public static <T> T max(Collection<? extends T> all, Comparator<? super T> order) {
        return min(all, order == null ? Collections.<T>reverseOrder() : order.reversed());
    }

    public static int frequency(Collection<?> all, Object item) {
        int count = 0;
        for (Object own : all) if (Objects.equals(own, item)) count++;
        return count;
    }

    public static boolean disjoint(Collection<?> a, Collection<?> b) {
        for (Object item : a) if (b.contains(item)) return false;
        return true;
    }

    public static <T> boolean replaceAll(List<T> list, T old, T with) {
        boolean changed = false;
        for (int i = 0; i < list.size(); i++) {
            if (Objects.equals(list.get(i), old)) {
                list.set(i, with);
                changed = true;
            }
        }
        return changed;
    }

    @SuppressWarnings("unchecked") static <K, V> Map<K, V> petrelMap(Object... pairs) {
        LinkedHashMap<K, V> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (map.put((K) Objects.requireNonNull(pairs[i]), (V) Objects.requireNonNull(pairs[i + 1])) != null) throw new IllegalArgumentException("duplicate key: " + pairs[i]);
        }
        return Collections.unmodifiableMap(map);
    }
}
