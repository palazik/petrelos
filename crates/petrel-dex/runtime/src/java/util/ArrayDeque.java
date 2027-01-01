// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class ArrayDeque<E> extends AbstractCollection<E> implements Deque<E>, Cloneable, java.io.Serializable {
    private final LinkedList<E> all = new LinkedList<>();

    public ArrayDeque() {}

    public ArrayDeque(int capacity) {}

    public ArrayDeque(Collection<? extends E> other) {
        addAll(other);
    }

    public void addFirst(E item) { all.addFirst(Objects.requireNonNull(item)); }
    public void addLast(E item) { all.addLast(Objects.requireNonNull(item)); }
    public boolean add(E item) { addLast(item); return true; }
    public boolean offer(E item) { addLast(item); return true; }
    public boolean offerFirst(E item) { addFirst(item); return true; }
    public boolean offerLast(E item) { addLast(item); return true; }
    public void push(E item) { addFirst(item); }
    public E pop() { return all.removeFirst(); }
    public E remove() { return all.removeFirst(); }
    public E removeFirst() { return all.removeFirst(); }
    public E removeLast() { return all.removeLast(); }
    public E pollFirst() { return all.pollFirst(); }
    public E pollLast() { return all.pollLast(); }
    public E poll() { return all.pollFirst(); }
    public E getFirst() { return all.getFirst(); }
    public E getLast() { return all.getLast(); }
    public E element() { return all.getFirst(); }
    public E peekFirst() { return all.peekFirst(); }
    public E peekLast() { return all.peekLast(); }
    public E peek() { return all.peekFirst(); }
    public boolean removeFirstOccurrence(Object item) { return all.removeFirstOccurrence(item); }
    public boolean removeLastOccurrence(Object item) { return all.removeLastOccurrence(item); }
    public boolean remove(Object item) { return all.remove(item); }
    public boolean contains(Object item) { return all.contains(item); }
    public Iterator<E> iterator() { return all.iterator(); }
    public Iterator<E> descendingIterator() { return all.descendingIterator(); }
    public int size() { return all.size(); }
    public void clear() { all.clear(); }
    public ArrayDeque<E> clone() { return new ArrayDeque<>(this); }
}
