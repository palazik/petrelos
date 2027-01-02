// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** There is only TCP for apps. */
public class DatagramSocket implements java.io.Closeable {
    public DatagramSocket() throws SocketException { throw refused(); }
    public DatagramSocket(int port) throws SocketException { throw refused(); }
    public DatagramSocket(int port, InetAddress address) throws SocketException { throw refused(); }
    public DatagramSocket(SocketAddress address) throws SocketException { throw refused(); }
    private static SocketException refused() { return new SocketException("socket failed: EACCES (Permission denied): PetrelOS has no UDP for apps"); }
    public void connect(InetAddress address, int port) {}
    public void send(DatagramPacket packet) throws IOException { throw refused(); }
    public void receive(DatagramPacket packet) throws IOException { throw refused(); }
    public void setSoTimeout(int timeout) throws SocketException {}
    public void setBroadcast(boolean on) throws SocketException {}
    public void setReuseAddress(boolean on) throws SocketException {}
    public InetAddress getLocalAddress() { return null; }
    public int getLocalPort() { return -1; }
    public boolean isClosed() { return true; }
    public boolean isBound() { return false; }
    public boolean isConnected() { return false; }
    public void close() {}
}
