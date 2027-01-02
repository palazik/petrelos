// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Has a first and a last, and can be seen from the other end. */
public interface SequencedCollection<E> extends Collection<E> {
    SequencedCollection<E> reversed();
    default void addFirst(E item) { throw new UnsupportedOperationException(); }
    default void addLast(E item) { throw new UnsupportedOperationException(); }
    default E getFirst() { return iterator().next(); }
    default E getLast() { return reversed().iterator().next(); }

    default E removeFirst() {
        Iterator<E> all = iterator();
        E item = all.next();
        all.remove();
        return item;
    }

    default E removeLast() {
        Iterator<E> all = reversed().iterator();
        E item = all.next();
        all.remove();
        return item;
    }
}
