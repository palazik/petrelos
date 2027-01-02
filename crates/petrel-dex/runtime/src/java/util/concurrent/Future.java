// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface Future<V> {
    enum State { RUNNING, SUCCESS, FAILED, CANCELLED }

    boolean cancel(boolean interrupt);
    boolean isCancelled();
    boolean isDone();
    V get() throws InterruptedException, ExecutionException;
    V get(long time, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException;

    default V resultNow() {
        if (!isDone()) throw new IllegalStateException("Task has not completed");
        if (isCancelled()) throw new IllegalStateException("Task was cancelled");
        for (boolean hurt = false;;) {
            try {
                V out = get();
                if (hurt) Thread.currentThread().interrupt();
                return out;
            } catch (InterruptedException e) {
                hurt = true;
            } catch (ExecutionException e) {
                throw new IllegalStateException("Task completed with exception");
            }
        }
    }

    default Throwable exceptionNow() {
        if (!isDone()) throw new IllegalStateException("Task has not completed");
        if (isCancelled()) throw new IllegalStateException("Task was cancelled");
        for (boolean hurt = false;;) {
            try {
                get();
                if (hurt) Thread.currentThread().interrupt();
                throw new IllegalStateException("Task completed with a result");
            } catch (InterruptedException e) {
                hurt = true;
            } catch (ExecutionException e) {
                if (hurt) Thread.currentThread().interrupt();
                return e.getCause();
            }
        }
    }

    default State state() {
        if (!isDone()) return State.RUNNING;
        if (isCancelled()) return State.CANCELLED;
        for (boolean hurt = false;;) {
            try {
                get();
                if (hurt) Thread.currentThread().interrupt();
                return State.SUCCESS;
            } catch (InterruptedException e) {
                hurt = true;
            } catch (ExecutionException e) {
                if (hurt) Thread.currentThread().interrupt();
                return State.FAILED;
            }
        }
    }
}
