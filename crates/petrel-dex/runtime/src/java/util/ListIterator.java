// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface ListIterator<E> extends Iterator<E> {
    boolean hasPrevious();
    E previous();
    int nextIndex();
    int previousIndex();
    void remove();
    void set(E item);
    void add(E item);
}
