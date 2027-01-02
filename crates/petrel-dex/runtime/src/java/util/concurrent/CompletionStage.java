// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

public interface CompletionStage<T> {
    <U> CompletionStage<U> thenApply(Function<? super T, ? extends U> f);
    <U> CompletionStage<U> thenApplyAsync(Function<? super T, ? extends U> f);
    <U> CompletionStage<U> thenApplyAsync(Function<? super T, ? extends U> f, Executor on);
    CompletionStage<Void> thenAccept(Consumer<? super T> f);
    CompletionStage<Void> thenAcceptAsync(Consumer<? super T> f);
    CompletionStage<Void> thenAcceptAsync(Consumer<? super T> f, Executor on);
    CompletionStage<Void> thenRun(Runnable f);
    CompletionStage<Void> thenRunAsync(Runnable f);
    CompletionStage<Void> thenRunAsync(Runnable f, Executor on);
    <U, V> CompletionStage<V> thenCombine(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f);
    <U, V> CompletionStage<V> thenCombineAsync(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f);
    <U, V> CompletionStage<V> thenCombineAsync(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f, Executor on);
    <U> CompletionStage<Void> thenAcceptBoth(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f);
    <U> CompletionStage<Void> thenAcceptBothAsync(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f);
    <U> CompletionStage<Void> thenAcceptBothAsync(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f, Executor on);
    CompletionStage<Void> runAfterBoth(CompletionStage<?> other, Runnable f);
    CompletionStage<Void> runAfterBothAsync(CompletionStage<?> other, Runnable f);
    CompletionStage<Void> runAfterBothAsync(CompletionStage<?> other, Runnable f, Executor on);
    <U> CompletionStage<U> applyToEither(CompletionStage<? extends T> other, Function<? super T, U> f);
    <U> CompletionStage<U> applyToEitherAsync(CompletionStage<? extends T> other, Function<? super T, U> f);
    <U> CompletionStage<U> applyToEitherAsync(CompletionStage<? extends T> other, Function<? super T, U> f, Executor on);
    CompletionStage<Void> acceptEither(CompletionStage<? extends T> other, Consumer<? super T> f);
    CompletionStage<Void> acceptEitherAsync(CompletionStage<? extends T> other, Consumer<? super T> f);
    CompletionStage<Void> acceptEitherAsync(CompletionStage<? extends T> other, Consumer<? super T> f, Executor on);
    CompletionStage<Void> runAfterEither(CompletionStage<?> other, Runnable f);
    CompletionStage<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable f);
    CompletionStage<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable f, Executor on);
    <U> CompletionStage<U> thenCompose(Function<? super T, ? extends CompletionStage<U>> f);
    <U> CompletionStage<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> f);
    <U> CompletionStage<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> f, Executor on);
    <U> CompletionStage<U> handle(BiFunction<? super T, Throwable, ? extends U> f);
    <U> CompletionStage<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> f);
    <U> CompletionStage<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> f, Executor on);
    CompletionStage<T> whenComplete(BiConsumer<? super T, ? super Throwable> f);
    CompletionStage<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> f);
    CompletionStage<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> f, Executor on);
    CompletionStage<T> exceptionally(Function<Throwable, ? extends T> f);
    default CompletionStage<T> exceptionallyAsync(Function<Throwable, ? extends T> f) { return toCompletableFuture().exceptionallyAsync(f); }
    default CompletionStage<T> exceptionallyAsync(Function<Throwable, ? extends T> f, Executor on) { return toCompletableFuture().exceptionallyAsync(f, on); }
    default CompletionStage<T> exceptionallyCompose(Function<Throwable, ? extends CompletionStage<T>> f) { return toCompletableFuture().exceptionallyCompose(f); }
    default CompletionStage<T> exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> f) { return toCompletableFuture().exceptionallyComposeAsync(f); }
    default CompletionStage<T> exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> f, Executor on) { return toCompletableFuture().exceptionallyComposeAsync(f, on); }
    CompletableFuture<T> toCompletableFuture();
}
