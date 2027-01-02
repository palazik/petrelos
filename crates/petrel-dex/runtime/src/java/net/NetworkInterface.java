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
    public static NetworkInterface getByIndex(int index) throws SocketException { if (index < 0) throw new IllegalArgumentException("Interface index can't be negative"); return null; }
    public static java.util.stream.Stream<NetworkInterface> networkInterfaces() throws SocketException { return java.util.stream.Stream.empty(); }
    public java.util.stream.Stream<InetAddress> inetAddresses() { return java.util.stream.Stream.empty(); }
    public Enumeration<NetworkInterface> getSubInterfaces() { return Collections.emptyEnumeration(); }
    public java.util.stream.Stream<NetworkInterface> subInterfaces() { return java.util.stream.Stream.empty(); }
    public NetworkInterface getParent() { return null; }
    public boolean isPointToPoint() throws SocketException { return false; }
    public boolean supportsMulticast() throws SocketException { return false; }
}
