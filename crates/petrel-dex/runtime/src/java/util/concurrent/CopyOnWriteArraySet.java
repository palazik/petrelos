// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.Collection;
import java.util.Iterator;

public class CopyOnWriteArraySet<E> extends java.util.AbstractSet<E> implements java.io.Serializable {
    private final CopyOnWriteArrayList<E> all = new CopyOnWriteArrayList<>();

    public CopyOnWriteArraySet() {}

    public CopyOnWriteArraySet(Collection<? extends E> other) {
        all.addAllAbsent(other);
    }

    public int size() { return all.size(); }
    public boolean contains(Object item) { return all.contains(item); }
    public boolean add(E item) { return all.addIfAbsent(item); }
    public boolean remove(Object item) { return all.remove(item); }
    public boolean removeAll(Collection<?> other) { return all.removeAll(other); }
    public void clear() { all.clear(); }
    public Iterator<E> iterator() { return all.iterator(); }
}
