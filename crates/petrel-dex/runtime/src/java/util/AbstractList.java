// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class AbstractList<E> extends AbstractCollection<E> implements List<E> {
    /** Counts changes of the size, so that a walk through the list notices them. */
    protected transient int modCount;

    protected AbstractList() {}

    public abstract E get(int index);

    public E set(int index, E item) {
        throw new UnsupportedOperationException();
    }

    public void add(int index, E item) {
        throw new UnsupportedOperationException();
    }

    public E remove(int index) {
        throw new UnsupportedOperationException();
    }

    public boolean add(E item) {
        add(size(), item);
        return true;
    }

    public boolean addAll(int index, Collection<? extends E> items) {
        for (E item : items) add(index++, item);
        return !items.isEmpty();
    }

    public int indexOf(Object item) {
        int size = size();
        for (int i = 0; i < size; i++) {
            E own = get(i);
            if (item == null ? own == null : item.equals(own)) return i;
        }
        return -1;
    }

    public int lastIndexOf(Object item) {
        for (int i = size() - 1; i >= 0; i--) {
            E own = get(i);
            if (item == null ? own == null : item.equals(own)) return i;
        }
        return -1;
    }

    public boolean contains(Object item) {
        return indexOf(item) >= 0;
    }

    public void clear() {
        removeRange(0, size());
    }

    protected void removeRange(int start, int end) {
        for (int i = end - 1; i >= start; i--) remove(i);
    }

    public Iterator<E> iterator() {
        return new Walk(0);
    }

    public ListIterator<E> listIterator() {
        return new Walk(0);
    }

    public ListIterator<E> listIterator(int index) {
        if (index < 0 || index > size()) throw new IndexOutOfBoundsException("Index: " + index);
        return new Walk(index);
    }

    private final class Walk implements ListIterator<E> {
        private int at;
        private int last = -1;
        private int expected = modCount;

        Walk(int at) {
            this.at = at;
        }

        private void check() {
            if (modCount != expected) throw new ConcurrentModificationException();
        }

        public boolean hasNext() { return at != size(); }
        public boolean hasPrevious() { return at > 0; }
        public int nextIndex() { return at; }
        public int previousIndex() { return at - 1; }

        public E next() {
            check();
            if (at >= size()) throw new NoSuchElementException();
            last = at++;
            return get(last);
        }

        public E previous() {
            check();
            if (at <= 0) throw new NoSuchElementException();
            last = --at;
            return get(last);
        }

        public void remove() {
            if (last < 0) throw new IllegalStateException();
            check();
            AbstractList.this.remove(last);
            if (last < at) at--;
            last = -1;
            expected = modCount;
        }

        public void set(E item) {
            if (last < 0) throw new IllegalStateException();
            check();
            AbstractList.this.set(last, item);
        }

        public void add(E item) {
            check();
            AbstractList.this.add(at++, item);
            last = -1;
            expected = modCount;
        }
    }

    public List<E> subList(int start, int end) {
        if (start < 0 || end > size() || start > end) {
            throw new IndexOutOfBoundsException("from " + start + " to " + end + " of " + size());
        }
        return new Part<>(this, start, end - start);
    }

    private static final class Part<E> extends AbstractList<E> implements RandomAccess {
        private final AbstractList<E> all;
        private final int start;
        private int size;

        Part(AbstractList<E> all, int start, int size) {
            this.all = all;
            this.start = start;
            this.size = size;
            modCount = all.modCount;
        }

        private void check(int index, int end) {
            if (index < 0 || index >= end) throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
            if (all.modCount != modCount) throw new ConcurrentModificationException();
        }

        public int size() {
            return size;
        }

        public E get(int index) {
            check(index, size);
            return all.get(start + index);
        }

        public E set(int index, E item) {
            check(index, size);
            return all.set(start + index, item);
        }

        public void add(int index, E item) {
            check(index, size + 1);
            all.add(start + index, item);
            modCount = all.modCount;
            size++;
        }

        public E remove(int index) {
            check(index, size);
            E old = all.remove(start + index);
            modCount = all.modCount;
            size--;
            return old;
        }

        protected void removeRange(int from, int to) {
            all.removeRange(start + from, start + to);
            modCount = all.modCount;
            size -= to - from;
        }
    }

    public boolean equals(Object other) {
        if (other == this) return true;
        if (!(other instanceof List) || ((List<?>) other).size() != size()) return false;
        Iterator<?> theirs = ((List<?>) other).iterator();
        for (E item : this) {
            if (!Objects.equals(item, theirs.next())) return false;
        }
        return true;
    }

    public int hashCode() {
        int hash = 1;
        for (E item : this) hash = 31 * hash + (item == null ? 0 : item.hashCode());
        return hash;
    }
}
