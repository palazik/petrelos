// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Iterator<E> {
    boolean hasNext();
    E next();

    default void remove() {
        throw new UnsupportedOperationException("remove");
    }

    default void forEachRemaining(java.util.function.Consumer<? super E> action) {
        while (hasNext()) action.accept(next());
    }
}
