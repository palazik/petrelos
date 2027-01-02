// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

public final class Collectors {
    private Collectors() {}

    private static <T, A, R> Collector<T, A, R> make(Supplier<A> make, BiConsumer<A, T> add, BinaryOperator<A> join, Function<A, R> finish) { return Collector.of(make, add, join, finish); }

    private static <E, C extends Collection<E>> BinaryOperator<C> both() {
        return (a, b) -> {
            a.addAll(b);
            return a;
        };
    }

    private static <K, V, M extends Map<K, V>> BinaryOperator<M> both(BinaryOperator<V> join) {
        return (a, b) -> {
            for (Map.Entry<K, V> one : b.entrySet()) a.merge(one.getKey(), one.getValue(), join);
            return a;
        };
    }

    public static <T, C extends Collection<T>> Collector<T, ?, C> toCollection(Supplier<C> make) { return make(make, (all, item) -> all.add(item), Collectors.<T, C>both(), all -> all); }
    public static <T> Collector<T, ?, List<T>> toList() { return Collectors.<T, List<T>>toCollection(() -> new ArrayList<T>()); }
    public static <T> Collector<T, ?, List<T>> toUnmodifiableList() { return collectingAndThen(toList(), all -> (List<T>) List.of(all.toArray())); }
    public static <T> Collector<T, ?, Set<T>> toSet() { return Collectors.<T, Set<T>>toCollection(() -> new HashSet<T>()); }
    public static <T> Collector<T, ?, Set<T>> toUnmodifiableSet() { return collectingAndThen(toSet(), all -> (Set<T>) Set.of(all.toArray())); }
    public static Collector<CharSequence, ?, String> joining() { return joining(""); }
    public static Collector<CharSequence, ?, String> joining(CharSequence mark) { return joining(mark, "", ""); }

    public static Collector<CharSequence, ?, String> joining(CharSequence mark, CharSequence before, CharSequence after) {
        return make(() -> new StringJoiner(mark, before, after), (all, item) -> all.add(item), (a, b) -> a.merge(b), all -> all.toString());
    }

    public static <T, U, A, R> Collector<T, ?, R> mapping(Function<? super T, ? extends U> change, Collector<? super U, A, R> next) {
        BiConsumer<A, ? super U> add = next.accumulator();
        return make(next.supplier(), (all, item) -> add.accept(all, change.apply(item)), next.combiner(), next.finisher());
    }

    public static <T, U, A, R> Collector<T, ?, R> flatMapping(Function<? super T, ? extends Stream<? extends U>> change, Collector<? super U, A, R> next) {
        BiConsumer<A, ? super U> add = next.accumulator();
        return make(next.supplier(), (all, item) -> {
            Stream<? extends U> some = change.apply(item);
            if (some != null) some.forEach(one -> add.accept(all, one));
        }, next.combiner(), next.finisher());
    }

    public static <T, A, R> Collector<T, ?, R> filtering(Predicate<? super T> test, Collector<? super T, A, R> next) {
        BiConsumer<A, ? super T> add = next.accumulator();
        return make(next.supplier(), (all, item) -> { if (test.test(item)) add.accept(all, item); }, next.combiner(), next.finisher());
    }

    public static <T, A, R, S> Collector<T, A, S> collectingAndThen(Collector<T, A, R> next, Function<R, S> then) { return make(next.supplier(), next.accumulator(), next.combiner(), next.finisher().andThen(then)); }
    public static <T> Collector<T, ?, Long> counting() { return summingLong(item -> 1); }
    public static <T> Collector<T, ?, Optional<T>> minBy(Comparator<? super T> order) { return reducing(BinaryOperator.minBy(order)); }
    public static <T> Collector<T, ?, Optional<T>> maxBy(Comparator<? super T> order) { return reducing(BinaryOperator.maxBy(order)); }

    public static <T> Collector<T, ?, Integer> summingInt(ToIntFunction<? super T> number) {
        return make(() -> new int[1], (sum, item) -> sum[0] += number.applyAsInt(item), (a, b) -> { a[0] += b[0]; return a; }, sum -> sum[0]);
    }

    public static <T> Collector<T, ?, Long> summingLong(ToLongFunction<? super T> number) {
        return make(() -> new long[1], (sum, item) -> sum[0] += number.applyAsLong(item), (a, b) -> { a[0] += b[0]; return a; }, sum -> sum[0]);
    }

    public static <T> Collector<T, ?, Double> summingDouble(ToDoubleFunction<? super T> number) { return collectingAndThen(summarizingDouble(number), all -> all.getSum()); }
    public static <T> Collector<T, ?, Double> averagingInt(ToIntFunction<? super T> number) { return averagingLong(item -> number.applyAsInt(item)); }

