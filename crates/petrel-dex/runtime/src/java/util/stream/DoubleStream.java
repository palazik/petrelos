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
    static DoubleStream petrelOf(Iterator<Double> all) {
        PrimitiveIterator.OfDouble walk = new PrimitiveIterator.OfDouble() {
            public boolean hasNext() { return all.hasNext(); }
            public double nextDouble() { return all.next(); }
            public Double next() { return all.next(); }
        };
        return () -> walk;
    }

    PrimitiveIterator.OfDouble iterator();
    default Spliterator.OfDouble spliterator() { return Spliterators.spliteratorUnknownSize(iterator(), 0); }
    default DoubleStream sequential() { return this; }
    default DoubleStream parallel() { return this; }
    default DoubleStream flatMap(DoubleFunction<? extends DoubleStream> change) { return petrelOf(Steps.<Double, Double>flat(iterator(), item -> change.apply(item).iterator())); }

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

    default DoubleStream filter(DoublePredicate test) { return petrelOf(Steps.filter(iterator(), item -> test.test(item))); }
    default DoubleStream map(DoubleUnaryOperator change) { return petrelOf(Steps.<Double, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default <U> Stream<U> mapToObj(DoubleFunction<? extends U> change) { return Stream.petrelOf(Steps.<Double, U>map(iterator(), item -> change.apply(item))); }
    default IntStream mapToInt(DoubleToIntFunction change) { return IntStream.petrelOf(Steps.<Double, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default LongStream mapToLong(DoubleToLongFunction change) { return LongStream.petrelOf(Steps.<Double, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default DoubleStream limit(long count) { return petrelOf(Steps.limit(iterator(), count)); }
    default DoubleStream skip(long count) { return petrelOf(Steps.skip(iterator(), count)); }
    default Stream<Double> boxed() { return Stream.petrelOf(iterator()); }
    default DoubleStream distinct() { return petrelOf(boxed().distinct().iterator()); }

    default DoubleStream sorted() {
        double[] all = toArray();
        Arrays.sort(all);
        return of(all);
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

    default double sum() { return reduce(0, (a, b) -> a + b); }
    default OptionalDouble min() { return reduce((a, b) -> Math.min(a, b)); }
    default OptionalDouble max() { return reduce((a, b) -> Math.max(a, b)); }
    default long count() { return boxed().count(); }

    default OptionalDouble average() {
        double sum = 0;
        long count = 0;
        for (Iterator<Double> all = iterator(); all.hasNext(); count++) sum += all.next();
        return count == 0 ? OptionalDouble.empty() : OptionalDouble.of(sum / count);
    }

    default boolean anyMatch(DoublePredicate test) { return filter(test).iterator().hasNext(); }
    default boolean allMatch(DoublePredicate test) { return !anyMatch(item -> !test.test(item)); }
    default boolean noneMatch(DoublePredicate test) { return !anyMatch(test); }
    default OptionalDouble findAny() { return findFirst(); }

    default OptionalDouble findFirst() {
        Iterator<Double> all = iterator();
        return all.hasNext() ? OptionalDouble.of(all.next()) : OptionalDouble.empty();
    }
}
