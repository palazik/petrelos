// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Spliterator;

public final class StreamSupport {
    private StreamSupport() {}

    public static <T> Stream<T> stream(final Spliterator<T> all, boolean parallel) {
        return Stream.petrelOf(java.util.Spliterators.iterator(all));
    }

    public static <T> Stream<T> stream(java.util.function.Supplier<? extends Spliterator<T>> all, int traits, boolean parallel) { return stream(all.get(), parallel); }
}
