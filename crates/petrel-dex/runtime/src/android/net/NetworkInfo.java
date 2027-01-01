// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.os.Parcel;

public class NetworkInfo {
    public enum State { CONNECTING, CONNECTED, SUSPENDED, DISCONNECTING, DISCONNECTED, UNKNOWN }
    public enum DetailedState { IDLE, SCANNING, CONNECTING, AUTHENTICATING, OBTAINING_IPADDR, CONNECTED, SUSPENDED, DISCONNECTING, DISCONNECTED, FAILED, BLOCKED, VERIFYING_POOR_LINK, CAPTIVE_PORTAL_CHECK }
    private final int type;
    public NetworkInfo(int type, int subtype, String typeName, String subtypeName) { this.type = type; }
    private boolean on() { return type == ConnectivityManager.TYPE_WIFI && ConnectivityManager.online(); }
    public int getType() { return type; }
    public int getSubtype() { return 0; }
    public String getTypeName() { return type == ConnectivityManager.TYPE_WIFI ? "WIFI" : "MOBILE"; }
    public String getSubtypeName() { return ""; }
    public boolean isConnectedOrConnecting() { return on(); }
    public boolean isConnected() { return on(); }
    public boolean isAvailable() { return type == ConnectivityManager.TYPE_WIFI; }
    public boolean isFailover() { return false; }
    public boolean isRoaming() { return false; }
    public State getState() { return on() ? State.CONNECTED : State.DISCONNECTED; }
    public DetailedState getDetailedState() { return on() ? DetailedState.CONNECTED : DetailedState.DISCONNECTED; }
    public String getReason() { return null; }
    public String getExtraInfo() { return null; }
}
