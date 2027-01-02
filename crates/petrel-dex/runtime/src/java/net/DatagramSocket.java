// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.util.Set;

/** There is only TCP for apps, so this works only with what an app brings itself. */
public class DatagramSocket implements java.io.Closeable {
    private static DatagramSocketImplFactory factory;
    private final DatagramSocketImpl real;
    private boolean bound, closed;
    private InetSocketAddress to;

    public DatagramSocket() throws SocketException { this(new InetSocketAddress(0)); }
    public DatagramSocket(int port) throws SocketException { this(port, null); }
    public DatagramSocket(int port, InetAddress address) throws SocketException { this(new InetSocketAddress(address, port)); }
    protected DatagramSocket(DatagramSocketImpl real) { this.real = java.util.Objects.requireNonNull(real); }

    public DatagramSocket(SocketAddress address) throws SocketException {
        real = made();
        real.create();
        if (address != null) bind(address);
    }

    private static synchronized DatagramSocketImpl made() throws SocketException {
        if (factory == null) throw new SocketException("socket failed: EACCES (Permission denied): PetrelOS has no UDP for apps");
        return factory.createDatagramSocketImpl();
    }

    public static synchronized void setDatagramSocketImplFactory(DatagramSocketImplFactory other) throws IOException {
        if (factory != null) throw new SocketException("factory already defined");
        factory = other;
    }

    private DatagramSocketImpl open() throws SocketException { if (closed) throw new SocketException("Socket is closed"); return real; }

    public synchronized void bind(SocketAddress address) throws SocketException {
        open();
        if (bound) throw new SocketException("already bound");
        InetSocketAddress at = address == null ? new InetSocketAddress(0) : (InetSocketAddress) address;
        if (at.isUnresolved()) throw new SocketException("Unresolved address");
        real.bind(at.getPort(), at.getAddress());
        bound = true;
    }

    public void connect(InetAddress address, int port) {
        try {
            connect(new InetSocketAddress(java.util.Objects.requireNonNull(address, "address"), port));
        } catch (SocketException e) {
            throw new java.io.UncheckedIOException("connect failed", e);
        }
    }

    public void connect(SocketAddress address) throws SocketException {
        if (!(address instanceof InetSocketAddress)) throw new IllegalArgumentException(address == null ? "Address can't be null" : "Unsupported address type");
        InetSocketAddress to = (InetSocketAddress) address;
        if (to.isUnresolved()) throw new SocketException("Unresolved address");
        open().connect(to.getAddress(), to.getPort());
        this.to = to;
    }

    public void disconnect() { real.disconnect(); to = null; }
    public boolean isBound() { return bound; }
    public boolean isConnected() { return to != null; }
    public boolean isClosed() { return closed; }
    public InetAddress getInetAddress() { return to == null ? null : to.getAddress(); }
    public int getPort() { return to == null ? -1 : to.getPort(); }
    public SocketAddress getRemoteSocketAddress() { return to; }
    public SocketAddress getLocalSocketAddress() { return closed || !bound ? null : new InetSocketAddress(getLocalAddress(), getLocalPort()); }

    public void send(DatagramPacket packet) throws IOException {
        open();
        if (to != null && packet.getAddress() != null && !(packet.getAddress().equals(to.getAddress()) && packet.getPort() == to.getPort())) throw new IllegalArgumentException("connected address and packet address differ");
        if (to != null && packet.getAddress() == null) packet.setSocketAddress(to);
        if (!bound) bind(null);
        real.send(packet);
    }

    public synchronized void receive(DatagramPacket packet) throws IOException {
        open();
        if (!bound) bind(null);
        real.receive(packet);
    }

    private Object option(int which) throws SocketException { return open().getOption(which); }

    public InetAddress getLocalAddress() {
        try {
            return closed ? null : (InetAddress) real.getOption(SocketOptions.SO_BINDADDR);
        } catch (SocketException e) {
            return new InetSocketAddress(0).getAddress();
        }
    }

    public int getLocalPort() { return closed ? -1 : real.getLocalPort(); }
    private static int good(int value, boolean good, String what) { if (!good) throw new IllegalArgumentException(what); return value; }
    public void setSoTimeout(int timeout) throws SocketException { open().setOption(SocketOptions.SO_TIMEOUT, good(timeout, timeout >= 0, "timeout < 0")); }
    public int getSoTimeout() throws SocketException { return (Integer) option(SocketOptions.SO_TIMEOUT); }
    public void setSendBufferSize(int size) throws SocketException { open().setOption(SocketOptions.SO_SNDBUF, good(size, size > 0, "negative send size")); }
    public int getSendBufferSize() throws SocketException { return (Integer) option(SocketOptions.SO_SNDBUF); }
    public void setReceiveBufferSize(int size) throws SocketException { open().setOption(SocketOptions.SO_RCVBUF, good(size, size > 0, "invalid receive size")); }
    public int getReceiveBufferSize() throws SocketException { return (Integer) option(SocketOptions.SO_RCVBUF); }
    public void setReuseAddress(boolean on) throws SocketException { open().setOption(SocketOptions.SO_REUSEADDR, on); }
    public boolean getReuseAddress() throws SocketException { return (Boolean) option(SocketOptions.SO_REUSEADDR); }
    public void setBroadcast(boolean on) throws SocketException { open().setOption(SocketOptions.SO_BROADCAST, on); }
    public boolean getBroadcast() throws SocketException { return (Boolean) option(SocketOptions.SO_BROADCAST); }
    public void setTrafficClass(int kind) throws SocketException { open().setOption(SocketOptions.IP_TOS, good(kind, kind >= 0 && kind <= 255, "tc is not in range 0 -- 255")); }
    public int getTrafficClass() throws SocketException { return (Integer) option(SocketOptions.IP_TOS); }
    public <T> DatagramSocket setOption(SocketOption<T> name, T value) throws IOException { open().setOption(name, value); return this; }
    public <T> T getOption(SocketOption<T> name) throws IOException { return open().getOption(name); }
    public Set<SocketOption<?>> supportedOptions() { return real.supportedOptions(); }
    public void joinGroup(SocketAddress group, NetworkInterface through) throws IOException { open().joinGroup(group, through); }
    public void leaveGroup(SocketAddress group, NetworkInterface through) throws IOException { open().leaveGroup(group, through); }

    public void close() {
        if (closed) return;
        closed = true;
        real.close();
    }
}
