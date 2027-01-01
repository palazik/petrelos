// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class SystemClock {
    private SystemClock() {}

    public static long uptimeMillis() { return petrel.Host.now(); }
    public static long elapsedRealtime() { return petrel.Host.now(); }
    public static long elapsedRealtimeNanos() { return System.nanoTime(); }
    public static long currentThreadTimeMillis() { return petrel.Host.now(); }
    public static boolean setCurrentTimeMillis(long time) { return false; }

    public static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
