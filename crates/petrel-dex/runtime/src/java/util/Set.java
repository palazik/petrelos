// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

@SuppressWarnings({"unchecked", "varargs"})
public interface Set<E> extends Collection<E> {
    static <E> Set<E> of(E... items) {
        LinkedHashSet<E> out = new LinkedHashSet<>();
        for (E item : items) if (!out.add(Objects.requireNonNull(item))) throw new IllegalArgumentException("duplicate element: " + item);
        return Collections.unmodifiableSet(out);
    }

    static <E> Set<E> of() { return Collections.emptySet(); }
    static <E> Set<E> of(E a) { return Collections.singleton(Objects.requireNonNull(a)); }
    static <E> Set<E> of(E a, E b) { return Set.<E>of((E[]) new Object[] {a, b}); }
    static <E> Set<E> of(E a, E b, E c) { return Set.<E>of((E[]) new Object[] {a, b, c}); }
    static <E> Set<E> of(E a, E b, E c, E d) { return Set.<E>of((E[]) new Object[] {a, b, c, d}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e, E f) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e, f}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e, E f, E g) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e, f, g}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e, E f, E g, E h) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h, i}); }
    static <E> Set<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i, E j) { return Set.<E>of((E[]) new Object[] {a, b, c, d, e, f, g, h, i, j}); }
    static <E> Set<E> copyOf(Collection<? extends E> all) { return Set.<E>of((E[]) new LinkedHashSet<>(all).toArray()); }
}
