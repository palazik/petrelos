// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** A socket for packets to many at once. */
public class MulticastSocket extends DatagramSocket {
    public MulticastSocket() throws IOException { this(new InetSocketAddress(0)); }
    public MulticastSocket(int port) throws IOException { this(new InetSocketAddress(port)); }
    public MulticastSocket(SocketAddress address) throws IOException { super(address); }
    public void setTimeToLive(int hops) throws IOException { if (hops < 0 || hops > 255) throw new IllegalArgumentException("ttl out of range"); setOption(StandardSocketOptions.IP_MULTICAST_TTL, hops); }
    public int getTimeToLive() throws IOException { return getOption(StandardSocketOptions.IP_MULTICAST_TTL); }
    @Deprecated public void setTTL(byte hops) throws IOException { setTimeToLive(hops & 255); }
    @Deprecated public byte getTTL() throws IOException { return (byte) getTimeToLive(); }
    @Deprecated public void joinGroup(InetAddress group) throws IOException { joinGroup(new InetSocketAddress(many(group), 0), null); }
    @Deprecated public void leaveGroup(InetAddress group) throws IOException { leaveGroup(new InetSocketAddress(many(group), 0), null); }
    private static InetAddress many(InetAddress group) throws SocketException { if (!group.isMulticastAddress()) throw new SocketException("Not a multicast address"); return group; }

    public void setNetworkInterface(NetworkInterface through) throws SocketException {
        try {
            setOption(StandardSocketOptions.IP_MULTICAST_IF, through);
        } catch (SocketException e) {
            throw e;
        } catch (IOException e) {
            throw new SocketException(e.getMessage());
        }
    }

    public NetworkInterface getNetworkInterface() throws SocketException {
        try {
            return getOption(StandardSocketOptions.IP_MULTICAST_IF);
        } catch (SocketException e) {
            throw e;
        } catch (IOException e) {
            throw new SocketException(e.getMessage());
        }
    }
}
