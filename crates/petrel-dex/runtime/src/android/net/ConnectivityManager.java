// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Handler;
import java.util.ArrayList;

/** Whether the phone is online. There is only Wi-Fi. */
public class ConnectivityManager {
    public static final int TYPE_MOBILE = 0, TYPE_WIFI = 1, TYPE_WIMAX = 6, TYPE_BLUETOOTH = 7, TYPE_DUMMY = 8,
        TYPE_ETHERNET = 9, TYPE_VPN = 17, DEFAULT_NETWORK_PREFERENCE = 1, RESTRICT_BACKGROUND_STATUS_DISABLED = 1,
        RESTRICT_BACKGROUND_STATUS_WHITELISTED = 2, RESTRICT_BACKGROUND_STATUS_ENABLED = 3;
    public static final String CONNECTIVITY_ACTION = "android.net.conn.CONNECTIVITY_CHANGE",
        ACTION_CAPTIVE_PORTAL_SIGN_IN = "android.net.conn.CAPTIVE_PORTAL", EXTRA_NETWORK_INFO = "networkInfo",
        EXTRA_NETWORK_TYPE = "networkType", EXTRA_IS_FAILOVER = "isFailover", EXTRA_OTHER_NETWORK_INFO = "otherNetwork",
        EXTRA_NO_CONNECTIVITY = "noConnectivity", EXTRA_REASON = "reason", EXTRA_EXTRA_INFO = "extraInfo",
        EXTRA_INET_CONDITION = "inetCondition", EXTRA_CAPTIVE_PORTAL = "android.net.extra.CAPTIVE_PORTAL",
        EXTRA_CAPTIVE_PORTAL_URL = "android.net.extra.CAPTIVE_PORTAL_URL",
        EXTRA_CAPTIVE_PORTAL_PROBE_SPEC = "android.net.extra.CAPTIVE_PORTAL_PROBE_SPEC",
        EXTRA_CAPTIVE_PORTAL_USER_AGENT = "android.net.extra.CAPTIVE_PORTAL_USER_AGENT",
        ACTION_DATA_ACTIVITY_CHANGE = "android.net.conn.DATA_ACTIVITY_CHANGE", EXTRA_DEVICE_TYPE = "deviceType",
        EXTRA_IS_ACTIVE = "isActive", EXTRA_REALTIME_NS = "tsNanos",
        ACTION_BACKGROUND_DATA_SETTING_CHANGED = "android.net.conn.BACKGROUND_DATA_SETTING_CHANGED",
        ACTION_TETHER_STATE_CHANGED = "android.net.conn.TETHER_STATE_CHANGED", EXTRA_AVAILABLE_TETHER = "availableArray",
        EXTRA_ACTIVE_LOCAL_ONLY = "android.net.extra.ACTIVE_LOCAL_ONLY", EXTRA_ACTIVE_TETHER = "tetherArray",
        EXTRA_ERRORED_TETHER = "erroredArray",
        ACTION_CAPTIVE_PORTAL_TEST_COMPLETED = "android.net.conn.CAPTIVE_PORTAL_TEST_COMPLETED",
        EXTRA_IS_CAPTIVE_PORTAL = "captivePortal", ACTION_PROMPT_UNVALIDATED = "android.net.conn.PROMPT_UNVALIDATED",
        ACTION_PROMPT_LOST_VALIDATION = "android.net.conn.PROMPT_LOST_VALIDATION",
        ACTION_PROMPT_PARTIAL_CONNECTIVITY = "android.net.conn.PROMPT_PARTIAL_CONNECTIVITY",
        EXTRA_NETWORK = "android.net.extra.NETWORK", EXTRA_NETWORK_REQUEST = "android.net.extra.NETWORK_REQUEST",
        ACTION_RESTRICT_BACKGROUND_CHANGED = "android.net.conn.RESTRICT_BACKGROUND_CHANGED";
    static final Network ONLY = new Network();

    public static class NetworkCallback {
        public static final int FLAG_INCLUDE_LOCATION_INFO = 1;
        boolean said;
        public NetworkCallback() {}
        public NetworkCallback(int flags) {}
        public void onAvailable(Network network) {}
        public void onLosing(Network network, int millis) {}
        public void onLost(Network network) {}
        public void onUnavailable() {}
        public void onCapabilitiesChanged(Network network, NetworkCapabilities now) {}
        public void onLinkPropertiesChanged(Network network, LinkProperties now) {}
        public void onBlockedStatusChanged(Network network, boolean blocked) {}
    }

