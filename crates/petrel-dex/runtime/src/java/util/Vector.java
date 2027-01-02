// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** A list that only one thread at a time can touch. */
public class Vector<E> extends AbstractList<E> implements List<E>, RandomAccess, Cloneable, java.io.Serializable {
    protected Object[] elementData;
    protected int elementCount;
    protected int capacityIncrement;

    public Vector() { this(10); }
    public Vector(int capacity) { this(capacity, 0); }

    public Vector(int capacity, int more) {
        if (capacity < 0) throw new IllegalArgumentException("Illegal Capacity: " + capacity);
        elementData = new Object[capacity];
        capacityIncrement = more;
    }

    public Vector(Collection<? extends E> other) {
        elementData = Arrays.copyOf(other.toArray(), other.size(), Object[].class);
        elementCount = elementData.length;
    }

    private void room(int least) {
        int now = elementData.length;
        if (least > now) elementData = Arrays.copyOf(elementData, Math.max(least, now + (capacityIncrement > 0 ? capacityIncrement : now)));
    }

    private void inside(int index) { if (index >= elementCount) throw new ArrayIndexOutOfBoundsException(index); }
    private void within(int index) { if (index >= elementCount) throw new ArrayIndexOutOfBoundsException(index + " >= " + elementCount); }
    @SuppressWarnings("unchecked") private E at(int index) { return (E) elementData[index]; }

    public synchronized void copyInto(Object[] out) { System.arraycopy(elementData, 0, out, 0, elementCount); }
    public synchronized void trimToSize() { modCount++; elementData = Arrays.copyOf(elementData, elementCount); }
    public synchronized void ensureCapacity(int least) { if (least > 0) { modCount++; room(least); } }
    public synchronized int capacity() { return elementData.length; }
    public synchronized int size() { return elementCount; }
    public synchronized boolean isEmpty() { return elementCount == 0; }

    public synchronized void setSize(int size) {
        modCount++;
        room(size);
        for (int i = size; i < elementCount; i++) elementData[i] = null;
        elementCount = size;
    }

    public Enumeration<E> elements() {
        return new Enumeration<E>() {
            private int next;
            public boolean hasMoreElements() { return next < elementCount; }

            public E nextElement() {
                synchronized (Vector.this) { if (next < elementCount) return at(next++); }
                throw new NoSuchElementException("Vector Enumeration");
            }
        };
    }

    public boolean contains(Object item) { return indexOf(item, 0) >= 0; }
    public int indexOf(Object item) { return indexOf(item, 0); }

    public synchronized int indexOf(Object item, int from) {
        for (int i = from; i < elementCount; i++) if (item == null ? elementData[i] == null : item.equals(elementData[i])) return i;
        return -1;
    }

    public synchronized int lastIndexOf(Object item) { return lastIndexOf(item, elementCount - 1); }

    public synchronized int lastIndexOf(Object item, int from) {
        if (from >= elementCount) throw new IndexOutOfBoundsException(from + " >= " + elementCount);
        for (int i = from; i >= 0; i--) if (item == null ? elementData[i] == null : item.equals(elementData[i])) return i;
        return -1;
    }

    public synchronized E elementAt(int index) { within(index); return at(index); }
    public synchronized E firstElement() { if (elementCount == 0) throw new NoSuchElementException(); return at(0); }
    public synchronized E lastElement() { if (elementCount == 0) throw new NoSuchElementException(); return at(elementCount - 1); }
    public synchronized void setElementAt(E item, int index) { within(index); elementData[index] = item; }

    public synchronized void removeElementAt(int index) {
        within(index);
        if (index < 0) throw new ArrayIndexOutOfBoundsException(index);
        removeRange(index, index + 1);
    }

    public synchronized void insertElementAt(E item, int index) {
        if (index > elementCount) throw new ArrayIndexOutOfBoundsException(index + " > " + elementCount);
        modCount++;
        room(elementCount + 1);
        System.arraycopy(elementData, index, elementData, index + 1, elementCount - index);
        elementData[index] = item;
        elementCount++;
    }

