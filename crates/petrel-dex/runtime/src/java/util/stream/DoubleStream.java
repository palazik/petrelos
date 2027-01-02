// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.function.ObjDoubleConsumer;
import java.util.function.Supplier;
import java.util.function.BiConsumer;
import java.util.Spliterators;
import java.util.Spliterator;
import java.util.PrimitiveIterator;
import java.util.DoubleSummaryStatistics;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoublePredicate;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.DoubleToIntFunction;
import java.util.function.DoubleToLongFunction;

/** A stream of numbers. They are boxed on the way. */
public interface DoubleStream extends BaseStream<Double, DoubleStream> {
    static DoubleStream petrelOf(Iterator<Double> all) { return petrelOn(null, all); }

    static DoubleStream petrelOn(BaseStream<?, ?> from, Iterator<Double> all) {
        PrimitiveIterator.OfDouble walk = new PrimitiveIterator.OfDouble() {
            public boolean hasNext() { return all.hasNext(); }
            public double nextDouble() { return all.next(); }
            public Double next() { return all.next(); }
        };
        return new Pipe.Doubles(from, walk);
    }

    PrimitiveIterator.OfDouble iterator();
    default Spliterator.OfDouble spliterator() { return Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default DoubleStream sequential() { return this; }
    default DoubleStream parallel() { return this; }
    default DoubleStream flatMap(DoubleFunction<? extends DoubleStream> change) { return petrelOn(this, Steps.<Double, Double>flat(iterator(), item -> change.apply(item))); }

    default <R> R collect(Supplier<R> make, ObjDoubleConsumer<R> add, BiConsumer<R, R> join) {
        R out = make.get();
        for (PrimitiveIterator.OfDouble all = iterator(); all.hasNext(); ) add.accept(out, all.nextDouble());
        return out;
    }

    default DoubleSummaryStatistics summaryStatistics() {
        DoubleSummaryStatistics out = new DoubleSummaryStatistics();
        forEach(out);
        return out;
    }

    static DoubleStream empty() { return of(new double[0]); }
    static DoubleStream of(double item) { return of(new double[] {item}); }

    static DoubleStream of(double... items) {
        return petrelOf(new Iterator<Double>() {
            private int at;

            public boolean hasNext() { return at < items.length; }
            public Double next() { return items[at++]; }
        });
    }

    static DoubleStream concat(DoubleStream a, DoubleStream b) { return petrelOf(Steps.<Double>join(a.iterator(), b.iterator())); }
    static DoubleStream generate(DoubleSupplier make) { return petrelOf(Stream.<Double>generate(() -> make.getAsDouble()).iterator()); }
    static DoubleStream iterate(double first, DoubleUnaryOperator change) { return petrelOf(Stream.<Double>iterate(first, item -> change.applyAsDouble(item)).iterator()); }

    default DoubleStream filter(DoublePredicate test) { return petrelOn(this, Steps.filter(iterator(), item -> test.test(item))); }
    default DoubleStream map(DoubleUnaryOperator change) { return petrelOn(this, Steps.<Double, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default <U> Stream<U> mapToObj(DoubleFunction<? extends U> change) { return Stream.petrelOn(this, Steps.<Double, U>map(iterator(), item -> change.apply(item))); }
    default IntStream mapToInt(DoubleToIntFunction change) { return IntStream.petrelOn(this, Steps.<Double, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default LongStream mapToLong(DoubleToLongFunction change) { return LongStream.petrelOn(this, Steps.<Double, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default DoubleStream limit(long count) { return petrelOn(this, Steps.limit(iterator(), count)); }
    default DoubleStream skip(long count) { return petrelOn(this, Steps.skip(iterator(), count)); }
    default Stream<Double> boxed() { return Stream.petrelOn(this, iterator()); }
    default DoubleStream distinct() { return petrelOn(this, boxed().distinct().iterator()); }

    default DoubleStream sorted() {
        Iterator<Double> from = iterator();
        return petrelOn(this, Steps.later(() -> {
            double[] all = petrelOf(from).toArray();
            Arrays.sort(all);
            return of(all).iterator();
        }));
    }

    default DoubleStream peek(DoubleConsumer action) {
        return map(item -> {
            action.accept(item);
            return item;
        });
    }

    default void forEach(DoubleConsumer action) {
        for (Iterator<Double> all = iterator(); all.hasNext(); ) action.accept(all.next());
    }

    default void forEachOrdered(DoubleConsumer action) { forEach(action); }

    default double[] toArray() {
        List<Double> all = boxed().petrelAll();
        double[] out = new double[all.size()];
        for (int i = 0; i < out.length; i++) out[i] = all.get(i);
        return out;
    }

    default double reduce(double first, DoubleBinaryOperator join) {
        for (Iterator<Double> all = iterator(); all.hasNext(); ) first = join.applyAsDouble(first, all.next());
        return first;
    }

    default OptionalDouble reduce(DoubleBinaryOperator join) {
        Iterator<Double> all = iterator();
        if (!all.hasNext()) return OptionalDouble.empty();
        double value = all.next();
        while (all.hasNext()) value = join.applyAsDouble(value, all.next());
        return OptionalDouble.of(value);
    }

    default double sum() { return summaryStatistics().getSum(); }
    default OptionalDouble min() { return reduce((a, b) -> Math.min(a, b)); }
    default OptionalDouble max() { return reduce((a, b) -> Math.max(a, b)); }
    default long count() { return boxed().count(); }

    default OptionalDouble average() {
        java.util.DoubleSummaryStatistics all = summaryStatistics();
        return all.getCount() == 0 ? OptionalDouble.empty() : OptionalDouble.of(all.getAverage());
    }

    default boolean anyMatch(DoublePredicate test) { return filter(test).iterator().hasNext(); }
    default boolean allMatch(DoublePredicate test) { return !anyMatch(item -> !test.test(item)); }
    default boolean noneMatch(DoublePredicate test) { return !anyMatch(test); }
    default OptionalDouble findAny() { return findFirst(); }

    default OptionalDouble findFirst() {
        Iterator<Double> all = iterator();
        return all.hasNext() ? OptionalDouble.of(all.next()) : OptionalDouble.empty();
    }
    interface Builder extends java.util.function.DoubleConsumer {
        void accept(double item);
        DoubleStream build();

        default Builder add(double item) {
            accept(item);
            return this;
        }
    }

    @FunctionalInterface interface DoubleMapMultiConsumer { void accept(double item, java.util.function.DoubleConsumer to); }

    static Builder builder() {
        Stream.Builder<Double> all = Stream.builder();
        return new Builder() {
            public void accept(double item) { all.accept(item); }
            public DoubleStream build() { return petrelOf(all.build().iterator()); }
        };
    }

    static DoubleStream iterate(double first, java.util.function.DoublePredicate goes, java.util.function.DoubleUnaryOperator change) { return petrelOf(Stream.<Double>iterate(first, item -> goes.test(item), item -> change.applyAsDouble(item)).iterator()); }
    default DoubleStream takeWhile(java.util.function.DoublePredicate test) { return petrelOn(this, boxed().takeWhile(item -> test.test(item)).iterator()); }
    default DoubleStream dropWhile(java.util.function.DoublePredicate test) { return petrelOn(this, boxed().dropWhile(item -> test.test(item)).iterator()); }

    default DoubleStream mapMulti(DoubleMapMultiConsumer change) {
        return flatMap(item -> {
            Builder all = builder();
            change.accept(item, all);
            return all.build();
        });
    }
}
