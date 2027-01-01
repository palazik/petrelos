// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class ArrayList<E> extends AbstractList<E> implements List<E>, RandomAccess, Cloneable, java.io.Serializable {
    private static final Object[] NONE = new Object[0];

    private Object[] items;
    private int size;

    public ArrayList() {
        items = NONE;
    }

    public ArrayList(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Illegal Capacity: " + capacity);
        items = capacity == 0 ? NONE : new Object[capacity];
    }

    public ArrayList(Collection<? extends E> other) {
        Object[] all = other.toArray();
        items = all.getClass() == Object[].class ? all : Arrays.copyOf(all, all.length, Object[].class);
        size = items.length;
    }

    private IndexOutOfBoundsException outside(int index) {
        return new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
    }

    public void ensureCapacity(int least) {
        if (least > items.length) {
            items = Arrays.copyOf(items, Math.max(least, items.length + (items.length >> 1) + 8));
        }
    }

    public void trimToSize() {
        items = Arrays.copyOf(items, size);
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    @SuppressWarnings("unchecked")
    public E get(int index) {
        if (index >= size) throw outside(index);
        return (E) items[index];
    }

    @SuppressWarnings("unchecked")
    public E set(int index, E item) {
        if (index >= size) throw outside(index);
        E old = (E) items[index];
        items[index] = item;
        return old;
    }

    public boolean add(E item) {
        modCount++;
        if (size == items.length) ensureCapacity(size + 1);
        items[size++] = item;
        return true;
    }

    public void add(int index, E item) {
        if (index < 0 || index > size) throw outside(index);
        modCount++;
        ensureCapacity(size + 1);
        System.arraycopy(items, index, items, index + 1, size - index);
        items[index] = item;
        size++;
    }

    public boolean addAll(Collection<? extends E> other) {
        return addAll(size, other);
    }

    public boolean addAll(int index, Collection<? extends E> other) {
        if (index < 0 || index > size) throw outside(index);
        Object[] more = other.toArray();
        modCount++;
        ensureCapacity(size + more.length);
        System.arraycopy(items, index, items, index + more.length, size - index);
        System.arraycopy(more, 0, items, index, more.length);
        size += more.length;
        return more.length > 0;
    }

    public E remove(int index) {
        E old = get(index);
        removeRange(index, index + 1);
        return old;
    }

    public boolean remove(Object item) {
        int index = indexOf(item);
        if (index < 0) return false;
        removeRange(index, index + 1);
        return true;
    }

    protected void removeRange(int start, int end) {
        modCount++;
        System.arraycopy(items, end, items, start, size - end);
        int rest = size - (end - start);
        for (int i = rest; i < size; i++) items[i] = null;
        size = rest;
    }

    public void clear() {
        modCount++;
        for (int i = 0; i < size; i++) items[i] = null;
        size = 0;
    }

    public int indexOf(Object item) {
        for (int i = 0; i < size; i++) {
            if (item == null ? items[i] == null : item.equals(items[i])) return i;
        }
        return -1;
    }

    public Object[] toArray() {
        return Arrays.copyOf(items, size);
    }

    public <T> T[] toArray(T[] out) {
        if (out.length < size) out = Arrays.copyOf(out, size);
        System.arraycopy(items, 0, out, 0, size);
        if (out.length > size) out[size] = null;
        return out;
    }

    @SuppressWarnings("unchecked")
    public void forEach(java.util.function.Consumer<? super E> action) {
        int expected = modCount;
        for (int i = 0; i < size && modCount == expected; i++) action.accept((E) items[i]);
        if (modCount != expected) throw new ConcurrentModificationException();
    }

    @SuppressWarnings("unchecked")
    public void sort(Comparator<? super E> order) {
        modCount++;
        Arrays.sort((E[]) items, 0, size, order);
    }

    public Object clone() {
        return new ArrayList<>(this);
    }

    @SuppressWarnings("unchecked")
    public Iterator<E> iterator() {
        return new Iterator<E>() {
            private int at;
            private int last = -1;
            private int expected = modCount;

            public boolean hasNext() {
                return at != size;
            }

            public E next() {
                if (modCount != expected) throw new ConcurrentModificationException();
                if (at >= size) throw new NoSuchElementException();
                last = at;
                return (E) items[at++];
            }

            public void remove() {
                if (last < 0) throw new IllegalStateException();
                if (modCount != expected) throw new ConcurrentModificationException();
                removeRange(last, last + 1);
                at = last;
                last = -1;
                expected = modCount;
            }
        };
    }
}
