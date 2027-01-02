// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;

/** Every change makes a new array, so that whoever walks through the old one is not disturbed. */
public class CopyOnWriteArrayList<E> extends java.util.AbstractList<E> implements java.util.RandomAccess, Cloneable, java.io.Serializable {
    private volatile Object[] items = new Object[0];

    public CopyOnWriteArrayList() {}

    public CopyOnWriteArrayList(Collection<? extends E> other) {
        items = other.toArray().clone();
    }

    public CopyOnWriteArrayList(E[] other) {
        items = Arrays.copyOf(other, other.length, Object[].class);
    }

    public int size() { return items.length; }
    public E get(int index) { return (E) items[index]; }

    public synchronized E set(int index, E item) {
        E old = get(index);
        Object[] copy = items.clone();
        copy[index] = item;
        items = copy;
        return old;
    }

    public synchronized boolean add(E item) {
        add(items.length, item);
        return true;
    }

    public synchronized void add(int index, E item) {
        Object[] copy = new Object[items.length + 1];
        System.arraycopy(items, 0, copy, 0, index);
        System.arraycopy(items, index, copy, index + 1, items.length - index);
        copy[index] = item;
        items = copy;
    }

    public synchronized E remove(int index) {
        E old = get(index);
        Object[] copy = Arrays.copyOf(items, items.length - 1);
        System.arraycopy(items, index + 1, copy, index, copy.length - index);
        items = copy;
        return old;
    }

    public synchronized boolean remove(Object item) {
        int index = indexOf(item);
        if (index >= 0) remove(index);
        return index >= 0;
    }

    public synchronized boolean addIfAbsent(E item) { return !contains(item) && add(item); }

    public synchronized int addAllAbsent(Collection<? extends E> other) {
        int count = 0;
        for (E item : other) if (addIfAbsent(item)) count++;
        return count;
    }

    public synchronized boolean addAll(Collection<? extends E> other) {
        for (E item : other) add(item);
        return !other.isEmpty();
    }

    public synchronized boolean removeAll(Collection<?> other) {
        boolean changed = false;
        for (Object item : other) while (remove(item)) changed = true;
        return changed;
    }

    public synchronized boolean removeIf(java.util.function.Predicate<? super E> test) {
        int before = items.length;
        java.util.ArrayList<Object> rest = new java.util.ArrayList<>();
        for (Object item : items) if (!test.test((E) item)) rest.add(item);
        items = rest.toArray();
        return items.length != before;
    }

    public synchronized void clear() { items = new Object[0]; }

    public synchronized void sort(Comparator<? super E> order) {
        Object[] copy = items.clone();
        Arrays.sort((E[]) copy, order);
        items = copy;
    }

    public Iterator<E> iterator() { return listIterator(0); }
    public ListIterator<E> listIterator() { return listIterator(0); }

    public ListIterator<E> listIterator(int index) {
        return ((List<E>) java.util.Collections.unmodifiableList(Arrays.asList(items))).listIterator(index);
    }

    public Object clone() { return new CopyOnWriteArrayList<>(this); }
    public int indexOf(E item, int from) { Object[] all = toArray(); for (int i = from; i < all.length; i++) if (java.util.Objects.equals(all[i], item)) return i; return -1; }
    public int lastIndexOf(E item, int from) { Object[] all = toArray(); for (int i = from; i >= 0; i--) if (java.util.Objects.equals(all[i], item)) return i; return -1; }
}
