// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.function.ObjLongConsumer;
import java.util.function.Supplier;
import java.util.function.BiConsumer;
import java.util.Spliterators;
import java.util.Spliterator;
import java.util.PrimitiveIterator;
import java.util.LongSummaryStatistics;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.function.LongBinaryOperator;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import java.util.function.LongPredicate;
import java.util.function.LongSupplier;
import java.util.function.LongUnaryOperator;
import java.util.function.LongToIntFunction;
import java.util.function.LongToDoubleFunction;

/** A stream of numbers. They are boxed on the way. */
public interface LongStream extends BaseStream<Long, LongStream> {
    static LongStream petrelOf(Iterator<Long> all) { return petrelOn(null, all); }

    static LongStream petrelOn(BaseStream<?, ?> from, Iterator<Long> all) {
        PrimitiveIterator.OfLong walk = new PrimitiveIterator.OfLong() {
            public boolean hasNext() { return all.hasNext(); }
            public long nextLong() { return all.next(); }
            public Long next() { return all.next(); }
        };
        return new Pipe.Longs(from, walk);
    }

    PrimitiveIterator.OfLong iterator();
    default Spliterator.OfLong spliterator() { return Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default LongStream sequential() { return this; }
    default LongStream parallel() { return this; }
    default LongStream flatMap(LongFunction<? extends LongStream> change) { return petrelOn(this, Steps.<Long, Long>flat(iterator(), item -> change.apply(item))); }

    default <R> R collect(Supplier<R> make, ObjLongConsumer<R> add, BiConsumer<R, R> join) {
        R out = make.get();
        for (PrimitiveIterator.OfLong all = iterator(); all.hasNext(); ) add.accept(out, all.nextLong());
        return out;
    }

    default LongSummaryStatistics summaryStatistics() {
        LongSummaryStatistics out = new LongSummaryStatistics();
        forEach(out);
        return out;
    }

    static LongStream empty() { return of(new long[0]); }
    static LongStream of(long item) { return of(new long[] {item}); }

    static LongStream of(long... items) {
        return petrelOf(new Iterator<Long>() {
            private int at;

            public boolean hasNext() { return at < items.length; }
            public Long next() { return items[at++]; }
        });
    }

    static LongStream concat(LongStream a, LongStream b) { return petrelOf(Steps.<Long>join(a.iterator(), b.iterator())); }
    static LongStream generate(LongSupplier make) { return petrelOf(Stream.<Long>generate(() -> make.getAsLong()).iterator()); }
    static LongStream iterate(long first, LongUnaryOperator change) { return petrelOf(Stream.<Long>iterate(first, item -> change.applyAsLong(item)).iterator()); }
    static LongStream rangeClosed(long start, long last) { return range(start, last + 1); }

    static LongStream range(long start, long end) {
        return petrelOf(new Iterator<Long>() {
            private long at = start;

            public boolean hasNext() { return at < end; }
            public Long next() { return at++; }
        });
    }


    default LongStream filter(LongPredicate test) { return petrelOn(this, Steps.filter(iterator(), item -> test.test(item))); }
    default LongStream map(LongUnaryOperator change) { return petrelOn(this, Steps.<Long, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default <U> Stream<U> mapToObj(LongFunction<? extends U> change) { return Stream.petrelOn(this, Steps.<Long, U>map(iterator(), item -> change.apply(item))); }
    default IntStream mapToInt(LongToIntFunction change) { return IntStream.petrelOn(this, Steps.<Long, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default DoubleStream mapToDouble(LongToDoubleFunction change) { return DoubleStream.petrelOn(this, Steps.<Long, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default DoubleStream asDoubleStream() { return mapToDouble(item -> item); }
    default LongStream limit(long count) { return petrelOn(this, Steps.limit(iterator(), count)); }
    default LongStream skip(long count) { return petrelOn(this, Steps.skip(iterator(), count)); }
    default Stream<Long> boxed() { return Stream.petrelOn(this, iterator()); }
    default LongStream distinct() { return petrelOn(this, boxed().distinct().iterator()); }

    default LongStream sorted() {
        Iterator<Long> from = iterator();
        return petrelOn(this, Steps.later(() -> {
            long[] all = petrelOf(from).toArray();
            Arrays.sort(all);
            return of(all).iterator();
        }));
    }

    default LongStream peek(LongConsumer action) {
        return map(item -> {
            action.accept(item);
            return item;
        });
    }

    default void forEach(LongConsumer action) {
        for (Iterator<Long> all = iterator(); all.hasNext(); ) action.accept(all.next());
    }

    default void forEachOrdered(LongConsumer action) { forEach(action); }

    default long[] toArray() {
        List<Long> all = boxed().petrelAll();
        long[] out = new long[all.size()];
        for (int i = 0; i < out.length; i++) out[i] = all.get(i);
        return out;
    }

    default long reduce(long first, LongBinaryOperator join) {
        for (Iterator<Long> all = iterator(); all.hasNext(); ) first = join.applyAsLong(first, all.next());
        return first;
    }

    default OptionalLong reduce(LongBinaryOperator join) {
        Iterator<Long> all = iterator();
        if (!all.hasNext()) return OptionalLong.empty();
        long value = all.next();
        while (all.hasNext()) value = join.applyAsLong(value, all.next());
        return OptionalLong.of(value);
    }

    default long sum() { return reduce(0, (a, b) -> a + b); }
    default OptionalLong min() { return reduce((a, b) -> Math.min(a, b)); }
    default OptionalLong max() { return reduce((a, b) -> Math.max(a, b)); }
    default long count() { return boxed().count(); }

    default OptionalDouble average() {
        double sum = 0;
        long count = 0;
        for (Iterator<Long> all = iterator(); all.hasNext(); count++) sum += all.next();
        return count == 0 ? OptionalDouble.empty() : OptionalDouble.of(sum / count);
    }

    default boolean anyMatch(LongPredicate test) { return filter(test).iterator().hasNext(); }
    default boolean allMatch(LongPredicate test) { return !anyMatch(item -> !test.test(item)); }
    default boolean noneMatch(LongPredicate test) { return !anyMatch(test); }
    default OptionalLong findAny() { return findFirst(); }

    default OptionalLong findFirst() {
        Iterator<Long> all = iterator();
        return all.hasNext() ? OptionalLong.of(all.next()) : OptionalLong.empty();
    }
    interface Builder extends java.util.function.LongConsumer {
        void accept(long item);
        LongStream build();

        default Builder add(long item) {
            accept(item);
            return this;
        }
    }

    @FunctionalInterface interface LongMapMultiConsumer { void accept(long item, java.util.function.LongConsumer to); }

    static Builder builder() {
        Stream.Builder<Long> all = Stream.builder();
        return new Builder() {
            public void accept(long item) { all.accept(item); }
            public LongStream build() { return petrelOf(all.build().iterator()); }
        };
    }

    static LongStream iterate(long first, java.util.function.LongPredicate goes, java.util.function.LongUnaryOperator change) { return petrelOf(Stream.<Long>iterate(first, item -> goes.test(item), item -> change.applyAsLong(item)).iterator()); }
    default LongStream takeWhile(java.util.function.LongPredicate test) { return petrelOn(this, boxed().takeWhile(item -> test.test(item)).iterator()); }
    default LongStream dropWhile(java.util.function.LongPredicate test) { return petrelOn(this, boxed().dropWhile(item -> test.test(item)).iterator()); }

    default LongStream mapMulti(LongMapMultiConsumer change) {
        return flatMap(item -> {
            Builder all = builder();
            change.accept(item, all);
            return all.build();
        });
    }
}
