// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.UnaryOperator;

public interface List<E> extends Collection<E> {
    E get(int index);
    E set(int index, E item);
    void add(int index, E item);
    E remove(int index);
    boolean addAll(int index, Collection<? extends E> items);
    int indexOf(Object item);
    int lastIndexOf(Object item);
    ListIterator<E> listIterator();
    ListIterator<E> listIterator(int index);
    List<E> subList(int start, int end);

    default void sort(Comparator<? super E> order) {
        Object[] items = toArray();
        Arrays.sort(items, (Comparator) order);
        ListIterator<E> all = listIterator();
        for (Object item : items) {
            all.next();
            all.set((E) item);
        }
    }

    default void replaceAll(UnaryOperator<E> change) {
        ListIterator<E> all = listIterator();
        while (all.hasNext()) all.set(change.apply(all.next()));
    }

    static <E> List<E> of(E... items) {
        for (E item : items) Objects.requireNonNull(item);
        return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(items)));
    }

    static <E> List<E> of() { return Collections.emptyList(); }
    static <E> List<E> of(E a) { return Collections.singletonList(a); }
    static <E> List<E> of(E a, E b) { return List.<E>of((E[]) new Object[] {a, b}); }
    static <E> List<E> of(E a, E b, E c) { return List.<E>of((E[]) new Object[] {a, b, c}); }
    static <E> List<E> of(E a, E b, E c, E d) { return List.<E>of((E[]) new Object[] {a, b, c, d}); }
    static <E> List<E> of(E a, E b, E c, E d, E e) { return List.<E>of((E[]) new Object[] {a, b, c, d, e}); }
    static <E> List<E> of(E a, E b, E c, E d, E e, E f) { return List.<E>of((E[]) new Object[] {a, b, c, d, e, f}); }
    static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g) { return List.<E>of((E[]) new Object[] {a, b, c, d, e, f, g}); }
    static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h) { return List.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h}); }
    static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i) { return List.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h, i}); }
    static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i, E j) { return List.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h, i, j}); }

    static <E> List<E> copyOf(Collection<? extends E> items) {
        return Collections.unmodifiableList(new ArrayList<E>(items));
    }
}
