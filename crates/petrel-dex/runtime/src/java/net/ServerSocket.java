// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;

/** Nobody can call an app. */
public class ServerSocket implements java.io.Closeable {
    private boolean closed, reuse = true;
    private int timeout, receives = 65536;

    public ServerSocket() throws IOException {}
    public ServerSocket(int port) throws IOException { this(port, 50); }
    public ServerSocket(int port, int backlog) throws IOException { this(port, backlog, null); }

    public ServerSocket(int port, int backlog, InetAddress address) throws IOException {
        if (port < 0 || port > 65535) throw new IllegalArgumentException("Port value out of range: " + port);
        throw refused();
    }

    private static IOException refused() { return new BindException("bind failed: EACCES (Permission denied): PetrelOS lets nobody call an app"); }
    private void open() throws SocketException { if (closed) throw new SocketException("Socket is closed"); }
    public void bind(SocketAddress address) throws IOException { bind(address, 50); }

    public void bind(SocketAddress address, int backlog) throws IOException {
        open();
        if (address != null && !(address instanceof InetSocketAddress)) throw new IllegalArgumentException("Unsupported address type");
        throw refused();
    }

    public Socket accept() throws IOException { open(); throw new SocketException("Socket is not bound yet"); }
    protected final void implAccept(Socket one) throws IOException { accept(); }
    public InetAddress getInetAddress() { return null; }
    public int getLocalPort() { return -1; }
    public SocketAddress getLocalSocketAddress() { return null; }
    public void setReuseAddress(boolean on) throws SocketException { open(); reuse = on; }
    public boolean getReuseAddress() throws SocketException { open(); return reuse; }

    public void setSoTimeout(int timeout) throws SocketException {
        open();
        if (timeout < 0) throw new IllegalArgumentException("timeout < 0");
        this.timeout = timeout;
    }

    public int getSoTimeout() throws IOException { open(); return timeout; }

    public void setReceiveBufferSize(int size) throws SocketException {
        if (size <= 0) throw new IllegalArgumentException("negative receive size");
        open();
        receives = size;
    }

    public int getReceiveBufferSize() throws SocketException { open(); return receives; }
    public void setPerformancePreferences(int time, int latency, int bandwidth) {}

    public <T> ServerSocket setOption(SocketOption<T> name, T value) throws IOException {
        java.util.Objects.requireNonNull(name);
        open();
        if (name == StandardSocketOptions.SO_REUSEADDR) setReuseAddress((Boolean) value);
        else if (name == StandardSocketOptions.SO_RCVBUF) setReceiveBufferSize((Integer) value);
        else throw new UnsupportedOperationException("'" + name + "' not supported");
        return this;
    }

    @SuppressWarnings("unchecked") public <T> T getOption(SocketOption<T> name) throws IOException {
        java.util.Objects.requireNonNull(name);
        open();
        if (name == StandardSocketOptions.SO_REUSEADDR) return (T) (Object) reuse;
        if (name == StandardSocketOptions.SO_RCVBUF) return (T) (Object) receives;
        throw new UnsupportedOperationException("'" + name + "' not supported");
    }

    public Set<SocketOption<?>> supportedOptions() { return Collections.unmodifiableSet(new java.util.HashSet<>(java.util.Arrays.asList(StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_REUSEADDR))); }
    public boolean isBound() { return false; }
    public boolean isClosed() { return closed; }
    public void close() throws IOException { closed = true; }
    public String toString() { return "ServerSocket[unbound]"; }
}
