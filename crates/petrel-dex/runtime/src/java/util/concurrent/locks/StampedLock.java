// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;

/** A lock whose owner has a number instead of a thread. Who only looks can ask later whether anything was changed. */
public class StampedLock implements java.io.Serializable {
    private static final long WRITE = 128, READS = 127;
    /** The lowest seven bits say how many read, the next one that somebody writes, and the rest counts. */
    private long state = 256;

    private final class Side implements Lock {
        final boolean writes;
        private long stamp;
        Side(boolean writes) { this.writes = writes; }
        public void lock() { long got = writes ? writeLock() : readLock(); if (writes) stamp = got; }
        public void lockInterruptibly() throws InterruptedException { long got = writes ? writeLockInterruptibly() : readLockInterruptibly(); if (writes) stamp = got; }
        public boolean tryLock() { return (writes ? tryWriteLock() : tryReadLock()) != 0; }
        public boolean tryLock(long time, TimeUnit unit) throws InterruptedException { return (writes ? tryWriteLock(time, unit) : tryReadLock(time, unit)) != 0; }
        public void unlock() { if (!(writes ? tryUnlockWrite() : tryUnlockRead())) throw new IllegalMonitorStateException(); }
        public Condition newCondition() { throw new UnsupportedOperationException(); }
    }

    private final Side reads = new Side(false), writes = new Side(true);

    public StampedLock() {}

    private synchronized long take(boolean write, boolean stops, long end) throws InterruptedException {
        boolean hurt = false;
        while (write ? (state & 255) != 0 : (state & WRITE) != 0 || (state & READS) == READS) {
            long left = end == 0 ? 0 : end - System.nanoTime();
            if (end != 0 && left <= 0) return 0;
            try {
                if (end == 0) wait();
                else wait(left / 1000000, (int) (left % 1000000));
            } catch (InterruptedException e) {
                if (stops) throw e;
                hurt = true;
            }
        }
        if (hurt) Thread.currentThread().interrupt();
        return state += write ? WRITE : 1;
    }

    private long patient(boolean write) {
        try {
            return take(write, false, 0);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private long soon(boolean write, long time, TimeUnit unit) throws InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        long end = System.nanoTime() + unit.toNanos(time);
        return take(write, true, end == 0 ? 1 : end);
    }

    private synchronized long now(boolean write) { return (write ? (state & 255) != 0 : (state & WRITE) != 0) ? 0 : (state += write ? WRITE : 1); }
    public long writeLock() { return patient(true); }
    public long readLock() { return patient(false); }
    public long tryWriteLock() { return now(true); }
    public long tryReadLock() { return now(false); }
    public long tryWriteLock(long time, TimeUnit unit) throws InterruptedException { return soon(true, time, unit); }
    public long tryReadLock(long time, TimeUnit unit) throws InterruptedException { return soon(false, time, unit); }
    public long writeLockInterruptibly() throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); return take(true, true, 0); }
    public long readLockInterruptibly() throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); return take(false, true, 0); }
    public synchronized long tryOptimisticRead() { return (state & WRITE) == 0 ? state & ~READS : 0; }
    public synchronized boolean validate(long stamp) { return stamp != 0 && (stamp & ~READS) == (state & ~READS); }

    private synchronized void leave(boolean write) {
        state += write ? WRITE : -1;
        if (state == 0) state = 256;
        notifyAll();
    }

    public synchronized void unlockWrite(long stamp) {
        if (state != stamp || (stamp & WRITE) == 0) throw new IllegalMonitorStateException();
        leave(true);
    }

    public synchronized void unlockRead(long stamp) {
        if ((stamp & READS) == 0 || (state & READS) == 0 || !validate(stamp)) throw new IllegalMonitorStateException();
        leave(false);
    }

    public synchronized void unlock(long stamp) { if ((stamp & WRITE) != 0) unlockWrite(stamp); else unlockRead(stamp); }

    public synchronized long tryConvertToWriteLock(long stamp) {
        if (!validate(stamp)) return 0;
        if ((stamp & WRITE) != 0) return state == stamp ? stamp : 0;
        if ((stamp & READS) != 0) return (state & READS) == 1 ? state += WRITE - 1 : 0;
        return now(true);
    }

    public synchronized long tryConvertToReadLock(long stamp) {
        if (!validate(stamp)) return 0;
        if ((stamp & WRITE) != 0) {
            leave(true);
            return ++state;
        }
        return (stamp & READS) != 0 ? stamp : now(false);
    }

    public synchronized long tryConvertToOptimisticRead(long stamp) {
        if (!validate(stamp)) return 0;
        if ((stamp & 255) != 0) leave((stamp & WRITE) != 0);
        return state & ~READS;
    }

    public synchronized boolean tryUnlockWrite() { if ((state & WRITE) == 0) return false; leave(true); return true; }
    public synchronized boolean tryUnlockRead() { if ((state & READS) == 0) return false; leave(false); return true; }
    public synchronized boolean isWriteLocked() { return (state & WRITE) != 0; }
    public synchronized boolean isReadLocked() { return (state & READS) != 0; }
    public synchronized int getReadLockCount() { return (int) (state & READS); }
    public static boolean isWriteLockStamp(long stamp) { return (stamp & 255) == WRITE; }
    public static boolean isReadLockStamp(long stamp) { return (stamp & READS) != 0; }
    public static boolean isLockStamp(long stamp) { return (stamp & 255) != 0; }
    public static boolean isOptimisticReadStamp(long stamp) { return stamp != 0 && (stamp & 255) == 0; }
    public Lock asReadLock() { return reads; }
    public Lock asWriteLock() { return writes; }

    public ReadWriteLock asReadWriteLock() {
        return new ReadWriteLock() {
            public Lock readLock() { return reads; }
            public Lock writeLock() { return writes; }
        };
    }

    public String toString() { return super.toString() + (isWriteLocked() ? "[Write-locked]" : isReadLocked() ? "[Read-locks:" + getReadLockCount() + "]" : "[Unlocked]"); }
}
