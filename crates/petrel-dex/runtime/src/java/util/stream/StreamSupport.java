// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Spliterator;

public final class StreamSupport {
    private StreamSupport() {}

    public static <T> Stream<T> stream(final Spliterator<T> all, boolean parallel) {
        return Stream.petrelOf(java.util.Spliterators.iterator(all));
    }

    public static <T> Stream<T> stream(java.util.function.Supplier<? extends Spliterator<T>> all, int traits, boolean parallel) { return stream(all.get(), parallel); }
    public static IntStream intStream(Spliterator.OfInt all, boolean parallel) { return IntStream.petrelOf(java.util.Spliterators.iterator(all)); }
    public static IntStream intStream(java.util.function.Supplier<? extends Spliterator.OfInt> all, int traits, boolean parallel) { return intStream(all.get(), parallel); }
    public static LongStream longStream(Spliterator.OfLong all, boolean parallel) { return LongStream.petrelOf(java.util.Spliterators.iterator(all)); }
    public static LongStream longStream(java.util.function.Supplier<? extends Spliterator.OfLong> all, int traits, boolean parallel) { return longStream(all.get(), parallel); }
    public static DoubleStream doubleStream(Spliterator.OfDouble all, boolean parallel) { return DoubleStream.petrelOf(java.util.Spliterators.iterator(all)); }
    public static DoubleStream doubleStream(java.util.function.Supplier<? extends Spliterator.OfDouble> all, int traits, boolean parallel) { return doubleStream(all.get(), parallel); }
}
