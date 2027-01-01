// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class Vector<E> extends ArrayList<E> {
    public Vector() {}

    public Vector(int capacity) {
        super(capacity);
    }

    public Vector(int capacity, int more) {
        super(capacity);
    }

    public Vector(Collection<? extends E> other) {
        super(other);
    }

    public void addElement(E item) { add(item); }
    public E elementAt(int index) { return get(index); }
    public void insertElementAt(E item, int index) { add(index, item); }
    public void setElementAt(E item, int index) { set(index, item); }
    public void removeElementAt(int index) { remove(index); }
    public boolean removeElement(Object item) { return remove(item); }
    public void removeAllElements() { clear(); }
    public Enumeration<E> elements() { return Collections.enumeration(this); }
    public int capacity() { return size(); }

    public E firstElement() {
        if (isEmpty()) throw new NoSuchElementException();
        return get(0);
    }

    public E lastElement() {
        if (isEmpty()) throw new NoSuchElementException();
        return get(size() - 1);
    }

    public void copyInto(Object[] out) {
        toArray(out);
    }

    public void setSize(int size) {
        while (size() > size) remove(size() - 1);
        while (size() < size) add(null);
    }

    public Object clone() {
        return new Vector<>(this);
    }
}
