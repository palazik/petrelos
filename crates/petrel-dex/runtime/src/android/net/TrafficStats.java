// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

/** Nobody counts what goes over the net here. */
public class TrafficStats {
    public static final int UNSUPPORTED = -1;
    private static int tag = -1;

    public static void setThreadStatsTag(int value) { tag = value; }
    public static int getAndSetThreadStatsTag(int value) { int old = tag; tag = value; return old; }
    public static int getThreadStatsTag() { return tag; }
    public static void clearThreadStatsTag() { tag = -1; }
    public static void incrementOperationCount(int count) {}
    public static void incrementOperationCount(int tag, int count) {}
    public static void tagSocket(java.net.Socket socket) {}
    public static void untagSocket(java.net.Socket socket) {}
    public static void tagDatagramSocket(java.net.DatagramSocket socket) {}
    public static void untagDatagramSocket(java.net.DatagramSocket socket) {}
    public static long getMobileTxPackets() { return UNSUPPORTED; }
    public static long getMobileRxPackets() { return UNSUPPORTED; }
    public static long getMobileTxBytes() { return UNSUPPORTED; }
    public static long getMobileRxBytes() { return UNSUPPORTED; }
    public static long getTotalTxPackets() { return UNSUPPORTED; }
    public static long getTotalRxPackets() { return UNSUPPORTED; }
    public static long getTotalTxBytes() { return UNSUPPORTED; }
    public static long getTotalRxBytes() { return UNSUPPORTED; }
    public static long getUidTxBytes(int uid) { return UNSUPPORTED; }
    public static long getUidRxBytes(int uid) { return UNSUPPORTED; }
}