    public synchronized void addElement(E item) { add(item); }

    public synchronized boolean removeElement(Object item) {
        modCount++;
        int i = indexOf(item);
        if (i >= 0) removeElementAt(i);
        return i >= 0;
    }

    public synchronized void removeAllElements() { removeRange(0, elementCount); }
    public synchronized Object clone() { Vector<E> out = new Vector<>(this); out.capacityIncrement = capacityIncrement; return out; }
    public synchronized Object[] toArray() { return Arrays.copyOf(elementData, elementCount); }

    @SuppressWarnings("unchecked") public synchronized <T> T[] toArray(T[] out) {
        if (out.length < elementCount) return (T[]) Arrays.copyOf(elementData, elementCount, out.getClass());
        System.arraycopy(elementData, 0, out, 0, elementCount);
        if (out.length > elementCount) out[elementCount] = null;
        return out;
    }

    public synchronized E get(int index) { inside(index); return at(index); }

    public synchronized E set(int index, E item) {
        inside(index);
        E old = at(index);
        elementData[index] = item;
        return old;
    }

    public synchronized boolean add(E item) {
        modCount++;
        room(elementCount + 1);
        elementData[elementCount++] = item;
        return true;
    }

    public boolean remove(Object item) { return removeElement(item); }
    public void add(int index, E item) { insertElementAt(item, index); }

    public synchronized E remove(int index) {
        inside(index);
        E old = at(index);
        removeRange(index, index + 1);
        return old;
    }

    public void clear() { removeAllElements(); }
    public synchronized boolean containsAll(Collection<?> all) { return super.containsAll(all); }
    public boolean addAll(Collection<? extends E> more) { synchronized (this) { return addAll(elementCount, more); } }

    public synchronized boolean addAll(int index, Collection<? extends E> more) {
        if (index < 0 || index > elementCount) throw new ArrayIndexOutOfBoundsException(index);
        Object[] items = more.toArray();
        modCount++;
        room(elementCount + items.length);
        System.arraycopy(elementData, index, elementData, index + items.length, elementCount - index);
        System.arraycopy(items, 0, elementData, index, items.length);
        elementCount += items.length;
        return items.length > 0;
    }

    public boolean removeAll(Collection<?> all) { Objects.requireNonNull(all); return removeIf(all::contains); }
    public boolean retainAll(Collection<?> all) { Objects.requireNonNull(all); return removeIf(one -> !all.contains(one)); }

    public synchronized boolean removeIf(Predicate<? super E> test) {
        Object[] rest = new Object[elementCount];
        int count = 0, expected = modCount;
        for (int i = 0; i < elementCount; i++) if (!test.test(at(i))) rest[count++] = elementData[i];
        if (modCount != expected) throw new ConcurrentModificationException();
        if (count == elementCount) return false;
        modCount++;
        elementData = rest;
        elementCount = count;
        return true;
    }

    protected synchronized void removeRange(int from, int to) {
        modCount++;
        System.arraycopy(elementData, to, elementData, from, elementCount - to);
        int rest = elementCount - (to - from);
        for (int i = rest; i < elementCount; i++) elementData[i] = null;
        elementCount = rest;
    }

    public synchronized boolean equals(Object other) { return super.equals(other); }
    public synchronized int hashCode() { return super.hashCode(); }
    public synchronized String toString() { return super.toString(); }
    @SuppressWarnings("unchecked") public synchronized void sort(Comparator<? super E> order) { Arrays.sort((E[]) elementData, 0, elementCount, order); modCount++; }

    public synchronized void forEach(Consumer<? super E> act) {
        int expected = modCount;
        for (int i = 0; i < elementCount && modCount == expected; i++) act.accept(at(i));
        if (modCount != expected) throw new ConcurrentModificationException();
    }

    public synchronized void replaceAll(UnaryOperator<E> change) { for (int i = 0; i < elementCount; i++) elementData[i] = change.apply(at(i)); modCount++; }
}
