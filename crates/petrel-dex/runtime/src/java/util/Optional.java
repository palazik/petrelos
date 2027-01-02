// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class Optional<T> {
    private static final Optional<?> EMPTY = new Optional<>(null);

    private final T value;

    private Optional(T value) {
        this.value = value;
    }

    @SuppressWarnings("unchecked")
    public static <T> Optional<T> empty() { return (Optional<T>) EMPTY; }
    public static <T> Optional<T> of(T value) { return new Optional<>(Objects.requireNonNull(value)); }
    public static <T> Optional<T> ofNullable(T value) { return value == null ? Optional.<T>empty() : of(value); }

    public boolean isPresent() { return value != null; }
    public boolean isEmpty() { return value == null; }
    public T orElse(T other) { return value != null ? value : other; }
    public T orElseGet(Supplier<? extends T> other) { return value != null ? value : other.get(); }
    public boolean equals(Object other) { return other instanceof Optional && Objects.equals(((Optional<?>) other).value, value); }
    public int hashCode() { return Objects.hashCode(value); }
    public String toString() { return value == null ? "Optional.empty" : "Optional[" + value + "]"; }

    public T get() {
        if (value == null) throw new NoSuchElementException("No value present");
        return value;
    }

    public T orElseThrow() {
        return get();
    }

    public <X extends Throwable> T orElseThrow(Supplier<? extends X> error) throws X {
        if (value == null) throw error.get();
        return value;
    }

    public void ifPresent(Consumer<? super T> action) {
        if (value != null) action.accept(value);
    }

    public Optional<T> filter(Predicate<? super T> test) {
        return value == null || test.test(value) ? this : Optional.<T>empty();
    }

    public <U> Optional<U> map(Function<? super T, ? extends U> change) {
        return value == null ? Optional.<U>empty() : Optional.<U>ofNullable(change.apply(value));
    }

    @SuppressWarnings("unchecked")
    public <U> Optional<U> flatMap(Function<? super T, ? extends Optional<? extends U>> change) {
        return value == null ? Optional.<U>empty() : (Optional<U>) change.apply(value);
    }
    public void ifPresentOrElse(Consumer<? super T> action, Runnable other) {
        if (value != null) action.accept(value);
        else other.run();
    }

    @SuppressWarnings("unchecked") public Optional<T> or(Supplier<? extends Optional<? extends T>> other) { return value != null ? this : Objects.requireNonNull((Optional<T>) other.get()); }
    public java.util.stream.Stream<T> stream() { return value == null ? java.util.stream.Stream.<T>empty() : java.util.stream.Stream.of(value); }
}
