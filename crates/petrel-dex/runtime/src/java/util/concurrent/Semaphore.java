// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class Semaphore {
    private int permits;

    public Semaphore(int permits) {
        this.permits = permits;
    }

    public Semaphore(int permits, boolean fair) {
        this(permits);
    }

    public void acquire() throws InterruptedException { acquire(1); }

    public synchronized void acquire(int count) throws InterruptedException {
        while (permits < count) wait();
        permits -= count;
    }

    public void acquireUninterruptibly() {
        try {
            acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public synchronized boolean tryAcquire() {
        if (permits < 1) return false;
        permits--;
        return true;
    }

    public synchronized boolean tryAcquire(long time, TimeUnit unit) throws InterruptedException {
        for (long end = unit.petrelEnd(time); permits < 1; ) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return false;
            wait(left);
        }
        permits--;
        return true;
    }

    public void release() { release(1); }

    public synchronized void release(int count) {
        permits += count;
        notifyAll();
    }

    public int availablePermits() { return permits; }

    public synchronized int drainPermits() {
        int all = permits;
        permits = 0;
        return all;
    }
}
