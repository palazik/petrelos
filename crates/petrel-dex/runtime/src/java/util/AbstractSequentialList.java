// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class AbstractSequentialList<E> extends AbstractList<E> {
    protected AbstractSequentialList() {}

    public abstract ListIterator<E> listIterator(int index);

    public Iterator<E> iterator() {
        return listIterator(0);
    }

    public E get(int index) {
        return listIterator(index).next();
    }

    public void add(int index, E item) {
        listIterator(index).add(item);
    }

    public E remove(int index) {
        ListIterator<E> all = listIterator(index);
        E old = all.next();
        all.remove();
        return old;
    }

    public E set(int index, E item) {
        ListIterator<E> all = listIterator(index);
        E old = all.next();
        all.set(item);
        return old;
    }
}
