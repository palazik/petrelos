// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

/** A task that is over when as many others said so as it waits for. */
public abstract class CountedCompleter<T> extends ForkJoinTask<T> {
    private final CountedCompleter<?> above;
    private int pending;

    protected CountedCompleter() { this(null, 0); }
    protected CountedCompleter(CountedCompleter<?> above) { this(above, 0); }

    protected CountedCompleter(CountedCompleter<?> above, int pending) {
        this.above = above;
        this.pending = pending;
    }

    public abstract void compute();
    public void onCompletion(CountedCompleter<?> caller) {}
    public boolean onExceptionalCompletion(Throwable e, CountedCompleter<?> caller) { return true; }
    public final CountedCompleter<?> getCompleter() { return above; }
    public final synchronized int getPendingCount() { return pending; }
    public final synchronized void setPendingCount(int count) { pending = count; }
    public final synchronized void addToPendingCount(int count) { pending += count; }

    public final synchronized boolean compareAndSetPendingCount(int from, int to) {
        if (pending != from) return false;
        pending = to;
        return true;
    }

    public final synchronized int decrementPendingCountUnlessZero() { return pending == 0 ? 0 : pending--; }
    public final CountedCompleter<?> getRoot() { return above == null ? this : above.getRoot(); }

    public final void tryComplete() {
        CountedCompleter<?> at = this, from = this;
        while (at.decrementPendingCountUnlessZero() == 0) {
            at.onCompletion(from);
            from = at;
            at = at.above;
            if (at == null) {
                from.quietlyComplete();
                return;
            }
        }
    }

    public final void propagateCompletion() {
        CountedCompleter<?> at = this, from = this;
        while (at.decrementPendingCountUnlessZero() == 0) {
            from = at;
            at = at.above;
            if (at == null) {
                from.quietlyComplete();
                return;
            }
        }
    }

    public void complete(T value) {
        setRawResult(value);
        onCompletion(this);
        quietlyComplete();
        if (above != null) above.tryComplete();
    }

    public final CountedCompleter<?> firstComplete() { return decrementPendingCountUnlessZero() == 0 ? this : null; }

    public final CountedCompleter<?> nextComplete() {
        if (above != null) return above.firstComplete();
        quietlyComplete();
        return null;
    }

    public final void quietlyCompleteRoot() { getRoot().quietlyComplete(); }
    public final void helpComplete(int most) {}

    void petrelBroken(Throwable e) {
        CountedCompleter<?> at = this, from = this;
        while (at.onExceptionalCompletion(e, from) && at.above != null) {
            from = at;
            at = at.above;
            at.completeExceptionally(e);
        }
    }

    protected final boolean exec() { compute(); return false; }
    public T getRawResult() { return null; }
    protected void setRawResult(T value) {}
}
