// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

public interface Spliterator<T> {
    int DISTINCT = 1, SORTED = 4, ORDERED = 16, SIZED = 64, NONNULL = 256, IMMUTABLE = 1024, CONCURRENT = 4096, SUBSIZED = 16384;

    boolean tryAdvance(Consumer<? super T> action);
    Spliterator<T> trySplit();
    long estimateSize();
    int characteristics();
    default void forEachRemaining(Consumer<? super T> action) { while (tryAdvance(action)) {} }
    default long getExactSizeIfKnown() { return hasCharacteristics(SIZED) ? estimateSize() : -1; }
    default boolean hasCharacteristics(int those) { return (characteristics() & those) == those; }
    default Comparator<? super T> getComparator() { throw new IllegalStateException(); }

    interface OfPrimitive<T, C, S extends OfPrimitive<T, C, S>> extends Spliterator<T> {
        S trySplit();
        boolean tryAdvance(C action);
        default void forEachRemaining(C action) { while (tryAdvance(action)) {} }
    }

    interface OfInt extends OfPrimitive<Integer, IntConsumer, OfInt> {
        OfInt trySplit();
        boolean tryAdvance(IntConsumer action);
        default void forEachRemaining(IntConsumer action) { while (tryAdvance(action)) {} }
        default boolean tryAdvance(Consumer<? super Integer> action) { return tryAdvance((IntConsumer) item -> action.accept(item)); }
        default void forEachRemaining(Consumer<? super Integer> action) { while (tryAdvance(action)) {} }
    }

    interface OfLong extends OfPrimitive<Long, LongConsumer, OfLong> {
        OfLong trySplit();
        boolean tryAdvance(LongConsumer action);
        default void forEachRemaining(LongConsumer action) { while (tryAdvance(action)) {} }
        default boolean tryAdvance(Consumer<? super Long> action) { return tryAdvance((LongConsumer) item -> action.accept(item)); }
        default void forEachRemaining(Consumer<? super Long> action) { while (tryAdvance(action)) {} }
    }

    interface OfDouble extends OfPrimitive<Double, DoubleConsumer, OfDouble> {
        OfDouble trySplit();
        boolean tryAdvance(DoubleConsumer action);
        default void forEachRemaining(DoubleConsumer action) { while (tryAdvance(action)) {} }
        default boolean tryAdvance(Consumer<? super Double> action) { return tryAdvance((DoubleConsumer) item -> action.accept(item)); }
        default void forEachRemaining(Consumer<? super Double> action) { while (tryAdvance(action)) {} }
    }
}
