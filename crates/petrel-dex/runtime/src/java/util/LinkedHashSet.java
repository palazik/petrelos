// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class LinkedHashSet<E> extends HashSet<E> implements SequencedSet<E> {
    public LinkedHashSet() {
        super(new LinkedHashMap<E, Object>());
    }

    public LinkedHashSet(int capacity) {
        super(new LinkedHashMap<E, Object>(capacity));
    }

    public LinkedHashSet(int capacity, float load) {
        super(new LinkedHashMap<E, Object>(capacity, load));
    }

    public LinkedHashSet(Collection<? extends E> other) {
        this();
        addAll(other);
    }

    public Object clone() {
        return new LinkedHashSet<>(this);
    }

    private LinkedHashMap<E, Object> order() { return (LinkedHashMap<E, Object>) map; }
    public static <E> LinkedHashSet<E> newLinkedHashSet(int count) { return new LinkedHashSet<>(HashMap.room(count)); }
    public void addFirst(E item) { order().putFirst(item, this); }
    public void addLast(E item) { order().putLast(item, this); }
    public E getFirst() { return iterator().next(); }
    public E getLast() { return order().reversed().keySet().iterator().next(); }
    public E removeFirst() { E item = getFirst(); remove(item); return item; }
    public E removeLast() { E item = getLast(); remove(item); return item; }
    public SequencedSet<E> reversed() { return new Turned.OfSet<>(this, () -> order().reversed().keySet().iterator()); }
}
