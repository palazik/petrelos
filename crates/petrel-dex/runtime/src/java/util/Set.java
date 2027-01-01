// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Set<E> extends Collection<E> {
    static <E> Set<E> of(E... items) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(items)));
    }

    static <E> Set<E> of() { return Collections.emptySet(); }
    static <E> Set<E> of(E a) { return Collections.singleton(a); }
    static <E> Set<E> of(E a, E b) { return Set.<E>of((E[]) new Object[] {a, b}); }
    static <E> Set<E> of(E a, E b, E c) { return Set.<E>of((E[]) new Object[] {a, b, c}); }
}
