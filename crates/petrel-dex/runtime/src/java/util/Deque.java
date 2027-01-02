// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Deque<E> extends Queue<E>, SequencedCollection<E> {
    default Deque<E> reversed() { return new Turned.OfDeque<>(this); }
    void addFirst(E item);
    void addLast(E item);
    boolean offerFirst(E item);
    boolean offerLast(E item);
    E removeFirst();
    E removeLast();
    E pollFirst();
    E pollLast();
    E getFirst();
    E getLast();
    E peekFirst();
    E peekLast();
    void push(E item);
    E pop();
    boolean removeFirstOccurrence(Object item);
    boolean removeLastOccurrence(Object item);
    Iterator<E> descendingIterator();
}
