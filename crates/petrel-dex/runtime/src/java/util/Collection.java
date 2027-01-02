// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Predicate;
import java.util.stream.Stream;

public interface Collection<E> extends Iterable<E> {
    int size();
    boolean isEmpty();
    boolean contains(Object item);
    Iterator<E> iterator();
    Object[] toArray();
    <T> T[] toArray(T[] out);
    boolean add(E item);
    boolean remove(Object item);
    boolean containsAll(Collection<?> items);
    boolean addAll(Collection<? extends E> items);
    boolean removeAll(Collection<?> items);
    boolean retainAll(Collection<?> items);
    void clear();
    boolean equals(Object other);
    int hashCode();

    default boolean removeIf(Predicate<? super E> test) {
        boolean changed = false;
        Iterator<E> all = iterator();
        while (all.hasNext()) {
            if (test.test(all.next())) {
                all.remove();
                changed = true;
            }
        }
        return changed;
    }

    default Stream<E> stream() {
        return Stream.petrelOf(iterator());
    }

    default Stream<E> parallelStream() {
        return stream();
    }
    default <T> T[] toArray(java.util.function.IntFunction<T[]> make) { return toArray(make.apply(0)); }
}
