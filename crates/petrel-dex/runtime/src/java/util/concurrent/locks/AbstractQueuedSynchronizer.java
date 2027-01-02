// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/** A number, and the threads that wait until it allows them to go on, in the order in which they came. */
public abstract class AbstractQueuedSynchronizer extends AbstractOwnableSynchronizer implements java.io.Serializable {
    private static final class Waiter {
        final Thread thread = Thread.currentThread();
        final boolean shared;
        /** For one that waits for a condition: whether it was told to go on. */
        boolean called;
        Waiter(boolean shared) { this.shared = shared; }
    }

    private volatile int state;
    private final ArrayList<Waiter> line = new ArrayList<>(2);
    private boolean crowded;

    protected AbstractQueuedSynchronizer() {}

    protected final int getState() { return state; }
    protected final void setState(int now) { state = now; }

    protected final boolean compareAndSetState(int from, int to) {
        synchronized (line) {
            if (state != from) return false;
            state = to;
            return true;
        }
    }

    protected boolean tryAcquire(int arg) { throw new UnsupportedOperationException(); }
    protected boolean tryRelease(int arg) { throw new UnsupportedOperationException(); }
    protected int tryAcquireShared(int arg) { throw new UnsupportedOperationException(); }
    protected boolean tryReleaseShared(int arg) { throw new UnsupportedOperationException(); }
    protected boolean isHeldExclusively() { throw new UnsupportedOperationException(); }

    private boolean get(int arg, boolean shared) {
        if (!shared) return tryAcquire(arg);
        int left = tryAcquireShared(arg);
        return left >= 0;
    }

    private void wake() {
        Waiter first;
        synchronized (line) { first = line.isEmpty() ? null : line.get(0); }
        if (first != null) LockSupport.unpark(first.thread);
    }

    /** Waits until `end`, or for ever if that is 0. True if it got what it wants. */
    private boolean queue(int arg, boolean shared, boolean stops, long end) throws InterruptedException {
        Waiter me = new Waiter(shared);
        synchronized (line) {
            line.add(me);
            crowded = true;
        }
        boolean done = false, hurt = false;
        try {
            while (true) {
                boolean first;
                synchronized (line) { first = line.get(0) == me; }
                if (first && get(arg, shared)) {
                    done = true;
                    return true;
                }
                if (end == 0) {
                    LockSupport.park(this);
                } else {
                    long left = end - System.nanoTime();
                    if (left <= 0) return false;
                    LockSupport.parkNanos(this, left);
                }
                if (Thread.interrupted()) {
                    hurt = true;
                    if (stops) throw new InterruptedException();
                }
            }
        } finally {
            Waiter next;
            synchronized (line) {
                line.remove(me);
                next = line.isEmpty() ? null : line.get(0);
            }
            // After one that shares, the next may go as well. And nobody waits for one that gave up.
            if (next != null && (!done || shared)) LockSupport.unpark(next.thread);
            if (hurt && !stops) Thread.currentThread().interrupt();
        }
    }

    private void patient(int arg, boolean shared) {
        try {
            queue(arg, shared, false, 0);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private static long end(long nanos) {
        long end = System.nanoTime() + nanos;
        return end == 0 ? 1 : end;
    }

    public final void acquire(int arg) { if (!tryAcquire(arg)) patient(arg, false); }

    public final void acquireInterruptibly(int arg) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        if (!tryAcquire(arg)) queue(arg, false, true, 0);
    }

    public final boolean tryAcquireNanos(int arg, long nanos) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        return tryAcquire(arg) || nanos > 0 && queue(arg, false, true, end(nanos));
    }

    public final boolean release(int arg) {
        if (!tryRelease(arg)) return false;
        wake();
        return true;
    }

    public final void acquireShared(int arg) { if (tryAcquireShared(arg) < 0) patient(arg, true); }

