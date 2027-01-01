// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class Stack<E> extends Vector<E> {
    public E push(E item) {
        add(item);
        return item;
    }

    public E pop() {
        if (isEmpty()) throw new EmptyStackException();
        return remove(size() - 1);
    }

    public E peek() {
        if (isEmpty()) throw new EmptyStackException();
        return get(size() - 1);
    }

    public boolean empty() {
        return isEmpty();
    }

    public int search(Object item) {
        int index = lastIndexOf(item);
        return index < 0 ? -1 : size() - index;
    }
}
