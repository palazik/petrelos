// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class CountDownLatch {
    private long count;

    public CountDownLatch(int count) {
        if (count < 0) throw new IllegalArgumentException("count < 0");
        this.count = count;
    }

    public synchronized void countDown() {
        if (count > 0 && --count == 0) notifyAll();
    }

    public long getCount() { return count; }

    public synchronized void await() throws InterruptedException {
        while (count > 0) wait();
    }

    public synchronized boolean await(long time, TimeUnit unit) throws InterruptedException {
        for (long end = unit.petrelEnd(time); count > 0; ) {
            long left = end - System.nanoTime() / 1000000;
            if (left <= 0) return false;
            wait(left);
        }
        return true;
    }
}
