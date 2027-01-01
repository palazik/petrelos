// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class Process {
    public static final int THREAD_PRIORITY_DEFAULT = 0, THREAD_PRIORITY_BACKGROUND = 10, SYSTEM_UID = 1000, SIGNAL_KILL = 9;

    public static int myPid() { return 1000; }
    public static int myUid() { return 10000; }
    public static int myTid() { return (int) Thread.currentThread().getId(); }
    public static boolean is64Bit() { return true; }
    public static void setThreadPriority(int priority) {}
    public static void setThreadPriority(int thread, int priority) {}
    public static int getThreadPriority(int thread) { return 0; }
    public static void sendSignal(int pid, int signal) { killProcess(pid); }
    public static void killProcess(int pid) { if (pid == myPid()) petrel.Host.finish(); }
}
