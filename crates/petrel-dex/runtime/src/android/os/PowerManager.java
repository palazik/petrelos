// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class PowerManager {
    public static final int PARTIAL_WAKE_LOCK = 1, SCREEN_DIM_WAKE_LOCK = 6, SCREEN_BRIGHT_WAKE_LOCK = 10, FULL_WAKE_LOCK = 26;

    /** Counts, and does nothing else. */
    public static final class WakeLock {
        private int count;
        private boolean counted = true;

        WakeLock() {}

        public void acquire() { count = counted ? count + 1 : 1; }
        public void acquire(long time) { acquire(); }
        public boolean isHeld() { return count > 0; }
        public void setReferenceCounted(boolean on) { counted = on; }
        public void release(int flags) { release(); }

        public void release() {
            if (count == 0) throw new RuntimeException("WakeLock under-locked");
            count--;
        }
    }

    PowerManager() {}

    public static PowerManager petrelNew() { return new PowerManager(); }
    public WakeLock newWakeLock(int level, String tag) { return new WakeLock(); }
    public boolean isPowerSaveMode() { return false; }
    public boolean isScreenOn() { return true; }
    public boolean isInteractive() { return true; }
    public boolean isDeviceIdleMode() { return false; }
    public boolean isIgnoringBatteryOptimizations(String name) { return true; }
}
