// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.Collection;
import java.util.concurrent.TimeUnit;

public class ReentrantLock implements Lock, java.io.Serializable {
    private static final class Held extends AbstractQueuedSynchronizer {
        private final boolean fair;
        Held(boolean fair) { this.fair = fair; }

        protected boolean tryAcquire(int count) { return take(count, fair); }

        boolean take(int count, boolean fair) {
            Thread me = Thread.currentThread();
            int now = getState();
            if (now == 0) {
                if (fair && hasQueuedPredecessors() || !compareAndSetState(0, count)) return false;
                setExclusiveOwnerThread(me);
                return true;
            }
            if (getExclusiveOwnerThread() != me) return false;
            if (now + count < 0) throw new Error("Maximum lock count exceeded");
            setState(now + count);
            return true;
        }

        protected boolean tryRelease(int count) {
            if (getExclusiveOwnerThread() != Thread.currentThread()) throw new IllegalMonitorStateException();
            int left = getState() - count;
            if (left == 0) setExclusiveOwnerThread(null);
            setState(left);
            return left == 0;
        }

        protected boolean isHeldExclusively() { return getExclusiveOwnerThread() == Thread.currentThread(); }
        int depth() { return isHeldExclusively() ? getState() : 0; }
        boolean locked() { return getState() != 0; }
        Thread owner() { return locked() ? getExclusiveOwnerThread() : null; }
        ConditionObject condition() { return new ConditionObject(); }
    }

    private final Held held;

    public ReentrantLock() { this(false); }
    public ReentrantLock(boolean fair) { held = new Held(fair); }
    public void lock() { held.acquire(1); }
    public void lockInterruptibly() throws InterruptedException { held.acquireInterruptibly(1); }
    public boolean tryLock() { return held.take(1, false); }
    public boolean tryLock(long time, TimeUnit unit) throws InterruptedException { return held.tryAcquireNanos(1, unit.toNanos(time)); }
    public void unlock() { held.release(1); }
    public Condition newCondition() { return held.condition(); }
    public int getHoldCount() { return held.depth(); }
    public boolean isHeldByCurrentThread() { return held.isHeldExclusively(); }
    public boolean isLocked() { return held.locked(); }
    public final boolean isFair() { return held.fair; }
    protected Thread getOwner() { return held.owner(); }
    public final boolean hasQueuedThreads() { return held.hasQueuedThreads(); }
    public final boolean hasQueuedThread(Thread thread) { return held.isQueued(thread); }
    public final int getQueueLength() { return held.getQueueLength(); }
    protected Collection<Thread> getQueuedThreads() { return held.getQueuedThreads(); }

    private static AbstractQueuedSynchronizer.ConditionObject own(Condition one) {
        if (one == null) throw new NullPointerException();
        if (!(one instanceof AbstractQueuedSynchronizer.ConditionObject)) throw new IllegalArgumentException("not owner");
        return (AbstractQueuedSynchronizer.ConditionObject) one;
    }

    public boolean hasWaiters(Condition one) { return held.hasWaiters(own(one)); }
    public int getWaitQueueLength(Condition one) { return held.getWaitQueueLength(own(one)); }
    protected Collection<Thread> getWaitingThreads(Condition one) { return held.getWaitingThreads(own(one)); }

    public String toString() {
        Thread owner = held.owner();
        return super.toString() + (owner == null ? "[Unlocked]" : "[Locked by thread " + owner.getName() + "]");
    }
}