    public static <T> Collector<T, ?, Double> averagingLong(ToLongFunction<? super T> number) {
        return make(() -> new long[2], (sum, item) -> {
            sum[0] += number.applyAsLong(item);
            sum[1]++;
        }, (a, b) -> {
            a[0] += b[0];
            a[1] += b[1];
            return a;
        }, sum -> sum[1] == 0 ? 0 : (double) sum[0] / sum[1]);
    }

    public static <T> Collector<T, ?, Double> averagingDouble(ToDoubleFunction<? super T> number) { return collectingAndThen(summarizingDouble(number), all -> all.getAverage()); }

    public static <T> Collector<T, ?, IntSummaryStatistics> summarizingInt(ToIntFunction<? super T> number) {
        return make(IntSummaryStatistics::new, (all, item) -> all.accept(number.applyAsInt(item)), (a, b) -> { a.combine(b); return a; }, all -> all);
    }

    public static <T> Collector<T, ?, LongSummaryStatistics> summarizingLong(ToLongFunction<? super T> number) {
        return make(LongSummaryStatistics::new, (all, item) -> all.accept(number.applyAsLong(item)), (a, b) -> { a.combine(b); return a; }, all -> all);
    }

    public static <T> Collector<T, DoubleSummaryStatistics, DoubleSummaryStatistics> summarizingDouble(ToDoubleFunction<? super T> number) {
        return make(DoubleSummaryStatistics::new, (all, item) -> all.accept(number.applyAsDouble(item)), (a, b) -> { a.combine(b); return a; }, all -> all);
    }

    public static <T> Collector<T, ?, T> reducing(T first, BinaryOperator<T> join) { return reducing(first, item -> item, join); }

    @SuppressWarnings("unchecked") public static <T> Collector<T, ?, Optional<T>> reducing(BinaryOperator<T> join) {
        return make(() -> new Object[2], (now, item) -> {
            now[0] = now[1] == null ? item : join.apply((T) now[0], item);
            now[1] = true;
        }, (a, b) -> {
            if (a[1] == null) return b;
            if (b[1] != null) a[0] = join.apply((T) a[0], (T) b[0]);
            return a;
        }, now -> Optional.ofNullable((T) now[0]));
    }

    @SuppressWarnings("unchecked") public static <T, U> Collector<T, ?, U> reducing(U first, Function<? super T, ? extends U> change, BinaryOperator<U> join) {
        return make(() -> new Object[] {first}, (now, item) -> now[0] = join.apply((U) now[0], change.apply(item)), (a, b) -> {
            a[0] = join.apply((U) a[0], (U) b[0]);
            return a;
        }, now -> (U) now[0]);
    }