    public final void acquireSharedInterruptibly(int arg) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        if (tryAcquireShared(arg) < 0) queue(arg, true, true, 0);
    }

    public final boolean tryAcquireSharedNanos(int arg, long nanos) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        return tryAcquireShared(arg) >= 0 || nanos > 0 && queue(arg, true, true, end(nanos));
    }

    public final boolean releaseShared(int arg) {
        if (!tryReleaseShared(arg)) return false;
        wake();
        return true;
    }

    public final boolean hasQueuedThreads() { return getQueueLength() > 0; }
    public final boolean hasContended() { return crowded; }
    public final int getQueueLength() { synchronized (line) { return line.size(); } }
    public final Thread getFirstQueuedThread() { synchronized (line) { return line.isEmpty() ? null : line.get(0).thread; } }

    /** Whether the one that waits longest will not share. */
    final boolean petrelAloneFirst() { synchronized (line) { return !line.isEmpty() && !line.get(0).shared; } }

    public final boolean isQueued(Thread thread) {
        if (thread == null) throw new NullPointerException();
        return getQueuedThreads().contains(thread);
    }

    public final boolean hasQueuedPredecessors() {
        Thread first = getFirstQueuedThread();
        return first != null && first != Thread.currentThread();
    }

    private Collection<Thread> threads(boolean alone, boolean shared) {
        ArrayList<Thread> out = new ArrayList<>();
        synchronized (line) { for (Waiter one : line) if (one.shared ? shared : alone) out.add(0, one.thread); }
        return out;
    }

    public final Collection<Thread> getQueuedThreads() { return threads(true, true); }
    public final Collection<Thread> getExclusiveQueuedThreads() { return threads(true, false); }
    public final Collection<Thread> getSharedQueuedThreads() { return threads(false, true); }
    public String toString() { return super.toString() + "[State = " + getState() + ", " + (hasQueuedThreads() ? "non" : "") + "empty queue]"; }

    public final boolean owns(ConditionObject condition) { return condition.owner() == this; }
    private ConditionObject mine(ConditionObject condition) { if (!owns(condition)) throw new IllegalArgumentException("Not owner"); return condition; }
    public final boolean hasWaiters(ConditionObject condition) { return mine(condition).hasWaiters(); }
    public final int getWaitQueueLength(ConditionObject condition) { return mine(condition).getWaitQueueLength(); }
    public final Collection<Thread> getWaitingThreads(ConditionObject condition) { return mine(condition).getWaitingThreads(); }

    public class ConditionObject implements Condition, java.io.Serializable {
        private final ArrayList<Waiter> waiting = new ArrayList<>(2);

        public ConditionObject() {}
        AbstractQueuedSynchronizer owner() { return AbstractQueuedSynchronizer.this; }

        private void held() { if (!isHeldExclusively()) throw new IllegalMonitorStateException(); }

        public final void signal() {
            held();
            Waiter first = null;
            synchronized (waiting) {
                if (!waiting.isEmpty()) {
                    first = waiting.remove(0);
                    first.called = true;
                }
            }
            if (first != null) LockSupport.unpark(first.thread);
        }

        public final void signalAll() {
            held();
            ArrayList<Waiter> all;
            synchronized (waiting) {
                all = new ArrayList<>(waiting);
                waiting.clear();
                for (Waiter one : all) one.called = true;
            }
            for (Waiter one : all) LockSupport.unpark(one.thread);
        }

        /** What is left of the time, or the end of it. */
        private long pause(boolean stops, long end) throws InterruptedException {
            if (stops && Thread.interrupted()) throw new InterruptedException();
            held();
            Waiter me = new Waiter(false);
            synchronized (waiting) { waiting.add(me); }
            int saved = getState();
            if (!release(saved)) {
                synchronized (waiting) { waiting.remove(me); }
                throw new IllegalMonitorStateException();
            }
            boolean hurt = false, late = false, before = false;
            while (!me.called) {
                long left = end == 0 ? 1 : end - System.nanoTime();
                if (left <= 0) {
                    synchronized (waiting) { late = waiting.remove(me); }
                    if (late) break;
                    continue;
                }
                if (end == 0) LockSupport.park(this);
                else LockSupport.parkNanos(this, left);
                if (Thread.interrupted()) {
                    hurt = true;
                    if (stops) {
                        synchronized (waiting) { before = waiting.remove(me); }
                        break;
                    }
                }
            }
            acquire(saved);
            if (before) throw new InterruptedException();
            if (hurt) Thread.currentThread().interrupt();
            return late ? Math.min(0, end - System.nanoTime()) : end == 0 ? 1 : Math.max(1, end - System.nanoTime());
        }

        public final void await() throws InterruptedException { pause(true, 0); }

        public final void awaitUninterruptibly() {
            try {
                pause(false, 0);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }

        public final long awaitNanos(long nanos) throws InterruptedException { return pause(true, end(nanos)); }
        public final boolean await(long time, TimeUnit unit) throws InterruptedException { return pause(true, end(unit.toNanos(time))) > 0; }
        public final boolean awaitUntil(Date when) throws InterruptedException { return pause(true, end((when.getTime() - System.currentTimeMillis()) * 1000000)) > 0; }
        protected final boolean hasWaiters() { return getWaitQueueLength() > 0; }

        protected final int getWaitQueueLength() {
            held();
            synchronized (waiting) { return waiting.size(); }
        }

        protected final Collection<Thread> getWaitingThreads() {
            held();
            ArrayList<Thread> out = new ArrayList<>();
            synchronized (waiting) { for (Waiter one : waiting) out.add(one.thread); }
            return out;
        }
    }
}
