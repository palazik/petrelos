// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/**
 * A map in the order of its keys. They are kept in a list, where a key is found by halving. Parts of the
 * map and the map backwards are views on that list.
 */
public class TreeMap<K, V> extends AbstractMap<K, V> implements NavigableMap<K, V>, Cloneable, java.io.Serializable {
    /** What a map and all its views share. */
    private static final class Rows<K, V> {
        final Comparator<Object> order;
        final boolean natural;
        Object[] keys = new Object[8];
        Object[] values = new Object[8];
        int size;
        int changes;

        @SuppressWarnings("unchecked")
        Rows(Comparator<? super K> order) {
            natural = order == null;
            this.order = natural ? Comparator.petrelNatural() : (Comparator<Object>) order;
        }

        /** How many keys are before this one. With `also` the key itself counts too. */
        int before(Object key, boolean also) {
            int low = 0, high = size;
            while (low < high) {
                int middle = low + high >>> 1;
                int side = order.compare(keys[middle], key);
                if (side < 0 || also && side == 0) low = middle + 1;
                else high = middle;
            }
            return low;
        }

        int find(Object key) {
            int at = before(key, false);
            return at < size && order.compare(keys[at], key) == 0 ? at : -1;
        }

        void add(int at, Object key, Object value) {
            if (size == keys.length) {
                keys = Arrays.copyOf(keys, size * 2);
                values = Arrays.copyOf(values, size * 2);
            }
            System.arraycopy(keys, at, keys, at + 1, size - at);
            System.arraycopy(values, at, values, at + 1, size - at);
            keys[at] = key;
            values[at] = value;
            size++;
            changes++;
        }

        void remove(int at, int count) {
            System.arraycopy(keys, at + count, keys, at, size - at - count);
            System.arraycopy(values, at + count, values, at, size - at - count);
            for (int i = size - count; i < size; i++) keys[i] = values[i] = null;
            size -= count;
            changes++;
        }
    }

    private final Rows<K, V> rows;
    private boolean fromSet, toSet, fromWith, toWith, backwards;
    private Object from, to;

    public TreeMap() {
        this((Comparator<? super K>) null);
    }

    public TreeMap(Comparator<? super K> order) {
        rows = new Rows<>(order);
    }

    public TreeMap(Map<? extends K, ? extends V> other) {
        this();
        putAll(other);
    }

    public TreeMap(SortedMap<K, ? extends V> other) {
        this(other.comparator());
        putAll(other);
    }

    private TreeMap(TreeMap<K, V> other) {
        rows = other.rows;
        fromSet = other.fromSet;
        toSet = other.toSet;
        fromWith = other.fromWith;
        toWith = other.toWith;
        from = other.from;
        to = other.to;
        backwards = other.backwards;
    }

    /** The first row of this view, and the one behind its last. */
    private int start() {
        return fromSet ? rows.before(from, !fromWith) : 0;
    }

    private int end() {
        return toSet ? rows.before(to, toWith) : rows.size;
    }

    private boolean inside(Object key) {
        if (fromSet) {
            int side = rows.order.compare(key, from);
            if (side < 0 || side == 0 && !fromWith) return false;
        }
        if (toSet) {
            int side = rows.order.compare(key, to);
            if (side > 0 || side == 0 && !toWith) return false;
        }
        return true;
    }

    private int find(Object key) {
        int at = rows.size == 0 ? -1 : rows.find(key);
        return at >= 0 && inside(key) ? at : -1;
    }

    private final class Row extends SimpleEntry<K, V> {
        Row(K key, V value) {
            super(key, value);
        }

        public V setValue(V value) {
            int at = rows.find(getKey());
            if (at >= 0) rows.values[at] = value;
            return super.setValue(value);
        }
    }

    @SuppressWarnings("unchecked")
    private Entry<K, V> row(int at) {
        return at < start() || at >= end() ? null : new Row((K) rows.keys[at], (V) rows.values[at]);
    }

    private static <K, V> K key(Entry<K, V> entry) {
        return entry == null ? null : entry.getKey();
    }

    public int size() { return Math.max(0, end() - start()); }
    public boolean containsKey(Object key) { return find(key) >= 0; }

    @SuppressWarnings("unchecked")
    public V get(Object key) {
        int at = find(key);
        return at < 0 ? null : (V) rows.values[at];
    }

    @SuppressWarnings("unchecked")
    public V put(K key, V value) {
        if (!inside(key)) throw new IllegalArgumentException("key out of range");
        if (rows.size == 0) rows.order.compare(key, key);
        int at = rows.before(key, false);
        if (at < rows.size && rows.order.compare(rows.keys[at], key) == 0) {
            V old = (V) rows.values[at];
            rows.values[at] = value;
            return old;
        }
        rows.add(at, key, value);
        return null;
    }

    @SuppressWarnings("unchecked")
    public V remove(Object key) {
        int at = find(key);
        if (at < 0) return null;
        V old = (V) rows.values[at];
        rows.remove(at, 1);
        return old;
    }

    public void clear() {
        rows.remove(start(), size());
    }

