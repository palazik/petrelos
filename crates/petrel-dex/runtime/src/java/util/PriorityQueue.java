// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class PriorityQueue<E> extends AbstractQueue<E> implements java.io.Serializable {
    private Object[] items = new Object[8];
    private int size;
    private final Comparator<? super E> order;

    public PriorityQueue() {
        this((Comparator<? super E>) null);
    }

    public PriorityQueue(int capacity) {
        this((Comparator<? super E>) null);
    }

    public PriorityQueue(Comparator<? super E> order) {
        this.order = order == null ? (Comparator<? super E>) Comparator.petrelNatural() : order;
    }

    public PriorityQueue(int capacity, Comparator<? super E> order) {
        this(order);
    }

    public PriorityQueue(Collection<? extends E> other) {
        this();
        addAll(other);
    }

    public int size() { return size; }
    public Comparator<? super E> comparator() { return order; }

    @SuppressWarnings("unchecked")
    public E peek() {
        return (E) items[0];
    }

    @SuppressWarnings("unchecked")
    public boolean offer(E item) {
        Objects.requireNonNull(item);
        if (size == items.length) items = Arrays.copyOf(items, size * 2);
        int i = size++;
        while (i > 0) {
            int above = i - 1 >> 1;
            if (order.compare(item, (E) items[above]) >= 0) break;
            items[i] = items[above];
            i = above;
        }
        items[i] = item;
        return true;
    }

    @SuppressWarnings("unchecked")
    public E poll() {
        if (size == 0) return null;
        E first = (E) items[0];
        E last = (E) items[--size];
        items[size] = null;
        if (size > 0) sink(0, last);
        return first;
    }

    @SuppressWarnings("unchecked")
    private void sink(int i, E item) {
        while (i * 2 + 1 < size) {
            int below = i * 2 + 1;
            if (below + 1 < size && order.compare((E) items[below + 1], (E) items[below]) < 0) below++;
            if (order.compare(item, (E) items[below]) <= 0) break;
            items[i] = items[below];
            i = below;
        }
        items[i] = item;
    }

    public boolean remove(Object item) {
        for (int i = 0; i < size; i++) {
            if (items[i].equals(item)) {
                removeAt(i);
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private void removeAt(int index) {
        Object[] rest = new Object[items.length];
        int count = size;
        Object[] old = items;
        items = rest;
        size = 0;
        for (int i = 0; i < count; i++) {
            if (i != index) offer((E) old[i]);
        }
    }

    public Iterator<E> iterator() {
        final Object[] all = Arrays.copyOf(items, size);
        return new Iterator<E>() {
            int at;

            public boolean hasNext() {
                return at < all.length;
            }

            @SuppressWarnings("unchecked")
            public E next() {
                if (at >= all.length) throw new NoSuchElementException();
                return (E) all[at++];
            }

            public void remove() {
                PriorityQueue.this.remove(all[at - 1]);
            }
        };
    }
    @SuppressWarnings("unchecked") public PriorityQueue(PriorityQueue<? extends E> other) { this((Comparator<? super E>) other.petrelOrder()); addAll(other); }
    @SuppressWarnings("unchecked") public PriorityQueue(SortedSet<? extends E> other) { this((Comparator<? super E>) other.comparator()); addAll(other); }
    private Comparator<? super E> petrelOrder() { return order; }
}
