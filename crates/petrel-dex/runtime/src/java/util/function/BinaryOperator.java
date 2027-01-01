// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface BinaryOperator<T> extends BiFunction<T, T, T> {
    T apply(T a, T b);

    static <T> BinaryOperator<T> minBy(java.util.Comparator<? super T> order) {
        return (a, b) -> order.compare(a, b) <= 0 ? a : b;
    }

    static <T> BinaryOperator<T> maxBy(java.util.Comparator<? super T> order) {
        return (a, b) -> order.compare(a, b) >= 0 ? a : b;
    }
}