    public Comparator<? super K> comparator() {
        if (!backwards) return rows.natural ? null : rows.order;
        return rows.order.reversed();
    }

    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<Entry<K, V>>() {
            public int size() { return TreeMap.this.size(); }
            public void clear() { TreeMap.this.clear(); }

            public Iterator<Entry<K, V>> iterator() {
                return new Iterator<Entry<K, V>>() {
                    private int at = backwards ? end() - 1 : start();
                    private int end = backwards ? start() - 1 : Math.max(at, end());
                    private int expected = rows.changes;
                    private int last = -1;

                    public boolean hasNext() {
                        return backwards ? at > end : at < end;
                    }

                    @SuppressWarnings("unchecked")
                    public Entry<K, V> next() {
                        if (rows.changes != expected) throw new ConcurrentModificationException();
                        if (!hasNext()) throw new NoSuchElementException();
                        last = at;
                        at += backwards ? -1 : 1;
                        return new Row((K) rows.keys[last], (V) rows.values[last]);
                    }

                    public void remove() {
                        if (last < 0) throw new IllegalStateException();
                        rows.remove(last, 1);
                        if (!backwards) {
                            at--;
                            end--;
                        }
                        last = -1;
                        expected = rows.changes;
                    }
                };
            }
        };
    }

    private K some(Entry<K, V> entry) {
        if (entry == null) throw new NoSuchElementException();
        return entry.getKey();
    }

    /** What is handed out alone does not write through. */
    private static <K, V> Entry<K, V> still(Entry<K, V> entry) { return entry == null ? null : new SimpleImmutableEntry<>(entry); }

    private Entry<K, V> take(Entry<K, V> entry) {
        if (entry != null) remove(entry.getKey());
        return entry;
    }

    public Entry<K, V> firstEntry() { return still(row(backwards ? end() - 1 : start())); }
    public Entry<K, V> lastEntry() { return still(row(backwards ? start() : end() - 1)); }
    public K firstKey() { return some(firstEntry()); }
    public K lastKey() { return some(lastEntry()); }
    public Entry<K, V> pollFirstEntry() { return take(firstEntry()); }
    public Entry<K, V> pollLastEntry() { return take(lastEntry()); }

    private Entry<K, V> under(K key, boolean also) {
        return row(Math.min(rows.before(key, also), end()) - 1);
    }

    private Entry<K, V> over(K key, boolean also) {
        return row(Math.max(rows.before(key, !also), start()));
    }

    public Entry<K, V> lowerEntry(K key) { return still(backwards ? over(key, false) : under(key, false)); }
    public Entry<K, V> floorEntry(K key) { return still(backwards ? over(key, true) : under(key, true)); }
    public Entry<K, V> ceilingEntry(K key) { return still(backwards ? under(key, true) : over(key, true)); }
    public Entry<K, V> higherEntry(K key) { return still(backwards ? under(key, false) : over(key, false)); }
    public K lowerKey(K key) { return key(lowerEntry(key)); }
    public K floorKey(K key) { return key(floorEntry(key)); }
    public K ceilingKey(K key) { return key(ceilingEntry(key)); }
    public K higherKey(K key) { return key(higherEntry(key)); }

    public NavigableMap<K, V> descendingMap() {
        TreeMap<K, V> view = new TreeMap<>(this);
        view.backwards = !backwards;
        return view;
    }

    public NavigableMap<K, V> tailMap(K key, boolean with) {
        TreeMap<K, V> view = new TreeMap<>(this);
        if (backwards) view.stop(key, with);
        else view.begin(key, with);
        return view;
    }

    public NavigableMap<K, V> headMap(K key, boolean with) {
        TreeMap<K, V> view = new TreeMap<>(this);
        if (backwards) view.begin(key, with);
        else view.stop(key, with);
        return view;
    }

    private void begin(Object key, boolean with) {
        if (fromSet && rows.order.compare(key, from) < 0) throw new IllegalArgumentException("fromKey out of range");
        fromSet = true;
        fromWith = with;
        from = key;
    }

    private void stop(Object key, boolean with) {
        if (toSet && rows.order.compare(key, to) > 0) throw new IllegalArgumentException("toKey out of range");
        toSet = true;
        toWith = with;
        to = key;
    }

    public NavigableMap<K, V> subMap(K from, boolean with, K to, boolean withTo) {
        int side = rows.order.compare(from, to);
        if (backwards ? side < 0 : side > 0) throw new IllegalArgumentException("fromKey > toKey");
        return tailMap(from, with).headMap(to, withTo);
    }

    public SortedMap<K, V> subMap(K from, K to) { return subMap(from, true, to, false); }
    public SortedMap<K, V> headMap(K to) { return headMap(to, false); }
    public SortedMap<K, V> tailMap(K from) { return tailMap(from, true); }
    public NavigableSet<K> navigableKeySet() { return new TreeSet<K>(this, null); }
    public Set<K> keySet() { return navigableKeySet(); }
    public NavigableSet<K> descendingKeySet() { return descendingMap().navigableKeySet(); }

    public Object clone() {
        TreeMap<K, V> copy = new TreeMap<>((Comparator<? super K>) comparator());
        copy.putAll(this);
        return copy;
    }
}
