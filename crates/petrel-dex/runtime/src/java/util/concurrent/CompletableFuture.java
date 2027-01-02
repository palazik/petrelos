// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class CompletableFuture<T> implements Future<T>, CompletionStage<T> {
    public interface AsynchronousCompletionTask {}

    private interface Act { void run() throws Throwable; }

    private static final class Task implements Runnable, AsynchronousCompletionTask {
        private final Runnable run;
        Task(Runnable run) { this.run = run; }
        public void run() { run.run(); }
    }

    private static final Executor HERE = Runnable::run;
    private volatile boolean done;
    private T value;
    private Throwable error;
    private ArrayList<Runnable> after;

    public CompletableFuture() {}

    private static Executor pool() { return ForkJoinPool.commonPool(); }

    private boolean end(T now, Throwable why) {
        ArrayList<Runnable> todo;
        synchronized (this) {
            if (done) return false;
            value = now;
            error = why;
            done = true;
            todo = after;
            after = null;
            notifyAll();
        }
        // The newest first, as Java does it.
        if (todo != null) for (int i = todo.size() - 1; i >= 0; i--) todo.get(i).run();
        return true;
    }

    private void then(Runnable act) {
        synchronized (this) {
            if (!done) {
                if (after == null) after = new ArrayList<>(2);
                after.add(act);
                return;
            }
        }
        act.run();
    }

    private static Throwable wrapped(Throwable e) { return e instanceof CompletionException ? e : new CompletionException(e); }

    /** Runs `act` on `on`; what it throws is how `out` ends. */
    private static void start(CompletableFuture<?> out, Executor on, Act act) {
        Runnable run = () -> {
            try {
                if (!out.done) act.run();
            } catch (Throwable e) {
                out.end(null, wrapped(e));
            }
        };
        if (on == HERE) {
            run.run();
            return;
        }
        try {
            on.execute(new Task(run));
        } catch (Throwable e) {
            out.end(null, wrapped(e));
        }
    }

    /** What comes after this one went well. */
    private <U> CompletableFuture<U> well(Executor on, Function<CompletableFuture<U>, Act> act) {
        if (on == null) throw new NullPointerException();
        CompletableFuture<U> out = newIncompleteFuture();
        then(() -> {
            if (error != null) out.end(null, wrapped(error));
            else start(out, on, act.apply(out));
        });
        return out;
    }

    private <U> CompletableFuture<U> always(Executor on, Function<CompletableFuture<U>, Act> act) {
        if (on == null) throw new NullPointerException();
        CompletableFuture<U> out = newIncompleteFuture();
        then(() -> start(out, on, act.apply(out)));
        return out;
    }

    private static <F> F need(F f) {
        if (f == null) throw new NullPointerException();
        return f;
    }

    public static <U> CompletableFuture<U> supplyAsync(Supplier<U> f) { return supplyAsync(f, pool()); }

    public static <U> CompletableFuture<U> supplyAsync(Supplier<U> f, Executor on) {
        need(f);
        CompletableFuture<U> out = new CompletableFuture<>();
        start(out, need(on), () -> out.end(f.get(), null));
        return out;
    }

    public static CompletableFuture<Void> runAsync(Runnable f) { return runAsync(f, pool()); }

    public static CompletableFuture<Void> runAsync(Runnable f, Executor on) {
        need(f);
        return supplyAsync(() -> {
            f.run();
            return null;
        }, on);
    }

    public static <U> CompletableFuture<U> completedFuture(U value) {
        CompletableFuture<U> out = new CompletableFuture<>();
        out.end(value, null);
        return out;
    }

    public static <U> CompletableFuture<U> failedFuture(Throwable e) {
        CompletableFuture<U> out = new CompletableFuture<>();
        out.end(null, need(e));
        return out;
    }

    public static <U> CompletionStage<U> completedStage(U value) { return completedFuture(value); }
    public static <U> CompletionStage<U> failedStage(Throwable e) { return failedFuture(e); }

    public static CompletableFuture<Void> allOf(CompletableFuture<?>... all) {
        CompletableFuture<Void> out = new CompletableFuture<>();
        if (all.length == 0) out.end(null, null);
        int[] left = {all.length};
        Throwable[] why = {null};
        for (CompletableFuture<?> one : all) {
            one.then(() -> {
                boolean last;
                synchronized (left) {
                    if (one.error != null && why[0] == null) why[0] = wrapped(one.error);
                    last = --left[0] == 0;
                }
                if (last) out.end(null, why[0]);
            });
        }
        return out;
    }

    public static CompletableFuture<Object> anyOf(CompletableFuture<?>... all) {
        CompletableFuture<Object> out = new CompletableFuture<>();
        for (CompletableFuture<?> one : all) one.then(() -> out.end(one.value, one.error == null ? null : wrapped(one.error)));
        return out;
    }

    public static Executor delayedExecutor(long time, TimeUnit unit) { return delayedExecutor(time, unit, pool()); }

    public static Executor delayedExecutor(long time, TimeUnit unit, Executor on) {
        need(unit);
        need(on);
        return task -> later(time, unit, () -> on.execute(task));
    }

    private static ScheduledExecutorService clock;

    private static ScheduledFuture<?> later(long time, TimeUnit unit, Runnable task) {
        synchronized (CompletableFuture.class) {
            if (clock == null) {
                clock = Executors.newScheduledThreadPool(1, run -> {
                    Thread thread = new Thread(run, "CompletableFutureDelayScheduler");
                    thread.setDaemon(true);
                    return thread;
                });
            }
        }
        return clock.schedule(task, time, unit);
    }

    public boolean isDone() { return done; }
    public boolean isCancelled() { return error instanceof CancellationException; }
    public boolean isCompletedExceptionally() { return done && error != null; }
    public boolean complete(T value) { return end(value, null); }
    public boolean completeExceptionally(Throwable e) { return end(null, need(e)); }
    public boolean cancel(boolean hard) { return end(null, new CancellationException()) || isCancelled(); }

    public void obtrudeValue(T now) {
        if (end(now, null)) return;
        value = now;
        error = null;
    }

    public void obtrudeException(Throwable e) {
        if (end(null, need(e))) return;
        value = null;
        error = e;
    }

    public synchronized int getNumberOfDependents() { return after == null ? 0 : after.size(); }

    private synchronized boolean await(long end, boolean stops) throws InterruptedException {
        if (stops && Thread.interrupted()) throw new InterruptedException();
        boolean hurt = false;
        while (!done) {
            long rest = end == 0 ? 0 : end - System.nanoTime();
            if (end != 0 && rest <= 0) return false;
            try {
                wait(rest / 1000000, (int) (rest % 1000000));
            } catch (InterruptedException e) {
                if (stops) throw e;
                hurt = true;
            }
        }
        if (hurt) Thread.currentThread().interrupt();
        return true;
    }

    private T answer() throws ExecutionException {
        if (error == null) return value;
        if (error instanceof CancellationException) throw (CancellationException) error;
        throw new ExecutionException(error instanceof CompletionException && error.getCause() != null ? error.getCause() : error);
    }

    public T get() throws InterruptedException, ExecutionException {
        await(0, true);
        return answer();
    }

    public T get(long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        long end = System.nanoTime() + unit.toNanos(time);
        if (!await(end == 0 ? 1 : end, true)) throw new TimeoutException();
        return answer();
    }

    private T plain() {
        if (error == null) return value;
        if (error instanceof CancellationException) throw (CancellationException) error;
        throw (CompletionException) wrapped(error);
    }

    public T join() {
        try {
            await(0, false);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        return plain();
    }

    public T getNow(T instead) { return done ? plain() : instead; }

    public T resultNow() {
        if (!done) throw new IllegalStateException("Task has not completed");
        if (error != null) throw new IllegalStateException(isCancelled() ? "Task was cancelled" : "Task completed with exception");
        return value;
    }

    public Throwable exceptionNow() {
        if (!done) throw new IllegalStateException("Task has not completed");
        if (error == null) throw new IllegalStateException("Task completed with a result");
        if (isCancelled()) throw new IllegalStateException("Task was cancelled");
        return error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
    }

    public State state() { return !done ? State.RUNNING : isCancelled() ? State.CANCELLED : error != null ? State.FAILED : State.SUCCESS; }
    public <U> CompletableFuture<U> newIncompleteFuture() { return new CompletableFuture<>(); }
    public Executor defaultExecutor() { return pool(); }
    public CompletableFuture<T> toCompletableFuture() { return this; }
    public CompletableFuture<T> copy() { return thenApply(x -> x); }
    public CompletionStage<T> minimalCompletionStage() { return copy(); }

    public CompletableFuture<T> completeAsync(Supplier<? extends T> f) { return completeAsync(f, defaultExecutor()); }

    public CompletableFuture<T> completeAsync(Supplier<? extends T> f, Executor on) {
        need(f);
        start(this, need(on), () -> end(f.get(), null));
        return this;
    }

    public CompletableFuture<T> orTimeout(long time, TimeUnit unit) {
        need(unit);
        if (!done) {
            ScheduledFuture<?> bell = later(time, unit, () -> end(null, new TimeoutException()));
            then(() -> bell.cancel(false));
        }
        return this;
    }

    public CompletableFuture<T> completeOnTimeout(T now, long time, TimeUnit unit) {
        need(unit);
        if (!done) {
            ScheduledFuture<?> bell = later(time, unit, () -> end(now, null));
            then(() -> bell.cancel(false));
        }
        return this;
    }

    public <U> CompletableFuture<U> thenApply(Function<? super T, ? extends U> f) { return thenApplyAsync(f, HERE); }
    public <U> CompletableFuture<U> thenApplyAsync(Function<? super T, ? extends U> f) { return thenApplyAsync(f, defaultExecutor()); }
    public <U> CompletableFuture<U> thenApplyAsync(Function<? super T, ? extends U> f, Executor on) { need(f); return this.<U>well(on, out -> () -> out.end(f.apply(value), null)); }
    public CompletableFuture<Void> thenAccept(Consumer<? super T> f) { return thenAcceptAsync(f, HERE); }
    public CompletableFuture<Void> thenAcceptAsync(Consumer<? super T> f) { return thenAcceptAsync(f, defaultExecutor()); }
    public CompletableFuture<Void> thenAcceptAsync(Consumer<? super T> f, Executor on) { need(f); return this.<Void>well(on, out -> () -> { f.accept(value); out.end(null, null); }); }
    public CompletableFuture<Void> thenRun(Runnable f) { return thenRunAsync(f, HERE); }
    public CompletableFuture<Void> thenRunAsync(Runnable f) { return thenRunAsync(f, defaultExecutor()); }
    public CompletableFuture<Void> thenRunAsync(Runnable f, Executor on) { need(f); return this.<Void>well(on, out -> () -> { f.run(); out.end(null, null); }); }

    /** What comes after both went well. */
    private <U, V> CompletableFuture<V> both(CompletionStage<? extends U> stage, Executor on, BiFunction<? super T, ? super U, ? extends V> f) {
        if (on == null) throw new NullPointerException();
        CompletableFuture<? extends U> other = stage.toCompletableFuture();
        CompletableFuture<V> out = newIncompleteFuture();
        int[] left = {2};
        Runnable one = () -> {
            synchronized (left) { if (--left[0] > 0) return; }
            Throwable why = error != null ? error : other.error;
            if (why != null) out.end(null, wrapped(why));
            else start(out, on, () -> out.end(f.apply(value, other.value), null));
        };
        then(one);
        other.then(one);
        return out;
    }

    public <U, V> CompletableFuture<V> thenCombine(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f) { return both(other, HERE, need(f)); }
    public <U, V> CompletableFuture<V> thenCombineAsync(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f) { return both(other, defaultExecutor(), need(f)); }
    public <U, V> CompletableFuture<V> thenCombineAsync(CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> f, Executor on) { return both(other, on, need(f)); }
    public <U> CompletableFuture<Void> thenAcceptBoth(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f) { return thenAcceptBothAsync(other, f, HERE); }
    public <U> CompletableFuture<Void> thenAcceptBothAsync(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f) { return thenAcceptBothAsync(other, f, defaultExecutor()); }
    public <U> CompletableFuture<Void> thenAcceptBothAsync(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> f, Executor on) { need(f); return this.<U, Void>both(other, on, (a, b) -> { f.accept(a, b); return null; }); }
    public CompletableFuture<Void> runAfterBoth(CompletionStage<?> other, Runnable f) { return runAfterBothAsync(other, f, HERE); }
    public CompletableFuture<Void> runAfterBothAsync(CompletionStage<?> other, Runnable f) { return runAfterBothAsync(other, f, defaultExecutor()); }
    public CompletableFuture<Void> runAfterBothAsync(CompletionStage<?> other, Runnable f, Executor on) { need(f); return this.<Object, Void>both(other, on, (a, b) -> { f.run(); return null; }); }

    /** What comes after the first of two. */
    private <X, V> CompletableFuture<V> either(CompletableFuture<? extends X> other, Executor on, Function<? super X, ? extends V> f) {
        if (on == null) throw new NullPointerException();
        CompletableFuture<V> out = newIncompleteFuture();
        boolean[] gone = {false};
        @SuppressWarnings("unchecked") CompletableFuture<? extends X>[] two = new CompletableFuture[] {this, other};
        for (CompletableFuture<? extends X> one : two) {
            one.then(() -> {
                synchronized (gone) {
                    if (gone[0]) return;
                    gone[0] = true;
                }
                if (one.error != null) out.end(null, wrapped(one.error));
                else start(out, on, () -> out.end(f.apply(one.value), null));
            });
        }
        return out;
    }

    public <U> CompletableFuture<U> applyToEither(CompletionStage<? extends T> other, Function<? super T, U> f) { return applyToEitherAsync(other, f, HERE); }
    public <U> CompletableFuture<U> applyToEitherAsync(CompletionStage<? extends T> other, Function<? super T, U> f) { return applyToEitherAsync(other, f, defaultExecutor()); }
    public <U> CompletableFuture<U> applyToEitherAsync(CompletionStage<? extends T> other, Function<? super T, U> f, Executor on) { return this.<T, U>either(other.toCompletableFuture(), on, need(f)); }
    public CompletableFuture<Void> acceptEither(CompletionStage<? extends T> other, Consumer<? super T> f) { return acceptEitherAsync(other, f, HERE); }
    public CompletableFuture<Void> acceptEitherAsync(CompletionStage<? extends T> other, Consumer<? super T> f) { return acceptEitherAsync(other, f, defaultExecutor()); }
    public CompletableFuture<Void> acceptEitherAsync(CompletionStage<? extends T> other, Consumer<? super T> f, Executor on) { need(f); return this.<T, Void>either(other.toCompletableFuture(), on, x -> { f.accept(x); return null; }); }
    public CompletableFuture<Void> runAfterEither(CompletionStage<?> other, Runnable f) { return runAfterEitherAsync(other, f, HERE); }
    public CompletableFuture<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable f) { return runAfterEitherAsync(other, f, defaultExecutor()); }
    public CompletableFuture<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable f, Executor on) { need(f); return this.<Object, Void>either(other.toCompletableFuture(), on, x -> { f.run(); return null; }); }

    private static <U> void follow(CompletableFuture<U> out, CompletionStage<U> stage) {
        CompletableFuture<U> next = stage.toCompletableFuture();
        next.then(() -> out.end(next.value, next.error == null ? null : wrapped(next.error)));
    }

    public <U> CompletableFuture<U> thenCompose(Function<? super T, ? extends CompletionStage<U>> f) { return thenComposeAsync(f, HERE); }
    public <U> CompletableFuture<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> f) { return thenComposeAsync(f, defaultExecutor()); }
    public <U> CompletableFuture<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> f, Executor on) { need(f); return this.<U>well(on, out -> () -> follow(out, f.apply(value))); }
    public <U> CompletableFuture<U> handle(BiFunction<? super T, Throwable, ? extends U> f) { return handleAsync(f, HERE); }
    public <U> CompletableFuture<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> f) { return handleAsync(f, defaultExecutor()); }
    public <U> CompletableFuture<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> f, Executor on) { need(f); return this.<U>always(on, out -> () -> out.end(f.apply(value, error), null)); }
    public CompletableFuture<T> whenComplete(BiConsumer<? super T, ? super Throwable> f) { return whenCompleteAsync(f, HERE); }
    public CompletableFuture<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> f) { return whenCompleteAsync(f, defaultExecutor()); }

    public CompletableFuture<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> f, Executor on) {
        need(f);
        return this.<T>always(on, out -> () -> {
            Throwable why = error;
            try {
                f.accept(value, error);
            } catch (Throwable e) {
                if (why == null) why = e;
                else if (why != e) why.addSuppressed(e);
            }
            out.end(why == null ? value : null, why == null ? null : wrapped(why));
        });
    }

    private CompletableFuture<T> broken(Executor on, Function<CompletableFuture<T>, Act> act) {
        if (on == null) throw new NullPointerException();
        CompletableFuture<T> out = newIncompleteFuture();
        then(() -> {
            if (error == null) out.end(value, null);
            else start(out, on, act.apply(out));
        });
        return out;
    }

    public CompletableFuture<T> exceptionally(Function<Throwable, ? extends T> f) { return exceptionallyAsync(f, HERE); }
    public CompletableFuture<T> exceptionallyAsync(Function<Throwable, ? extends T> f) { return exceptionallyAsync(f, defaultExecutor()); }
    public CompletableFuture<T> exceptionallyAsync(Function<Throwable, ? extends T> f, Executor on) { need(f); return broken(on, out -> () -> out.end(f.apply(error), null)); }
    public CompletableFuture<T> exceptionallyCompose(Function<Throwable, ? extends CompletionStage<T>> f) { return exceptionallyComposeAsync(f, HERE); }
    public CompletableFuture<T> exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> f) { return exceptionallyComposeAsync(f, defaultExecutor()); }
    public CompletableFuture<T> exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> f, Executor on) { need(f); return broken(on, out -> () -> follow(out, f.apply(error))); }

    public String toString() {
        String how = !done ? getNumberOfDependents() == 0 ? "[Not completed]" : "[Not completed, " + getNumberOfDependents() + " dependents]" : error != null ? "[Completed exceptionally: " + error + "]" : "[Completed normally]";
        return super.toString() + how;
    }
}
