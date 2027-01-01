// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface BiFunction<T, U, R> {
    R apply(T a, U b);

    default <V> BiFunction<T, U, V> andThen(Function<? super R, ? extends V> next) {
        return (a, b) -> next.apply(apply(a, b));
    }
}
