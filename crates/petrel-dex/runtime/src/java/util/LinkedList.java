// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Kept in a ring, which is quick at both ends, and quicker than a chain everywhere else. */
public class LinkedList<E> extends AbstractList<E> implements List<E>, Deque<E>, Cloneable, java.io.Serializable {
    private Object[] items = new Object[8];
    private int start;
    private int size;

    private int place(int index) {
        return start + index & items.length - 1;
    }

    private IndexOutOfBoundsException outside(int index) {
        return new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
    }

    public int size() {
        return size;
    }

    @SuppressWarnings("unchecked")
    public E get(int index) {
        if (index < 0 || index >= size) throw outside(index);
        return (E) items[place(index)];
    }

    public E set(int index, E item) {
        E old = get(index);
        items[place(index)] = item;
        return old;
    }

    public void add(int index, E item) {
        if (index < 0 || index > size) throw outside(index);
        modCount++;
        if (size == items.length) {
            Object[] larger = new Object[size * 2];
            System.arraycopy(items, start, larger, 0, size - start);
            System.arraycopy(items, 0, larger, size - start, start);
            items = larger;
            start = 0;
        }
        if (index < size / 2) {
            start = start - 1 & items.length - 1;
            for (int i = 0; i < index; i++) items[place(i)] = items[place(i + 1)];
        } else {
            for (int i = size; i > index; i--) items[place(i)] = items[place(i - 1)];
        }
        items[place(index)] = item;
        size++;
    }

    public E remove(int index) {
        E old = get(index);
        modCount++;
        size--;
        if (index < size / 2) {
            for (int i = index; i > 0; i--) items[place(i)] = items[place(i - 1)];
            items[start] = null;
            start = start + 1 & items.length - 1;
        } else {
            for (int i = index; i < size; i++) items[place(i)] = items[place(i + 1)];
            items[place(size)] = null;
        }
        return old;
    }

    public void clear() {
        modCount++;
        items = new Object[8];
        start = size = 0;
    }

    public LinkedList() {}

    public LinkedList(Collection<? extends E> other) {
        addAll(other);
    }

    public boolean remove(Object item) {
        int index = indexOf(item);
        if (index >= 0) remove(index);
        return index >= 0;
    }

    public Object clone() {
        return new LinkedList<>(this);
    }

    public void addLast(E item) { add(size(), item); }
    public void addFirst(E item) { add(0, item); }
    public boolean offer(E item) { addLast(item); return true; }
    public boolean offerFirst(E item) { addFirst(item); return true; }
    public boolean offerLast(E item) { addLast(item); return true; }
    public void push(E item) { addFirst(item); }
    public E pop() { return removeFirst(); }
    public E remove() { return removeFirst(); }
    public E element() { return getFirst(); }
    public E poll() { return pollFirst(); }
    public E peek() { return peekFirst(); }
    public E pollFirst() { return isEmpty() ? null : remove(0); }
    public E pollLast() { return isEmpty() ? null : remove(size() - 1); }
    public E peekFirst() { return isEmpty() ? null : get(0); }
    public E peekLast() { return isEmpty() ? null : get(size() - 1); }

    private void some() {
        if (isEmpty()) throw new NoSuchElementException();
    }

    public E removeFirst() {
        some();
        return remove(0);
    }

    public E removeLast() {
        some();
        return remove(size() - 1);
    }

    public E getFirst() {
        some();
        return get(0);
    }

    public E getLast() {
        some();
        return get(size() - 1);
    }

    public boolean removeFirstOccurrence(Object item) {
        return remove(item);
    }

    public boolean removeLastOccurrence(Object item) {
        int index = lastIndexOf(item);
        if (index >= 0) remove(index);
        return index >= 0;
    }

    public Iterator<E> descendingIterator() {
        final ListIterator<E> all = listIterator(size());
        return new Iterator<E>() {
            public boolean hasNext() { return all.hasPrevious(); }
            public E next() { return all.previous(); }
            public void remove() { all.remove(); }
        };
    }

    private final class Back extends LinkedList<E> {
        private LinkedList<E> real() { return LinkedList.this; }
        public LinkedList<E> reversed() { return real(); }
        public int size() { return real().size(); }
        private int turned(int index) { if (index < 0 || index >= size()) throw outside(index); return size() - 1 - index; }
        private IndexOutOfBoundsException outside(int index) { return new IndexOutOfBoundsException("Index: " + index + ", Size: " + size()); }
        public E get(int index) { return real().get(turned(index)); }
        public E set(int index, E item) { return real().set(turned(index), item); }
        public void add(int index, E item) { if (index < 0 || index > size()) throw outside(index); real().add(size() - index, item); modCount = real().modCount; }
        public E remove(int index) { E old = real().remove(turned(index)); modCount = real().modCount; return old; }
        public void clear() { real().clear(); modCount = real().modCount; }
    }

    public LinkedList<E> reversed() { return new Back(); }
}
