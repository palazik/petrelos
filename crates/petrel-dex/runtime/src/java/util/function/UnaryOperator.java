// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface UnaryOperator<T> extends Function<T, T> {
    T apply(T value);

    static <T> UnaryOperator<T> identity() {
        return value -> value;
    }
}
