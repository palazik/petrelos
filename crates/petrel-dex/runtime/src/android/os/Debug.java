// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class Debug {
    private Debug() {}

    public static boolean isDebuggerConnected() { return false; }
    public static boolean waitingForDebugger() { return false; }
    public static long getNativeHeapAllocatedSize() { return 0; }
    public static long getNativeHeapSize() { return 0; }
}