    public interface OnNetworkActiveListener { void onNetworkActive(); }

    private static final ArrayList<NetworkCallback> CALLBACKS = new ArrayList<>();
    private static final Handler MAIN = new Handler(android.os.Looper.getMainLooper());

    ConnectivityManager() {}
    static boolean online() { return "1".equals(petrel.Host.info(petrel.Host.INFO_ONLINE)); }

    /** What is told to those who listen for a change. */
    public static Intent petrelState() {
        Intent out = new Intent(CONNECTIVITY_ACTION).putExtra(EXTRA_NETWORK_TYPE, TYPE_WIFI);
        boolean on = online();
        out.putExtra(EXTRA_NETWORK_INFO, new NetworkInfo(TYPE_WIFI, 0, "WIFI", ""));
        return on ? out : out.putExtra(EXTRA_NO_CONNECTIVITY, true);
    }

    /** The internet came or went. */
    public static void petrelChanged() {
        look();
        petrel.Receivers.send(petrelState(), false, null, null, 0, null, null);
    }

    private static void look() {
        boolean on = online();
        for (NetworkCallback one : new ArrayList<>(CALLBACKS)) {
            if (one.said == on) continue;
            one.said = on;
            if (!on) {
                one.onLost(ONLY);
                continue;
            }
            one.onAvailable(ONLY);
            one.onCapabilitiesChanged(ONLY, new NetworkCapabilities());
            one.onLinkPropertiesChanged(ONLY, new LinkProperties());
        }
    }

    private static void add(NetworkCallback one) {
        MAIN.post(() -> {
            if (!CALLBACKS.contains(one)) CALLBACKS.add(one);
            look();
        });
    }

    public NetworkInfo getActiveNetworkInfo() { return online() ? new NetworkInfo(TYPE_WIFI, 0, "WIFI", "") : null; }
    public NetworkInfo getNetworkInfo(int type) { return type == TYPE_WIFI || type == TYPE_MOBILE ? new NetworkInfo(type, 0, null, null) : null; }
    public NetworkInfo getNetworkInfo(Network network) { return new NetworkInfo(TYPE_WIFI, 0, "WIFI", ""); }
    public NetworkInfo[] getAllNetworkInfo() { return new NetworkInfo[] {getNetworkInfo(TYPE_WIFI)}; }
    public Network getActiveNetwork() { return online() ? ONLY : null; }
    public Network[] getAllNetworks() { return online() ? new Network[] {ONLY} : new Network[0]; }
    public NetworkCapabilities getNetworkCapabilities(Network network) { return network != null && online() ? new NetworkCapabilities() : null; }
    public LinkProperties getLinkProperties(Network network) { return network != null && online() ? new LinkProperties() : null; }
    public void registerNetworkCallback(NetworkRequest request, NetworkCallback one) { add(one); }
    public void registerNetworkCallback(NetworkRequest request, NetworkCallback one, Handler handler) { add(one); }
    public void registerDefaultNetworkCallback(NetworkCallback one) { add(one); }
    public void registerDefaultNetworkCallback(NetworkCallback one, Handler handler) { add(one); }
    public void requestNetwork(NetworkRequest request, NetworkCallback one) { add(one); }
    public void requestNetwork(NetworkRequest request, NetworkCallback one, int millis) { add(one); }
    public void unregisterNetworkCallback(NetworkCallback one) {
        MAIN.post(() -> {
            CALLBACKS.remove(one);
            one.said = false;
        });
    }
    public boolean isActiveNetworkMetered() { return false; }
    public boolean isDefaultNetworkActive() { return online(); }
    public boolean getBackgroundDataSetting() { return true; }
    public int getRestrictBackgroundStatus() { return RESTRICT_BACKGROUND_STATUS_DISABLED; }
    public boolean bindProcessToNetwork(Network network) { return true; }
    public Network getBoundNetworkForProcess() { return null; }
    public void addDefaultNetworkActiveListener(OnNetworkActiveListener one) {}
    public void removeDefaultNetworkActiveListener(OnNetworkActiveListener one) {}
    public void reportNetworkConnectivity(Network network, boolean has) {}
}
