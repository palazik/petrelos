// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

public class LockSupport {
    private LockSupport() {}

    public static void park() { Thread.petrelPark(-1); }
    public static void unpark(Thread thread) { if (thread != null) Thread.petrelUnpark(thread); }
    public static void parkNanos(long nanos) { if (nanos > 0) Thread.petrelPark(Math.max(1, nanos / 1000000)); }

    public static void parkUntil(long time) {
        long left = time - System.currentTimeMillis();
        if (left > 0) Thread.petrelPark(left);
    }

    public static void park(Object blocker) {
        setCurrentBlocker(blocker);
        park();
        setCurrentBlocker(null);
    }

    public static void parkNanos(Object blocker, long nanos) {
        if (nanos <= 0) return;
        setCurrentBlocker(blocker);
        parkNanos(nanos);
        setCurrentBlocker(null);
    }

    public static void parkUntil(Object blocker, long time) {
        setCurrentBlocker(blocker);
        parkUntil(time);
        setCurrentBlocker(null);
    }

    public static Object getBlocker(Thread thread) { return Thread.petrelBlocker(thread, null, false); }
    public static void setCurrentBlocker(Object blocker) { Thread.petrelBlocker(Thread.currentThread(), blocker, true); }
}
