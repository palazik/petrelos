// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.stream;

import java.util.Collections;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;

public interface Collector<T, A, R> {
    enum Characteristics { CONCURRENT, UNORDERED, IDENTITY_FINISH }

    Supplier<A> supplier();
    BiConsumer<A, T> accumulator();
    BinaryOperator<A> combiner();
    Function<A, R> finisher();
    Set<Characteristics> characteristics();

    static <T, A, R> Collector<T, A, R> of(Supplier<A> make, BiConsumer<A, T> add, BinaryOperator<A> join,
            Function<A, R> finish, Characteristics... kinds) {
        return new Collector<T, A, R>() {
            public Supplier<A> supplier() { return make; }
            public BiConsumer<A, T> accumulator() { return add; }
            public BinaryOperator<A> combiner() { return join; }
            public Function<A, R> finisher() { return finish; }
            public Set<Characteristics> characteristics() { return Collections.emptySet(); }
        };
    }
    static <T, R> Collector<T, R, R> of(Supplier<R> make, BiConsumer<R, T> add, BinaryOperator<R> join, Characteristics... kinds) { return of(make, add, join, all -> all, kinds); }
}
