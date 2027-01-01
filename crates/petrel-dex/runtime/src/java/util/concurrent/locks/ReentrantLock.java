// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;

public class ReentrantLock implements Lock, java.io.Serializable {
    private Thread owner;
    private int depth;

    public ReentrantLock() {}

    public ReentrantLock(boolean fair) {}

    public synchronized boolean tryLock() {
        Thread me = Thread.currentThread();
        if (owner != null && owner != me) return false;
        owner = me;
        depth++;
        return true;
    }

    public synchronized void lock() {
        boolean asked = false;
        while (!tryLock()) {
            try {
                wait();
            } catch (InterruptedException e) {
                asked = true;
            }
        }
        if (asked) Thread.currentThread().interrupt();
    }

    public synchronized void lockInterruptibly() throws InterruptedException {
        while (!tryLock()) wait();
    }

    public synchronized boolean tryLock(long time, TimeUnit unit) throws InterruptedException {
        for (long end = System.nanoTime() / 1000000 + unit.toMillis(time); !tryLock(); ) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return false;
            wait(left);
        }
        return true;
    }

    public synchronized void unlock() {
        if (owner != Thread.currentThread()) throw new IllegalMonitorStateException();
        if (--depth > 0) return;
        owner = null;
        notifyAll();
    }

    private synchronized int release() {
        if (owner != Thread.currentThread()) throw new IllegalMonitorStateException();
        int held = depth;
        owner = null;
        depth = 0;
        notifyAll();
        return held;
    }

    public boolean isLocked() { return owner != null; }
    public boolean isHeldByCurrentThread() { return owner == Thread.currentThread(); }
    public int getHoldCount() { return isHeldByCurrentThread() ? depth : 0; }
    public boolean hasQueuedThreads() { return false; }

    /** Waits on an object of its own, without the lock. */
    private final class Waiting implements Condition {
        private long signals, waiting;

        private boolean await(long millis) throws InterruptedException {
            int held;
            boolean woken;
            synchronized (this) {
                held = release();
                waiting++;
                try {
                    long end = System.nanoTime() / 1000000 + millis;
                    while (signals == 0) {
                        long left = millis == 0 ? 0 : end - System.nanoTime() / 1000000;
                        if (millis != 0 && left <= 0) break;
                        wait(left);
                    }
                } finally {
                    waiting--;
                    woken = signals > 0;
                    if (woken) signals--;
                }
            }
            lock();
            depth = held;
            return woken;
        }

        public void await() throws InterruptedException {
            try {
                await(0);
            } catch (InterruptedException e) {
                if (!isHeldByCurrentThread()) lock();
                throw e;
            }
        }

        public void awaitUninterruptibly() {
            try {
                await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        public boolean await(long time, TimeUnit unit) throws InterruptedException {
            long millis = unit.toMillis(time);
            if (time <= 0) return false;
            try {
                return await(Math.max(1, millis));
            } catch (InterruptedException e) {
                if (!isHeldByCurrentThread()) lock();
                throw e;
            }
        }

        public long awaitNanos(long nanos) throws InterruptedException {
            long start = System.nanoTime();
            await(nanos, TimeUnit.NANOSECONDS);
            return nanos - (System.nanoTime() - start);
        }

        public boolean awaitUntil(java.util.Date end) throws InterruptedException {
            return await(end.getTime() - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
        }

        public synchronized void signal() {
            if (signals < waiting) signals++;
            notifyAll();
        }

        public synchronized void signalAll() {
            signals = waiting;
            notifyAll();
        }
    }

    public Condition newCondition() { return new Waiting(); }
}
