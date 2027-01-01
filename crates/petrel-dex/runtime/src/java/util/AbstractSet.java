// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class AbstractSet<E> extends AbstractCollection<E> implements Set<E> {
    protected AbstractSet() {}

    public boolean equals(Object other) {
        if (other == this) return true;
        return other instanceof Set && ((Set<?>) other).size() == size() && containsAll((Set<?>) other);
    }

    public int hashCode() {
        int hash = 0;
        for (E item : this) hash += item == null ? 0 : item.hashCode();
        return hash;
    }
}
