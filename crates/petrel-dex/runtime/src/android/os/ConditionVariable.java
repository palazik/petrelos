// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class ConditionVariable {
    private volatile boolean open;
    public ConditionVariable() {}
    public ConditionVariable(boolean open) { this.open = open; }
    public synchronized void open() { open = true; notifyAll(); }
    public synchronized void close() { open = false; }

    public synchronized void block() {
        while (!open) {
            try {
                wait();
            } catch (InterruptedException e) {
                // It waits on.
            }
        }
    }

    public synchronized boolean block(long millis) {
        if (millis == 0) {
            block();
            return true;
        }
        long end = SystemClock.elapsedRealtime() + millis;
        while (!open) {
            long left = end - SystemClock.elapsedRealtime();
            if (left <= 0) return false;
            try {
                wait(left);
            } catch (InterruptedException e) {
                // It waits on.
            }
        }
        return true;
    }
}
