// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface BiConsumer<T, U> {
    void accept(T a, U b);

    default BiConsumer<T, U> andThen(BiConsumer<? super T, ? super U> next) {
        return (a, b) -> {
            accept(a, b);
            next.accept(a, b);
        };
    }
}
