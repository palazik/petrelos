// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.FileDescriptor;
import java.io.IOException;
import java.util.Collections;
import java.util.Set;

/** A kind of socket for packets that an app brings itself. */
public abstract class DatagramSocketImpl implements SocketOptions {
    protected int localPort;
    protected FileDescriptor fd;
    public DatagramSocketImpl() {}
    protected abstract void create() throws SocketException;
    protected abstract void bind(int port, InetAddress address) throws SocketException;
    protected abstract void send(DatagramPacket packet) throws IOException;
    protected abstract int peek(InetAddress from) throws IOException;
    protected abstract int peekData(DatagramPacket packet) throws IOException;
    protected abstract void receive(DatagramPacket packet) throws IOException;
    protected abstract void setTTL(byte hops) throws IOException;
    protected abstract byte getTTL() throws IOException;
    protected abstract void setTimeToLive(int hops) throws IOException;
    protected abstract int getTimeToLive() throws IOException;
    protected abstract void join(InetAddress group) throws IOException;
    protected abstract void leave(InetAddress group) throws IOException;
    protected abstract void joinGroup(SocketAddress group, NetworkInterface through) throws IOException;
    protected abstract void leaveGroup(SocketAddress group, NetworkInterface through) throws IOException;
    protected abstract void close();
    protected void connect(InetAddress address, int port) throws SocketException {}
    protected void disconnect() {}
    protected int getLocalPort() { return localPort; }
    protected FileDescriptor getFileDescriptor() { return fd; }
    protected <T> void setOption(SocketOption<T> name, T value) throws IOException { java.util.Objects.requireNonNull(name); throw new UnsupportedOperationException("'" + name + "' not supported"); }
    protected <T> T getOption(SocketOption<T> name) throws IOException { java.util.Objects.requireNonNull(name); throw new UnsupportedOperationException("'" + name + "' not supported"); }
    protected Set<SocketOption<?>> supportedOptions() { return Collections.emptySet(); }
}
