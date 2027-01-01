// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Spliterator;

public final class StreamSupport {
    private StreamSupport() {}

    public static <T> Stream<T> stream(final Spliterator<T> all, boolean parallel) {
        java.util.ArrayList<T> items = new java.util.ArrayList<>();
        all.forEachRemaining(item -> items.add(item));
        return items.stream();
    }
}
