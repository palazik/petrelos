// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

/** Why the app ended before. Nobody writes that down here, so there are none. */
public final class ApplicationExitInfo {
    public static final int REASON_UNKNOWN = 0, REASON_EXIT_SELF = 1, REASON_SIGNALED = 2, REASON_LOW_MEMORY = 3, REASON_CRASH = 4, REASON_CRASH_NATIVE = 5, REASON_ANR = 6,
        REASON_INITIALIZATION_FAILURE = 7, REASON_PERMISSION_CHANGE = 8, REASON_EXCESSIVE_RESOURCE_USAGE = 9, REASON_USER_REQUESTED = 10, REASON_USER_STOPPED = 11,
        REASON_DEPENDENCY_DIED = 12, REASON_OTHER = 13;

    private ApplicationExitInfo() {}

    public int getReason() { return REASON_UNKNOWN; }
    public long getTimestamp() { return 0; }
    public int getPid() { return 0; }
    public int getStatus() { return 0; }
    public int getImportance() { return 0; }
    public String getProcessName() { return ""; }
    public String getDescription() { return null; }
    public byte[] getProcessStateSummary() { return null; }
    public java.io.InputStream getTraceInputStream() { return null; }
}