    private static IllegalStateException twice(Object key, Object a, Object b) { return new IllegalStateException(String.format("Duplicate key %s (attempted merging values %s and %s)", key, a, b)); }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value) { return unique(key, value, () -> new HashMap<K, U>()); }

    private static <T, K, U, M extends Map<K, U>> Collector<T, M, M> unique(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, Supplier<M> make) {
        return make(make, (map, item) -> {
            K k = key.apply(item);
            U v = Objects.requireNonNull(value.apply(item)), old = map.putIfAbsent(k, v);
            if (old != null) throw twice(k, old, v);
        }, (a, b) -> {
            for (Map.Entry<K, U> one : b.entrySet()) {
                U old = a.putIfAbsent(one.getKey(), one.getValue());
                if (old != null) throw twice(one.getKey(), old, one.getValue());
            }
            return a;
        }, map -> map);
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, BinaryOperator<U> join) {
        return toMap(key, value, join, () -> new HashMap<K, U>());
    }

    public static <T, K, U, M extends Map<K, U>> Collector<T, ?, M> toMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, BinaryOperator<U> join, Supplier<M> make) {
        return make(make, (map, item) -> map.merge(key.apply(item), value.apply(item), join), Collectors.<K, U, M>both(join), map -> map);
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toUnmodifiableMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value) { return collectingAndThen(unique(key, value, () -> new HashMap<K, U>()), map -> Map.copyOf(map)); }
    public static <T, K, U> Collector<T, ?, Map<K, U>> toUnmodifiableMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, BinaryOperator<U> join) { return collectingAndThen(toMap(key, value, join), map -> Map.copyOf(map)); }
    public static <T, K, U> Collector<T, ?, ConcurrentMap<K, U>> toConcurrentMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value) { return Collectors.<T, K, U, ConcurrentMap<K, U>>unique(key, value, () -> new ConcurrentHashMap<K, U>()); }
    public static <T, K, U> Collector<T, ?, ConcurrentMap<K, U>> toConcurrentMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, BinaryOperator<U> join) { return toConcurrentMap(key, value, join, () -> new ConcurrentHashMap<K, U>()); }
    public static <T, K, U, M extends ConcurrentMap<K, U>> Collector<T, ?, M> toConcurrentMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value, BinaryOperator<U> join, Supplier<M> make) { return toMap(key, value, join, make); }
    public static <T, K> Collector<T, ?, Map<K, List<T>>> groupingBy(Function<? super T, ? extends K> key) { return groupingBy(key, toList()); }
    public static <T, K, A, D> Collector<T, ?, Map<K, D>> groupingBy(Function<? super T, ? extends K> key, Collector<? super T, A, D> next) { return groupingBy(key, () -> new HashMap<K, D>(), next); }

    @SuppressWarnings("unchecked") public static <T, K, D, A, M extends Map<K, D>> Collector<T, ?, M> groupingBy(Function<? super T, ? extends K> key, Supplier<M> make, Collector<? super T, A, D> next) {
        BiConsumer<A, ? super T> add = next.accumulator();
        return Collectors.<T, Map<K, A>, M>make(() -> (Map<K, A>) make.get(), (map, item) -> add.accept(map.computeIfAbsent(Objects.requireNonNull(key.apply(item), "element cannot be mapped to a null key"), k -> next.supplier().get()), item),
            Collectors.<K, A, Map<K, A>>both(next.combiner()), map -> {
                ((Map<K, Object>) map).replaceAll((k, all) -> next.finisher().apply((A) all));
                return (M) map;
            });
    }

    public static <T, K> Collector<T, ?, ConcurrentMap<K, List<T>>> groupingByConcurrent(Function<? super T, ? extends K> key) { return groupingByConcurrent(key, toList()); }
    public static <T, K, A, D> Collector<T, ?, ConcurrentMap<K, D>> groupingByConcurrent(Function<? super T, ? extends K> key, Collector<? super T, A, D> next) { return groupingByConcurrent(key, () -> new ConcurrentHashMap<K, D>(), next); }
    public static <T, K, A, D, M extends ConcurrentMap<K, D>> Collector<T, ?, M> groupingByConcurrent(Function<? super T, ? extends K> key, Supplier<M> make, Collector<? super T, A, D> next) { return groupingBy(key, make, next); }

    /** False and true, always both, and in this order. */
    private static final class Two<V> extends java.util.AbstractMap<Boolean, V> {
        private final V no, yes;

        Two(V no, V yes) {
            this.no = no;
            this.yes = yes;
        }

        public V get(Object key) { return key instanceof Boolean ? (Boolean) key ? yes : no : null; }

        public Set<Map.Entry<Boolean, V>> entrySet() {
            return new java.util.AbstractSet<Map.Entry<Boolean, V>>() {
                public int size() { return 2; }
                public java.util.Iterator<Map.Entry<Boolean, V>> iterator() { return java.util.Arrays.<Map.Entry<Boolean, V>>asList(new SimpleImmutableEntry<>(false, no), new SimpleImmutableEntry<>(true, yes)).iterator(); }
            };
        }
    }

    public static <T> Collector<T, ?, Map<Boolean, List<T>>> partitioningBy(Predicate<? super T> test) { return partitioningBy(test, toList()); }

    @SuppressWarnings("unchecked") public static <T, D, A> Collector<T, ?, Map<Boolean, D>> partitioningBy(Predicate<? super T> test, Collector<? super T, A, D> next) {
        BiConsumer<A, ? super T> add = next.accumulator();
        return make(() -> new Object[] {next.supplier().get(), next.supplier().get()}, (two, item) -> add.accept((A) two[test.test(item) ? 1 : 0], item), (a, b) -> {
            for (int i = 0; i < 2; i++) a[i] = next.combiner().apply((A) a[i], (A) b[i]);
            return a;
        }, two -> new Two<D>(next.finisher().apply((A) two[0]), next.finisher().apply((A) two[1])));
    }

    public static <T, A, B, R> Collector<T, ?, R> teeing(Collector<? super T, ?, A> first, Collector<? super T, ?, B> second, BiFunction<? super A, ? super B, R> join) { return tee(first, second, join); }

    @SuppressWarnings("unchecked") private static <T, X, Y, A, B, R> Collector<T, ?, R> tee(Collector<? super T, X, A> first, Collector<? super T, Y, B> second, BiFunction<? super A, ? super B, R> join) {
        return make(() -> new Object[] {first.supplier().get(), second.supplier().get()}, (two, item) -> {
            first.accumulator().accept((X) two[0], item);
            second.accumulator().accept((Y) two[1], item);
        }, (a, b) -> {
            a[0] = first.combiner().apply((X) a[0], (X) b[0]);
            a[1] = second.combiner().apply((Y) a[1], (Y) b[1]);
            return a;
        }, two -> join.apply(first.finisher().apply((X) two[0]), second.finisher().apply((Y) two[1])));
    }
}
