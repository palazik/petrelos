// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;

/** Readers wait for a writer, and a writer for everybody else. */
public class ReentrantReadWriteLock implements ReadWriteLock, java.io.Serializable {
    private final ReadLock read = new ReadLock(this);
    private final WriteLock write = new WriteLock(this);
    private final java.util.HashMap<Thread, Integer> readers = new java.util.HashMap<>();
    private Thread writer;
    private int depth;

    public ReentrantReadWriteLock() {}

    public ReentrantReadWriteLock(boolean fair) {}

    public ReadLock readLock() { return read; }
    public WriteLock writeLock() { return write; }
    public int getReadLockCount() { return readers.size(); }
    public boolean isWriteLocked() { return writer != null; }
    public boolean isWriteLockedByCurrentThread() { return writer == Thread.currentThread(); }
    public int getWriteHoldCount() { return isWriteLockedByCurrentThread() ? depth : 0; }
    public int getReadHoldCount() { return readers.getOrDefault(Thread.currentThread(), 0); }

    private synchronized boolean take(boolean writing) {
        Thread me = Thread.currentThread();
        if (writer != null && writer != me) return false;
        if (!writing) {
            readers.merge(me, 1, (a, b) -> a + b);
            return true;
        }
        if (readers.size() > (readers.containsKey(me) && writer == me ? 1 : 0)) return false;
        writer = me;
        depth++;
        return true;
    }

    private synchronized void give(boolean writing) {
        Thread me = Thread.currentThread();
        if (writing) {
            if (writer != me) throw new IllegalMonitorStateException();
            if (--depth == 0) writer = null;
        } else {
            Integer count = readers.get(me);
            if (count == null) throw new IllegalMonitorStateException();
            if (count == 1) readers.remove(me);
            else readers.put(me, count - 1);
        }
        notifyAll();
    }

    private abstract static class Half implements Lock {
        final ReentrantReadWriteLock all;
        final boolean writing;

        Half(ReentrantReadWriteLock all, boolean writing) {
            this.all = all;
            this.writing = writing;
        }

        public void lock() {
            try {
                lockInterruptibly();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        public void lockInterruptibly() throws InterruptedException {
            synchronized (all) {
                while (!all.take(writing)) all.wait();
            }
        }

        public boolean tryLock() { return all.take(writing); }

        public boolean tryLock(long time, TimeUnit unit) throws InterruptedException {
            synchronized (all) {
                for (long end = System.nanoTime() / 1000000 + unit.toMillis(time); !all.take(writing); ) {
                    long left = end - System.nanoTime() / 1000000;
                    if (left <= 0) return false;
                    all.wait(left);
                }
            }
            return true;
        }

        public void unlock() { all.give(writing); }
        public Condition newCondition() { throw new UnsupportedOperationException(); }
    }

    public static class ReadLock extends Half {
        protected ReadLock(ReentrantReadWriteLock all) {
            super(all, false);
        }
    }

    public static class WriteLock extends Half {
        protected WriteLock(ReentrantReadWriteLock all) {
            super(all, true);
        }

        public boolean isHeldByCurrentThread() { return all.isWriteLockedByCurrentThread(); }
        public int getHoldCount() { return all.getWriteHoldCount(); }
    }
}
