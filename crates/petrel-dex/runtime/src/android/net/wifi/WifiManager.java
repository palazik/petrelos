// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.wifi;

/** Only what an app may know. Names of networks and addresses stay with the system. */
public class WifiManager {
    public static final int WIFI_STATE_DISABLING = 0, WIFI_STATE_DISABLED = 1, WIFI_STATE_ENABLING = 2,
        WIFI_STATE_ENABLED = 3, WIFI_STATE_UNKNOWN = 4, WIFI_MODE_NO_LOCKS_HELD = 0, WIFI_MODE_FULL = 1,
        WIFI_MODE_SCAN_ONLY = 2, WIFI_MODE_FULL_HIGH_PERF = 3, WIFI_MODE_FULL_LOW_LATENCY = 4;
    public static final String WIFI_CREDENTIAL_CHANGED_ACTION = "android.net.wifi.WIFI_CREDENTIAL_CHANGED",
        WIFI_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_STATE_CHANGED",
        WIFI_AP_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_AP_STATE_CHANGED",
        SUPPLICANT_CONNECTION_CHANGE_ACTION = "android.net.wifi.supplicant.CONNECTION_CHANGE",
        NETWORK_STATE_CHANGED_ACTION = "android.net.wifi.STATE_CHANGE",
        SUPPLICANT_STATE_CHANGED_ACTION = "android.net.wifi.supplicant.STATE_CHANGE",
        CONFIGURED_NETWORKS_CHANGED_ACTION = "android.net.wifi.CONFIGURED_NETWORKS_CHANGE",
        SCAN_RESULTS_AVAILABLE_ACTION = "android.net.wifi.SCAN_RESULTS",
        BATCHED_SCAN_RESULTS_AVAILABLE_ACTION = "android.net.wifi.BATCHED_RESULTS",
        RSSI_CHANGED_ACTION = "android.net.wifi.RSSI_CHANGED",
        LINK_CONFIGURATION_CHANGED_ACTION = "android.net.wifi.LINK_CONFIGURATION_CHANGED",
        NETWORK_IDS_CHANGED_ACTION = "android.net.wifi.NETWORK_IDS_CHANGED";

    public class WifiLock {
        private boolean held;
        public void acquire() { held = true; }
        public void release() { held = false; }
        public void setReferenceCounted(boolean on) {}
        public boolean isHeld() { return held; }
    }

    public class MulticastLock {
        private boolean held;
        public void acquire() { held = true; }
        public void release() { held = false; }
        public void setReferenceCounted(boolean on) {}
        public boolean isHeld() { return held; }
    }

    private static boolean online() { return "1".equals(petrel.Host.info(petrel.Host.INFO_ONLINE)); }
    WifiManager() {}
    public boolean isWifiEnabled() { return online(); }
    public int getWifiState() { return online() ? WIFI_STATE_ENABLED : WIFI_STATE_DISABLED; }
    public boolean setWifiEnabled(boolean on) { return false; }
    public WifiInfo getConnectionInfo() { return new WifiInfo(); }
    public WifiLock createWifiLock(int mode, String tag) { return new WifiLock(); }
    public WifiLock createWifiLock(String tag) { return new WifiLock(); }
    public MulticastLock createMulticastLock(String tag) { return new MulticastLock(); }
    public boolean startScan() { return false; }
    public boolean is5GHzBandSupported() { return true; }
    public static int calculateSignalLevel(int rssi, int levels) { return rssi <= -100 ? 0 : rssi >= -55 ? levels - 1 : (rssi + 100) * (levels - 1) / 45; }
}
