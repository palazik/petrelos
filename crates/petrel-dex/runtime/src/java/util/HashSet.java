// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class HashSet<E> extends AbstractSet<E> implements Cloneable, java.io.Serializable {
    final HashMap<E, Object> map;

    public HashSet() {
        this(new HashMap<E, Object>());
    }

    HashSet(HashMap<E, Object> map) {
        this.map = map;
    }

    public HashSet(int capacity) {
        this(new HashMap<E, Object>(capacity));
    }

    public HashSet(int capacity, float load) {
        this(capacity);
    }

    public HashSet(Collection<? extends E> other) {
        this(other.size() * 2);
        addAll(other);
    }

    public int size() { return map.size(); }
    public boolean contains(Object item) { return map.containsKey(item); }
    public boolean add(E item) { return map.put(item, this) == null; }
    public boolean remove(Object item) { return map.remove(item) != null; }
    public void clear() { map.clear(); }
    public Iterator<E> iterator() { return map.keySet().iterator(); }
    public Object clone() { return new HashSet<>(this); }
}
