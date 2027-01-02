// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public class InetSocketAddress extends SocketAddress {
    private final InetAddress address;
    private final String name;
    private final int port;

    private InetSocketAddress(InetAddress address, String name, int port) {
        if (port < 0 || port > 65535) throw new IllegalArgumentException("port out of range:" + port);
        this.address = address;
        this.name = name;
        this.port = port;
    }

    public InetSocketAddress(int port) { this((InetAddress) null, port); }
    public InetSocketAddress(InetAddress address, int port) { this(address == null ? any() : address, null, port); }
    public InetSocketAddress(String host, int port) { this(find(host), host, port); }

    public static InetSocketAddress createUnresolved(String host, int port) {
        if (host == null) throw new IllegalArgumentException("hostname can't be null");
        return new InetSocketAddress(null, host, port);
    }

    private static InetAddress any() { return new Inet4Address(null, new byte[4]); }

    private static InetAddress find(String host) {
        if (host == null) throw new IllegalArgumentException("hostname can't be null");
        try {
            return InetAddress.getByName(host);
        } catch (UnknownHostException e) {
            return null;
        }
    }

    public final InetAddress getAddress() { return address; }
    public final int getPort() { return port; }
    public final boolean isUnresolved() { return address == null; }
    public final String getHostName() { return name != null ? name : address.getHostName(); }
    public final String getHostString() { return getHostName(); }
    public final int hashCode() { return (address != null ? address.hashCode() : name.toLowerCase().hashCode()) + port; }

    public final boolean equals(Object other) {
        if (!(other instanceof InetSocketAddress)) return false;
        InetSocketAddress o = (InetSocketAddress) other;
        return port == o.port && (address != null ? address.equals(o.address) : o.address == null && name.equalsIgnoreCase(o.name));
    }

    public String toString() { return (address == null ? name + "/<unresolved>" : name == null ? address.toString() : name + "/" + address.getHostAddress()) + ":" + port; }
}
