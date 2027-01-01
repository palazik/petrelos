// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Iterator;

public interface BaseStream<T, S extends BaseStream<T, S>> extends AutoCloseable {
    Iterator<T> iterator();

    default java.util.Spliterator<T> spliterator() { return java.util.Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default boolean isParallel() { return false; }
    default S sequential() { return (S) this; }
    default S parallel() { return (S) this; }
    default S unordered() { return (S) this; }
    default S onClose(Runnable action) { return (S) this; }
    default void close() {}
}
