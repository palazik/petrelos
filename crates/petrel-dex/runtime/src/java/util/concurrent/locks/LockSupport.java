// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

public class LockSupport {
    private LockSupport() {}

    public static void park() { Thread.petrelPark(-1); }
    public static void park(Object blocker) { Thread.petrelPark(-1); }
    public static void parkNanos(Object blocker, long nanos) { parkNanos(nanos); }
    public static void parkNanos(long nanos) { if (nanos > 0) Thread.petrelPark(Math.max(1, nanos / 1000000)); }
    public static void parkUntil(long time) { parkNanos((time - System.currentTimeMillis()) * 1000000); }
    public static void unpark(Thread thread) { if (thread != null) Thread.petrelUnpark(thread); }
    public static void parkUntil(Object blocker, long time) { parkUntil(time); }
    public static Object getBlocker(Thread thread) { return null; }
    public static void setCurrentBlocker(Object blocker) {}
}
