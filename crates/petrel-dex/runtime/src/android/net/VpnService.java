// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;

/** PetrelOS has no way for an app to carry the network of all others, so nobody is ever allowed to. */
public class VpnService extends Service {
    public static final String SERVICE_INTERFACE = "android.net.VpnService", SERVICE_META_DATA_SUPPORTS_ALWAYS_ON = "android.net.VpnService.SUPPORTS_ALWAYS_ON";

    /** What asks the user. There is nobody to ask here, which an app notices as a refusal. */
    public static Intent prepare(Context context) { return new Intent("android.net.vpn.SETTINGS"); }
    public boolean protect(int socket) { return false; }
    public boolean protect(Socket socket) { return false; }
    public boolean protect(DatagramSocket socket) { return false; }
    public boolean setUnderlyingNetworks(Network[] all) { return false; }
    public final boolean isAlwaysOn() { return false; }
    public final boolean isLockdownEnabled() { return false; }
    public IBinder onBind(Intent intent) { return intent != null && SERVICE_INTERFACE.equals(intent.getAction()) ? new Binder() : null; }
    public void onRevoke() { stopSelf(); }

    public class Builder {
        public Builder() {}
        public Builder setSession(String name) { return this; }
        public Builder setConfigureIntent(PendingIntent intent) { return this; }

        public Builder setMtu(int size) {
            if (size <= 0) throw new IllegalArgumentException("Bad mtu");
            return this;
        }

        public Builder setMetered(boolean on) { return this; }
        public Builder setHttpProxy(ProxyInfo proxy) { return this; }

        public Builder addAddress(InetAddress address, int length) { check(address, length); return this; }
        public Builder addAddress(String address, int length) { return addAddress(numbers(address), length); }
        public Builder addRoute(InetAddress address, int length) { check(address, length); return this; }
        public Builder addRoute(String address, int length) { return addRoute(numbers(address), length); }
        public Builder addDnsServer(InetAddress address) { return this; }
        public Builder addDnsServer(String address) { return addDnsServer(numbers(address)); }
        public Builder addSearchDomain(String domain) { return this; }
        public Builder allowFamily(int family) { return this; }
        public Builder addAllowedApplication(String name) { return this; }
        public Builder addDisallowedApplication(String name) { return this; }
        public Builder allowBypass() { return this; }
        public Builder setBlocking(boolean on) { return this; }
        public Builder setUnderlyingNetworks(Network[] all) { return this; }
        /** Nothing, as for every app that the user has not allowed. */
        public ParcelFileDescriptor establish() { return null; }

        private InetAddress numbers(String text) {
            if (!text.matches("[0-9.]+|[0-9a-fA-F:.]*:[0-9a-fA-F:.]*")) throw new IllegalArgumentException("Not a numeric address: " + text);
            try {
                return InetAddress.getByName(text);
            } catch (java.net.UnknownHostException e) {
                throw new IllegalArgumentException(e);
            }
        }

        private void check(InetAddress address, int length) { if (length < 0 || length > address.getAddress().length * 8) throw new IllegalArgumentException("Bad prefixLength"); }
    }
}
