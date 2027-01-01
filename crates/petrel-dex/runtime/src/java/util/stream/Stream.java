// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import java.util.function.UnaryOperator;

public interface Stream<T> extends BaseStream<T, Stream<T>> {
    interface Builder<T> extends Consumer<T> {
        Stream<T> build();

        default Builder<T> add(T item) {
            accept(item);
            return this;
        }
    }

    static <T> Stream<T> petrelOf(Iterator<T> all) {
        return () -> all;
    }

    static <T> Builder<T> builder() {
        final ArrayList<T> all = new ArrayList<>();
        return new Builder<T>() {
            public void accept(T item) { all.add(item); }
            public Stream<T> build() { return all.stream(); }
        };
    }

    static <T> Stream<T> empty() { return petrelOf(Collections.<T>emptyIterator()); }
    static <T> Stream<T> of(T item) { return petrelOf(Collections.singletonList(item).iterator()); }
    static <T> Stream<T> of(T... items) { return petrelOf(Arrays.asList(items).iterator()); }
    static <T> Stream<T> concat(Stream<? extends T> a, Stream<? extends T> b) { return petrelOf(Steps.<T>join(a.iterator(), b.iterator())); }

    static <T> Stream<T> generate(Supplier<? extends T> make) {
        return petrelOf(new Iterator<T>() {
            public boolean hasNext() { return true; }
            public T next() { return make.get(); }
        });
    }

    static <T> Stream<T> iterate(T first, UnaryOperator<T> change) {
        return petrelOf(new Iterator<T>() {
            private T last;
            private boolean started;

            public boolean hasNext() { return true; }

            public T next() {
                last = started ? change.apply(last) : first;
                started = true;
                return last;
            }
        });
    }

    default Stream<T> filter(Predicate<? super T> test) { return petrelOf(Steps.filter(iterator(), test)); }
    default <R> Stream<R> map(Function<? super T, ? extends R> change) { return petrelOf(Steps.<T, R>map(iterator(), change)); }
    default IntStream mapToInt(ToIntFunction<? super T> change) { return IntStream.petrelOf(Steps.<T, Integer>map(iterator(), item -> change.applyAsInt(item))); }
    default LongStream mapToLong(ToLongFunction<? super T> change) { return LongStream.petrelOf(Steps.<T, Long>map(iterator(), item -> change.applyAsLong(item))); }
    default DoubleStream mapToDouble(ToDoubleFunction<? super T> change) { return DoubleStream.petrelOf(Steps.<T, Double>map(iterator(), item -> change.applyAsDouble(item))); }
    default Stream<T> limit(long count) { return petrelOf(Steps.limit(iterator(), count)); }
    default Stream<T> skip(long count) { return petrelOf(Steps.skip(iterator(), count)); }

    default <R> Stream<R> flatMap(Function<? super T, ? extends Stream<? extends R>> change) {
        return petrelOf(Steps.<T, R>flat(iterator(), item -> (Iterator<R>) change.apply(item).iterator()));
    }

    default IntStream flatMapToInt(Function<? super T, ? extends IntStream> change) { return IntStream.petrelOf(Steps.<T, Integer>flat(iterator(), item -> change.apply(item).iterator())); }
    default LongStream flatMapToLong(Function<? super T, ? extends LongStream> change) { return LongStream.petrelOf(Steps.<T, Long>flat(iterator(), item -> change.apply(item).iterator())); }
    default DoubleStream flatMapToDouble(Function<? super T, ? extends DoubleStream> change) { return DoubleStream.petrelOf(Steps.<T, Double>flat(iterator(), item -> change.apply(item).iterator())); }

    default Stream<T> takeWhile(Predicate<? super T> test) {
        ArrayList<T> out = new ArrayList<>();
        for (Iterator<T> all = iterator(); all.hasNext(); ) {
            T item = all.next();
            if (!test.test(item)) break;
            out.add(item);
        }
        return out.stream();
    }

    default Stream<T> dropWhile(Predicate<? super T> test) {
        boolean[] going = {false};
        return filter(item -> going[0] || (going[0] = !test.test(item)));
    }

    default Stream<T> peek(Consumer<? super T> action) {
        return map(item -> {
            action.accept(item);
            return item;
        });
    }

    default List<T> petrelAll() {
        ArrayList<T> all = new ArrayList<>();
        for (Iterator<T> items = iterator(); items.hasNext(); ) all.add(items.next());
        return all;
    }

    default Stream<T> sorted() { return sorted(null); }

    default Stream<T> sorted(Comparator<? super T> order) {
        List<T> all = petrelAll();
        all.sort(order);
        return all.stream();
    }

    default Stream<T> distinct() {
        return new LinkedHashSet<>(petrelAll()).stream();
    }

    default void forEach(Consumer<? super T> action) {
        for (Iterator<T> all = iterator(); all.hasNext(); ) action.accept(all.next());
    }

    default void forEachOrdered(Consumer<? super T> action) { forEach(action); }
    default Object[] toArray() { return petrelAll().toArray(); }
    default <A> A[] toArray(IntFunction<A[]> make) { return petrelAll().toArray(make.apply(0)); }
    default List<T> toList() { return Collections.unmodifiableList(petrelAll()); }

    default T reduce(T first, BinaryOperator<T> join) {
        for (Iterator<T> all = iterator(); all.hasNext(); ) first = join.apply(first, all.next());
        return first;
    }

    default Optional<T> reduce(BinaryOperator<T> join) {
        Iterator<T> all = iterator();
        if (!all.hasNext()) return Optional.empty();
        T value = all.next();
        while (all.hasNext()) value = join.apply(value, all.next());
        return Optional.of(value);
    }

    default <U> U reduce(U first, BiFunction<U, ? super T, U> add, BinaryOperator<U> join) {
        for (Iterator<T> all = iterator(); all.hasNext(); ) first = add.apply(first, all.next());
        return first;
    }

    default <R> R collect(Supplier<R> make, BiConsumer<R, ? super T> add, BiConsumer<R, R> join) {
        R out = make.get();
        for (Iterator<T> all = iterator(); all.hasNext(); ) add.accept(out, all.next());
        return out;
    }

    default <R, A> R collect(Collector<? super T, A, R> collector) {
        A out = collector.supplier().get();
        BiConsumer<A, ? super T> add = collector.accumulator();
        for (Iterator<T> all = iterator(); all.hasNext(); ) add.accept(out, all.next());
        return collector.finisher().apply(out);
    }

    default Optional<T> min(Comparator<? super T> order) { return reduce(BinaryOperator.minBy(order)); }
    default Optional<T> max(Comparator<? super T> order) { return reduce(BinaryOperator.maxBy(order)); }

    default long count() {
        long count = 0;
        for (Iterator<T> all = iterator(); all.hasNext(); all.next()) count++;
        return count;
    }

    default boolean anyMatch(Predicate<? super T> test) { return filter(test).iterator().hasNext(); }
    default boolean allMatch(Predicate<? super T> test) { return !anyMatch(item -> !test.test(item)); }
    default boolean noneMatch(Predicate<? super T> test) { return !anyMatch(test); }
    default Optional<T> findAny() { return findFirst(); }

    default Optional<T> findFirst() {
        Iterator<T> all = iterator();
        return all.hasNext() ? Optional.of(all.next()) : Optional.<T>empty();
    }
}
