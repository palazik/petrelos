// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class AbstractCollection<E> implements Collection<E> {
    protected AbstractCollection() {}

    public abstract Iterator<E> iterator();
    public abstract int size();

    public boolean isEmpty() {
        return size() == 0;
    }

    public boolean contains(Object item) {
        for (E own : this) {
            if (item == null ? own == null : item.equals(own)) return true;
        }
        return false;
    }

    public Object[] toArray() {
        return toArray(new Object[size()]);
    }

    @SuppressWarnings("unchecked")
    public <T> T[] toArray(T[] out) {
        int size = size();
        if (out.length < size) out = Arrays.copyOf(out, size);
        int i = 0;
        for (E item : this) out[i++] = (T) item;
        if (i < out.length) out[i] = null;
        return out;
    }

    public boolean add(E item) {
        throw new UnsupportedOperationException("add");
    }

    public boolean remove(Object item) {
        Iterator<E> all = iterator();
        while (all.hasNext()) {
            E own = all.next();
            if (item == null ? own == null : item.equals(own)) {
                all.remove();
                return true;
            }
        }
        return false;
    }

    public boolean containsAll(Collection<?> items) {
        for (Object item : items) {
            if (!contains(item)) return false;
        }
        return true;
    }

    public boolean addAll(Collection<? extends E> items) {
        boolean changed = false;
        for (E item : items) changed |= add(item);
        return changed;
    }

    public boolean removeAll(Collection<?> items) {
        return sieve(items, false);
    }

    public boolean retainAll(Collection<?> items) {
        return sieve(items, true);
    }

    private boolean sieve(Collection<?> items, boolean keep) {
        boolean changed = false;
        Iterator<E> all = iterator();
        while (all.hasNext()) {
            if (items.contains(all.next()) != keep) {
                all.remove();
                changed = true;
            }
        }
        return changed;
    }

    public void clear() {
        Iterator<E> all = iterator();
        while (all.hasNext()) {
            all.next();
            all.remove();
        }
    }

    public String toString() {
        StringBuilder out = new StringBuilder("[");
        Iterator<E> all = iterator();
        while (all.hasNext()) {
            E item = all.next();
            out.append(item == this ? "(this Collection)" : String.valueOf(item));
            if (all.hasNext()) out.append(", ");
        }
        return out.append(']').toString();
    }
}
