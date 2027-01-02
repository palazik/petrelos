// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Supplier;

/** Collections seen from the other end. What is done to one of them is done to the real one. */
class Turned {
    private Turned() {}

    static <K, V> Map.Entry<K, V> first(Iterator<Map.Entry<K, V>> all, boolean take) {
        if (!all.hasNext()) return null;
        Map.Entry<K, V> out = new AbstractMap.SimpleImmutableEntry<K, V>(all.next()) {
            public V setValue(V value) { throw new UnsupportedOperationException("not supported"); }
        };
        if (take) all.remove();
        return out;
    }

    static class OfList<E> extends AbstractList<E> {
        private final List<E> all;
        OfList(List<E> all) { this.all = all; }
        public int size() { return all.size(); }
        public E get(int index) { return all.get(Objects.checkIndex(index, size()) * -1 + size() - 1); }
        public E set(int index, E item) { return all.set(size() - 1 - Objects.checkIndex(index, size()), item); }
        public void add(int index, E item) { if (index < 0 || index > size()) throw new IndexOutOfBoundsException("Index: " + index + " Size: " + size()); all.add(size() - index, item); }
        public E remove(int index) { return all.remove(size() - 1 - Objects.checkIndex(index, size())); }
        public void clear() { all.clear(); }
        public List<E> reversed() { return all; }
    }

    /** One way is how the real one goes, and the other what `back` gives. */
    static class Values<E> extends AbstractCollection<E> implements SequencedCollection<E> {
        final Collection<E> all;
        final Supplier<Iterator<E>> back;
        final boolean turned;

        Values(Collection<E> all, Supplier<Iterator<E>> back, boolean turned) {
            this.all = all;
            this.back = back;
            this.turned = turned;
        }

        public int size() { return all.size(); }
        public boolean contains(Object item) { return all.contains(item); }
        public boolean remove(Object item) { return all.remove(item); }
        public boolean add(E item) { return all.add(item); }
        public void clear() { all.clear(); }
        public Iterator<E> iterator() { return turned ? back.get() : all.iterator(); }
        public SequencedCollection<E> reversed() { return new Values<>(all, back, !turned); }
    }

    static class Around<E> extends Values<E> implements SequencedSet<E> {
        Around(Collection<E> all, Supplier<Iterator<E>> back, boolean turned) { super(all, back, turned); }
        public SequencedSet<E> reversed() { return new Around<>(all, back, !turned); }
        public boolean equals(Object other) { return other == this || other instanceof Set && ((Set<?>) other).size() == size() && containsAll((Set<?>) other); }

        public int hashCode() {
            int hash = 0;
            for (E item : this) hash += Objects.hashCode(item);
            return hash;
        }
    }

    static final class OfSet<E> extends Around<E> {
        private final SequencedSet<E> real;
        OfSet(SequencedSet<E> real, Supplier<Iterator<E>> back) { super(real, back, true); this.real = real; }
        public SequencedSet<E> reversed() { return real; }
        public void addFirst(E item) { real.addLast(item); }
        public void addLast(E item) { real.addFirst(item); }
        public E getLast() { return real.getFirst(); }
        public E removeLast() { return real.removeFirst(); }
    }

    static final class OfMap<K, V> extends AbstractMap<K, V> implements SequencedMap<K, V> {
        private final SequencedMap<K, V> real;
        private final Supplier<Iterator<Entry<K, V>>> back;
        OfMap(SequencedMap<K, V> real, Supplier<Iterator<Entry<K, V>>> back) { this.real = real; this.back = back; }
        public SequencedMap<K, V> reversed() { return real; }
        public int size() { return real.size(); }
        public boolean containsKey(Object key) { return real.containsKey(key); }
        public V get(Object key) { return real.get(key); }
        public V put(K key, V value) { return real.put(key, value); }
        public V remove(Object key) { return real.remove(key); }
        public void clear() { real.clear(); }
        public V putFirst(K key, V value) { return real.putLast(key, value); }
        public V putLast(K key, V value) { return real.putFirst(key, value); }
        public Set<Entry<K, V>> entrySet() { return new Around<>(real.entrySet(), back, true); }
    }

    static final class OfDeque<E> extends AbstractCollection<E> implements Deque<E> {
        private final Deque<E> all;
        OfDeque(Deque<E> all) { this.all = all; }
        public Deque<E> reversed() { return all; }
        public int size() { return all.size(); }
        public Iterator<E> iterator() { return all.descendingIterator(); }
        public Iterator<E> descendingIterator() { return all.iterator(); }
        public void clear() { all.clear(); }
        public boolean add(E item) { all.addFirst(item); return true; }
        public void addFirst(E item) { all.addLast(item); }
        public void addLast(E item) { all.addFirst(item); }
        public boolean offer(E item) { return all.offerFirst(item); }
        public boolean offerFirst(E item) { return all.offerLast(item); }
        public boolean offerLast(E item) { return all.offerFirst(item); }
        public E remove() { return all.removeLast(); }
        public E removeFirst() { return all.removeLast(); }
        public E removeLast() { return all.removeFirst(); }
        public E poll() { return all.pollLast(); }
        public E pollFirst() { return all.pollLast(); }
        public E pollLast() { return all.pollFirst(); }
        public E element() { return all.getLast(); }
        public E getFirst() { return all.getLast(); }
        public E getLast() { return all.getFirst(); }
        public E peek() { return all.peekLast(); }
        public E peekFirst() { return all.peekLast(); }
        public E peekLast() { return all.peekFirst(); }
        public void push(E item) { all.addLast(item); }
        public E pop() { return all.removeLast(); }
        public boolean remove(Object item) { return all.removeLastOccurrence(item); }
        public boolean removeFirstOccurrence(Object item) { return all.removeLastOccurrence(item); }
        public boolean removeLastOccurrence(Object item) { return all.removeFirstOccurrence(item); }
        public boolean contains(Object item) { return all.contains(item); }
    }
}
