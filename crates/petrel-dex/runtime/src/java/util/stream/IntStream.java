// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.function.ObjIntConsumer;
import java.util.function.Supplier;
import java.util.function.BiConsumer;
import java.util.Spliterators;
import java.util.Spliterator;
import java.util.PrimitiveIterator;
import java.util.IntSummaryStatistics;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntBinaryOperator;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.IntToLongFunction;
import java.util.function.IntToDoubleFunction;

/** A stream of numbers. They are boxed on the way. */
public interface IntStream extends BaseStream<Integer, IntStream> {
    static IntStream petrelOf(Iterator<Integer> all) {
        PrimitiveIterator.OfInt walk = new PrimitiveIterator.OfInt() {
            public boolean hasNext() { return all.hasNext(); }
            public int nextInt() { return all.next(); }
            public Integer next() { return all.next(); }
        };
        return () -> walk;
    }

    PrimitiveIterator.OfInt iterator();
    default Spliterator.OfInt spliterator() { return Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default IntStream sequential() { return this; }
    default IntStream parallel() { return this; }
    default IntStream flatMap(IntFunction<? extends IntStream> change) { return petrelOf(Steps.<Integer, Integer>flat(iterator(), item -> change.apply(item).iterator())); }

    default <R> R collect(Supplier<R> make, ObjIntConsumer<R> add, BiConsumer<R, R> join) {
        R out = make.get();
        for (PrimitiveIterator.OfInt all = iterator(); all.hasNext(); ) add.accept(out, all.nextInt());
        return out;
    }

    default IntSummaryStatistics summaryStatistics() {
        IntSummaryStatistics out = new IntSummaryStatistics();
        forEach(out);
        return out;
    }

    static IntStream empty() { return of(new int[0]); }
    static IntStream of(int item) { return of(new int[] {item}); }

    static IntStream of(int... items) {
        return petrelOf(new Iterator<Integer>() {
            private int at;

            public boolean hasNext() { return at < items.length; }
            public Integer next() { return items[at++]; }
        });
    }

    static IntStream concat(IntStream a, IntStream b) { return petrelOf(Steps.<Integer>join(a.iterator(), b.iterator())); }
    static IntStream generate(IntSupplier make) { return petrelOf(Stream.<Integer>generate(() -> make.getAsInt()).iterator()); }
    static IntStream iterate(int first, IntUnaryOperator change) { return petrelOf(Stream.<Integer>iterate(first, item -> change.applyAsInt(item)).iterator()); }
    static IntStream rangeClosed(int start, int last) { return range(start, last + 1); }

    static IntStream range(int start, int end) {
        return petrelOf(new Iterator<Integer>() {
            private int at = start;

            public boolean hasNext() { return at < end; }
            public Integer next() { return at++; }
        });
    }


    default IntStream filter(IntPredicate test) { return petrelOf(Steps.filter(iterator(), item -> test.test(item))); }
    default IntStream map(IntUnaryOperator change) { return petrelOf(Steps.<Integer, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default <U> Stream<U> mapToObj(IntFunction<? extends U> change) { return Stream.petrelOf(Steps.<Integer, U>map(iterator(), item -> change.apply(item))); }
    default LongStream mapToLong(IntToLongFunction change) { return LongStream.petrelOf(Steps.<Integer, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default DoubleStream mapToDouble(IntToDoubleFunction change) { return DoubleStream.petrelOf(Steps.<Integer, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default LongStream asLongStream() { return mapToLong(item -> item); }
    default DoubleStream asDoubleStream() { return mapToDouble(item -> item); }
    default IntStream limit(long count) { return petrelOf(Steps.limit(iterator(), count)); }
    default IntStream skip(long count) { return petrelOf(Steps.skip(iterator(), count)); }
    default Stream<Integer> boxed() { return Stream.petrelOf(iterator()); }
    default IntStream distinct() { return petrelOf(boxed().distinct().iterator()); }

    default IntStream sorted() {
        int[] all = toArray();
        Arrays.sort(all);
        return of(all);
    }

    default IntStream peek(IntConsumer action) {
        return map(item -> {
            action.accept(item);
            return item;
        });
    }

    default void forEach(IntConsumer action) {
        for (Iterator<Integer> all = iterator(); all.hasNext(); ) action.accept(all.next());
    }

    default void forEachOrdered(IntConsumer action) { forEach(action); }

    default int[] toArray() {
        List<Integer> all = boxed().petrelAll();
        int[] out = new int[all.size()];
        for (int i = 0; i < out.length; i++) out[i] = all.get(i);
        return out;
    }

    default int reduce(int first, IntBinaryOperator join) {
        for (Iterator<Integer> all = iterator(); all.hasNext(); ) first = join.applyAsInt(first, all.next());
        return first;
    }

    default OptionalInt reduce(IntBinaryOperator join) {
        Iterator<Integer> all = iterator();
        if (!all.hasNext()) return OptionalInt.empty();
        int value = all.next();
        while (all.hasNext()) value = join.applyAsInt(value, all.next());
        return OptionalInt.of(value);
    }

    default int sum() { return reduce(0, (a, b) -> a + b); }
    default OptionalInt min() { return reduce((a, b) -> Math.min(a, b)); }
    default OptionalInt max() { return reduce((a, b) -> Math.max(a, b)); }
    default long count() { return boxed().count(); }

    default OptionalDouble average() {
        double sum = 0;
        long count = 0;
        for (Iterator<Integer> all = iterator(); all.hasNext(); count++) sum += all.next();
        return count == 0 ? OptionalDouble.empty() : OptionalDouble.of(sum / count);
    }

    default boolean anyMatch(IntPredicate test) { return filter(test).iterator().hasNext(); }
    default boolean allMatch(IntPredicate test) { return !anyMatch(item -> !test.test(item)); }
    default boolean noneMatch(IntPredicate test) { return !anyMatch(test); }
    default OptionalInt findAny() { return findFirst(); }

    default OptionalInt findFirst() {
        Iterator<Integer> all = iterator();
        return all.hasNext() ? OptionalInt.of(all.next()) : OptionalInt.empty();
    }
}
