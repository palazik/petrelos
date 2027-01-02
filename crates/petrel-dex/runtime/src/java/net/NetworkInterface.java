// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/** Apps are not told what the phone is connected with. */
public final class NetworkInterface {
    private NetworkInterface() {}
    public static Enumeration<NetworkInterface> getNetworkInterfaces() throws SocketException { return Collections.emptyEnumeration(); }
    public static NetworkInterface getByName(String name) throws SocketException { return null; }
    public static NetworkInterface getByInetAddress(InetAddress address) throws SocketException { return null; }
    public String getName() { return ""; }
    public String getDisplayName() { return ""; }
    public byte[] getHardwareAddress() throws SocketException { return null; }
    public Enumeration<InetAddress> getInetAddresses() { return Collections.emptyEnumeration(); }
    public List<InterfaceAddress> getInterfaceAddresses() { return Collections.emptyList(); }
    public boolean isUp() throws SocketException { return false; }
    public boolean isLoopback() throws SocketException { return false; }
    public boolean isVirtual() { return false; }
    public int getIndex() { return 0; }
    public int getMTU() throws SocketException { return 1500; }
}
