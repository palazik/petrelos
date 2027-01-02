// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface NavigableSet<E> extends SortedSet<E> {
    E lower(E item);
    E floor(E item);
    E ceiling(E item);
    E higher(E item);
    E pollFirst();
    E pollLast();
    NavigableSet<E> descendingSet();
    Iterator<E> descendingIterator();
    NavigableSet<E> subSet(E from, boolean with, E to, boolean withTo);
    NavigableSet<E> headSet(E to, boolean with);
    NavigableSet<E> tailSet(E from, boolean with);
    default NavigableSet<E> reversed() { return descendingSet(); }
    default E removeFirst() { if (isEmpty()) throw new NoSuchElementException(); return pollFirst(); }
    default E removeLast() { if (isEmpty()) throw new NoSuchElementException(); return pollLast(); }
}
