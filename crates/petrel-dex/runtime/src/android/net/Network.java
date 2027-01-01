// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.io.IOException;
import java.net.URL;
import java.net.URLConnection;

public class Network implements Parcelable {
    public static final Parcelable.Creator<Network> CREATOR = new Parcelable.Creator<Network>() {
        public Network createFromParcel(Parcel in) { in.readInt(); return ConnectivityManager.ONLY; }
        public Network[] newArray(int size) { return new Network[size]; }
    };
    Network() {}
    public URLConnection openConnection(URL url) throws IOException { return url.openConnection(); }
    public long getNetworkHandle() { return 1; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(1); }
    public String toString() { return "1"; }
}
