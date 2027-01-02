// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.Collection;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

/** Readers wait for a writer, and a writer for everybody else. */
public class ReentrantReadWriteLock implements ReadWriteLock, java.io.Serializable {
    private static final int MOST = 65535;

    /** The state is how often the writer has it. Who reads is written down here. */
    private static final class Held extends AbstractQueuedSynchronizer {
        private final boolean fair;
        private final HashMap<Thread, Integer> readers = new HashMap<>();
        private int reads;
        Held(boolean fair) { this.fair = fair; }

        protected boolean tryAcquire(int count) { return write(count, false); }

        synchronized boolean write(int count, boolean pushes) {
            Thread me = Thread.currentThread();
            int now = getState();
            if (now > 0) {
                if (getExclusiveOwnerThread() != me) return false;
            } else if (reads > 0 || !pushes && fair && hasQueuedPredecessors()) {
                return false;
            }
            if (now + count > MOST) throw new Error("Maximum lock count exceeded");
            setState(now + count);
            setExclusiveOwnerThread(me);
            return true;
        }

        protected synchronized boolean tryRelease(int count) {
            if (!isHeldExclusively()) throw new IllegalMonitorStateException();
            int left = getState() - count;
            if (left == 0) setExclusiveOwnerThread(null);
            setState(left);
            return left == 0;
        }

        protected int tryAcquireShared(int count) { return read(false) ? 1 : -1; }

        synchronized boolean read(boolean pushes) {
            Thread me = Thread.currentThread();
            boolean mine = getExclusiveOwnerThread() == me;
            if (getState() > 0 && !mine) return false;
            Integer had = readers.get(me);
            // Otherwise many readers, one after the other, would keep a writer out for ever.
            if (!pushes && !mine && had == null && (fair ? hasQueuedPredecessors() : petrelAloneFirst())) return false;
            if (reads == MOST) throw new Error("Maximum lock count exceeded");
            readers.put(me, had == null ? 1 : had + 1);
            reads++;
            return true;
        }

        protected synchronized boolean tryReleaseShared(int count) {
            Thread me = Thread.currentThread();
            Integer had = readers.get(me);
            if (had == null) throw new IllegalMonitorStateException("attempt to unlock read lock, not locked by current thread");
            if (had == 1) readers.remove(me);
            else readers.put(me, had - 1);
            return --reads == 0;
        }

        protected boolean isHeldExclusively() { return getExclusiveOwnerThread() == Thread.currentThread(); }
        ConditionObject condition() { return new ConditionObject(); }
        int writes() { return getState(); }
        synchronized int reads() { return reads; }
        synchronized int mine() { return readers.getOrDefault(Thread.currentThread(), 0); }
        Thread owner() { return getState() == 0 ? null : getExclusiveOwnerThread(); }
    }

    private final Held held;
    private final ReadLock read;
    private final WriteLock write;

    public ReentrantReadWriteLock() { this(false); }

    public ReentrantReadWriteLock(boolean fair) {
        held = new Held(fair);
        read = new ReadLock(this);
        write = new WriteLock(this);
    }

    public ReadLock readLock() { return read; }
    public WriteLock writeLock() { return write; }
    public final boolean isFair() { return held.fair; }
    protected Thread getOwner() { return held.owner(); }
    public int getReadLockCount() { return held.reads(); }
    public boolean isWriteLocked() { return held.writes() > 0; }
    public boolean isWriteLockedByCurrentThread() { return held.isHeldExclusively(); }
    public int getWriteHoldCount() { return held.isHeldExclusively() ? held.writes() : 0; }
    public int getReadHoldCount() { return held.mine(); }
    protected Collection<Thread> getQueuedWriterThreads() { return held.getExclusiveQueuedThreads(); }
    protected Collection<Thread> getQueuedReaderThreads() { return held.getSharedQueuedThreads(); }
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
    public String toString() { return super.toString() + "[Write locks = " + held.writes() + ", Read locks = " + held.reads() + "]"; }

    public static class ReadLock implements Lock, java.io.Serializable {
        private final Held held;
        protected ReadLock(ReentrantReadWriteLock all) { held = all.held; }
        public void lock() { held.acquireShared(1); }
        public void lockInterruptibly() throws InterruptedException { held.acquireSharedInterruptibly(1); }
        public boolean tryLock() { return held.read(true); }
        public boolean tryLock(long time, TimeUnit unit) throws InterruptedException { return held.tryAcquireSharedNanos(1, unit.toNanos(time)); }
        public void unlock() { held.releaseShared(1); }
        public Condition newCondition() { throw new UnsupportedOperationException(); }
        public String toString() { return super.toString() + "[Read locks = " + held.reads() + "]"; }
    }

    public static class WriteLock implements Lock, java.io.Serializable {
        private final Held held;
        protected WriteLock(ReentrantReadWriteLock all) { held = all.held; }
        public void lock() { held.acquire(1); }
        public void lockInterruptibly() throws InterruptedException { held.acquireInterruptibly(1); }
        public boolean tryLock() { return held.write(1, true); }
        public boolean tryLock(long time, TimeUnit unit) throws InterruptedException { return held.tryAcquireNanos(1, unit.toNanos(time)); }
        public void unlock() { held.release(1); }
        public Condition newCondition() { return held.condition(); }
        public boolean isHeldByCurrentThread() { return held.isHeldExclusively(); }
        public int getHoldCount() { return held.isHeldExclusively() ? held.writes() : 0; }

        public String toString() {
            Thread owner = held.owner();
            return super.toString() + (owner == null ? "[Unlocked]" : "[Locked by thread " + owner.getName() + "]");
        }
    }
}
