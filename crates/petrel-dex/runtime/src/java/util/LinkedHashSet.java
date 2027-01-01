// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class LinkedHashSet<E> extends HashSet<E> {
    public LinkedHashSet() {
        super(new LinkedHashMap<E, Object>());
    }

    public LinkedHashSet(int capacity) {
        this();
    }

    public LinkedHashSet(int capacity, float load) {
        this();
    }

    public LinkedHashSet(Collection<? extends E> other) {
        this();
        addAll(other);
    }

    public Object clone() {
        return new LinkedHashSet<>(this);
    }
}
