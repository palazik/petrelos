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
    static IntStream petrelOf(Iterator<Integer> all) { return petrelOn(null, all); }

    static IntStream petrelOn(BaseStream<?, ?> from, Iterator<Integer> all) {
        PrimitiveIterator.OfInt walk = new PrimitiveIterator.OfInt() {
            public boolean hasNext() { return all.hasNext(); }
            public int nextInt() { return all.next(); }
            public Integer next() { return all.next(); }
        };
        return new Pipe.Ints(from, walk);
    }

    PrimitiveIterator.OfInt iterator();
    default Spliterator.OfInt spliterator() { return Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default IntStream sequential() { return this; }
    default IntStream parallel() { return this; }
    default IntStream flatMap(IntFunction<? extends IntStream> change) { return petrelOn(this, Steps.<Integer, Integer>flat(iterator(), item -> change.apply(item))); }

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
    static IntStream rangeClosed(int start, int last) { return start > last ? empty() : LongStream.range(start, last + 1L).mapToInt(item -> (int) item); }

    static IntStream range(int start, int end) {
        return petrelOf(new Iterator<Integer>() {
            private int at = start;

            public boolean hasNext() { return at < end; }
            public Integer next() { return at++; }
        });
    }


    default IntStream filter(IntPredicate test) { return petrelOn(this, Steps.filter(iterator(), item -> test.test(item))); }
    default IntStream map(IntUnaryOperator change) { return petrelOn(this, Steps.<Integer, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default <U> Stream<U> mapToObj(IntFunction<? extends U> change) { return Stream.petrelOn(this, Steps.<Integer, U>map(iterator(), item -> change.apply(item))); }
    default LongStream mapToLong(IntToLongFunction change) { return LongStream.petrelOn(this, Steps.<Integer, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default DoubleStream mapToDouble(IntToDoubleFunction change) { return DoubleStream.petrelOn(this, Steps.<Integer, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default LongStream asLongStream() { return mapToLong(item -> item); }
    default DoubleStream asDoubleStream() { return mapToDouble(item -> item); }
    default IntStream limit(long count) { return petrelOn(this, Steps.limit(iterator(), count)); }
    default IntStream skip(long count) { return petrelOn(this, Steps.skip(iterator(), count)); }
    default Stream<Integer> boxed() { return Stream.petrelOn(this, iterator()); }
    default IntStream distinct() { return petrelOn(this, boxed().distinct().iterator()); }

    default IntStream sorted() {
        Iterator<Integer> from = iterator();
        return petrelOn(this, Steps.later(() -> {
            int[] all = petrelOf(from).toArray();
            Arrays.sort(all);
            return of(all).iterator();
        }));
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
    interface Builder extends java.util.function.IntConsumer {
        void accept(int item);
        IntStream build();

        default Builder add(int item) {
            accept(item);
            return this;
        }
    }

    @FunctionalInterface interface IntMapMultiConsumer { void accept(int item, java.util.function.IntConsumer to); }

    static Builder builder() {
        Stream.Builder<Integer> all = Stream.builder();
        return new Builder() {
            public void accept(int item) { all.accept(item); }
            public IntStream build() { return petrelOf(all.build().iterator()); }
        };
    }

    static IntStream iterate(int first, java.util.function.IntPredicate goes, java.util.function.IntUnaryOperator change) { return petrelOf(Stream.<Integer>iterate(first, item -> goes.test(item), item -> change.applyAsInt(item)).iterator()); }
    default IntStream takeWhile(java.util.function.IntPredicate test) { return petrelOn(this, boxed().takeWhile(item -> test.test(item)).iterator()); }
    default IntStream dropWhile(java.util.function.IntPredicate test) { return petrelOn(this, boxed().dropWhile(item -> test.test(item)).iterator()); }

    default IntStream mapMulti(IntMapMultiConsumer change) {
        return flatMap(item -> {
            Builder all = builder();
            change.accept(item, all);
            return all.build();
        });
    }
}
