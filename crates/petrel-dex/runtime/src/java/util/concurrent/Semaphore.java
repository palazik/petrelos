// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.Collection;
import java.util.concurrent.locks.AbstractQueuedSynchronizer;

public class Semaphore implements java.io.Serializable {
    private static final class Permits extends AbstractQueuedSynchronizer {
        private final boolean fair;

        Permits(int count, boolean fair) {
            setState(count);
            this.fair = fair;
        }

        int count() { return getState(); }
        void change(int now) { setState(now); }

        protected int tryAcquireShared(int count) { return fair && hasQueuedPredecessors() ? -1 : take(count); }

        synchronized int take(int count) {
            int left = getState() - count;
            if (left >= 0) setState(left);
            return left;
        }

        protected synchronized boolean tryReleaseShared(int count) {
            int now = getState() + count;
            if (now < getState()) throw new Error("Maximum permit count exceeded");
            setState(now);
            return true;
        }

        synchronized int drain() {
            int all = getState();
            setState(0);
            return all;
        }

        synchronized void less(int count) { setState(getState() - count); }
        Collection<Thread> threads() { return getQueuedThreads(); }
    }

    private final Permits permits;

    public Semaphore(int permits) { this(permits, false); }
    public Semaphore(int permits, boolean fair) { this.permits = new Permits(permits, fair); }

    private static int some(int count) {
        if (count < 0) throw new IllegalArgumentException();
        return count;
    }

    public void acquire() throws InterruptedException { permits.acquireSharedInterruptibly(1); }
    public void acquire(int count) throws InterruptedException { permits.acquireSharedInterruptibly(some(count)); }
    public void acquireUninterruptibly() { permits.acquireShared(1); }
    public void acquireUninterruptibly(int count) { permits.acquireShared(some(count)); }
    public boolean tryAcquire() { return permits.take(1) >= 0; }
    public boolean tryAcquire(int count) { return permits.take(some(count)) >= 0; }
    public boolean tryAcquire(long time, TimeUnit unit) throws InterruptedException { return permits.tryAcquireSharedNanos(1, unit.toNanos(time)); }
    public boolean tryAcquire(int count, long time, TimeUnit unit) throws InterruptedException { return permits.tryAcquireSharedNanos(some(count), unit.toNanos(time)); }
    public void release() { permits.releaseShared(1); }
    public void release(int count) { permits.releaseShared(some(count)); }
    public int availablePermits() { return permits.count(); }
    public int drainPermits() { return permits.drain(); }
    protected void reducePermits(int count) { permits.less(some(count)); }
    public boolean isFair() { return permits.fair; }
    public final boolean hasQueuedThreads() { return permits.hasQueuedThreads(); }
    public final int getQueueLength() { return permits.getQueueLength(); }
    protected Collection<Thread> getQueuedThreads() { return permits.threads(); }
    public String toString() { return super.toString() + "[Permits = " + permits.count() + "]"; }
}
