// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.os.Parcel;
import android.os.Parcelable;

public class NetworkInfo implements Parcelable {
    public static final Parcelable.Creator<NetworkInfo> CREATOR = new Parcelable.Creator<NetworkInfo>() {
        public NetworkInfo createFromParcel(Parcel in) { return new NetworkInfo(in.readInt(), 0, null, null); }
        public NetworkInfo[] newArray(int count) { return new NetworkInfo[count]; }
    };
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
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(type); }
    public String getReason() { return null; }
    public String getExtraInfo() { return null; }
}
