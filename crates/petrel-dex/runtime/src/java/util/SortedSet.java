// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface SortedSet<E> extends SequencedSet<E> {
    Comparator<? super E> comparator();
    SortedSet<E> subSet(E from, E to);
    SortedSet<E> headSet(E to);
    SortedSet<E> tailSet(E from);
    E first();
    E last();
    default void addFirst(E item) { throw new UnsupportedOperationException(); }
    default void addLast(E item) { throw new UnsupportedOperationException(); }
    default E getFirst() { return first(); }
    default E getLast() { return last(); }
    default E removeFirst() { E item = first(); remove(item); return item; }
    default E removeLast() { E item = last(); remove(item); return item; }

    default SortedSet<E> reversed() {
        TreeSet<E> out = new TreeSet<>(Collections.reverseOrder(comparator()));
        out.addAll(this);
        return Collections.unmodifiableSortedSet(out);
    }
}
