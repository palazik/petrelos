// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class Collectors {
    private Collectors() {}

    private static <T, A, R> Collector<T, A, R> make(Supplier<A> make, BiConsumer<A, T> add, Function<A, R> finish) {
        return Collector.of(make, add, (a, b) -> a, finish);
    }

    public static <T, C extends Collection<T>> Collector<T, ?, C> toCollection(Supplier<C> make) {
        return make(make, (all, item) -> all.add(item), all -> all);
    }

    public static <T> Collector<T, ?, List<T>> toList() {
        return make(() -> new ArrayList<T>(), (all, item) -> all.add(item), all -> all);
    }

    public static <T> Collector<T, ?, Set<T>> toSet() {
        return make(() -> new HashSet<T>(), (all, item) -> all.add(item), all -> all);
    }

    public static Collector<CharSequence, ?, String> joining() {
        return joining("");
    }

    public static Collector<CharSequence, ?, String> joining(CharSequence mark) {
        return joining(mark, "", "");
    }

    public static Collector<CharSequence, ?, String> joining(CharSequence mark, CharSequence before, CharSequence after) {
        return make(() -> new StringJoiner(mark, before, after), (all, item) -> all.add(item), all -> all.toString());
    }

    public static <T> Collector<T, ?, Long> counting() {
        return make(() -> new long[1], (count, item) -> count[0]++, count -> count[0]);
    }

    public static <T, U, A, R> Collector<T, ?, R> mapping(Function<? super T, ? extends U> change, Collector<? super U, A, R> next) {
        BiConsumer<A, ? super U> add = next.accumulator();
        return make(next.supplier(), (all, item) -> add.accept(all, change.apply(item)), next.finisher());
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> key, Function<? super T, ? extends U> value) {
        return toMap(key, value, (a, b) -> {
            throw new IllegalStateException("Duplicate key for values " + a + " and " + b);
        });
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> key,
            Function<? super T, ? extends U> value, BinaryOperator<U> join) {
        return toMap(key, value, join, () -> new HashMap<K, U>());
    }

    public static <T, K, U, M extends Map<K, U>> Collector<T, ?, M> toMap(Function<? super T, ? extends K> key,
            Function<? super T, ? extends U> value, BinaryOperator<U> join, Supplier<M> make) {
        return make(make, (map, item) -> map.merge(key.apply(item), value.apply(item), join), map -> map);
    }

    public static <T, K> Collector<T, ?, Map<K, List<T>>> groupingBy(Function<? super T, ? extends K> key) {
        return groupingBy(key, toList());
    }

    public static <T, K, A, D> Collector<T, ?, Map<K, D>> groupingBy(Function<? super T, ? extends K> key, Collector<? super T, A, D> next) {
        return groupingBy(key, () -> new HashMap<K, D>(), next);
    }

    public static <T, K, D, A, M extends Map<K, D>> Collector<T, ?, M> groupingBy(Function<? super T, ? extends K> key,
            Supplier<M> make, Collector<? super T, A, D> next) {
        BiConsumer<A, ? super T> add = next.accumulator();
        return Collectors.<T, Map<K, A>, M>make(() -> (Map<K, A>) make.get(),
            (map, item) -> add.accept(map.computeIfAbsent(key.apply(item), k -> next.supplier().get()), item),
            map -> {
                ((Map<K, Object>) map).replaceAll((k, all) -> next.finisher().apply((A) all));
                return (M) map;
            });
    }

    public static <T> Collector<T, ?, Map<Boolean, List<T>>> partitioningBy(Predicate<? super T> test) {
        return make(() -> {
            Map<Boolean, List<T>> map = new HashMap<>();
            map.put(false, new ArrayList<>());
            map.put(true, new ArrayList<>());
            return map;
        }, (map, item) -> map.get(test.test(item)).add(item), map -> map);
    }
}
