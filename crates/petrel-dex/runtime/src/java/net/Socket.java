// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import petrel.Net;

/** A connection that the host holds. */
public class Socket implements Closeable {
    private int line, localPort, timeout;
    private InetSocketAddress to;
    private boolean closed, inputDone, outputDone, noDelay, keepAlive, reuse;
    private int linger = -1, receives = 65536, sends = 65536, traffic;
    private InputStream in;
    private OutputStream out;

    private static SocketImplFactory factory;
    /** What the app brought, or null for the usual one. */
    private final SocketImpl real;

    public Socket() {
        SocketImplFactory by = factory;
        real = by == null ? null : by.createSocketImpl();
    }

    public Socket(Proxy proxy) {
        if (proxy == null || proxy.type() == Proxy.Type.HTTP) throw new IllegalArgumentException("Invalid Proxy");
        real = null;
    }
    protected Socket(SocketImpl impl) throws SocketException { real = impl; }

    public static synchronized void setSocketImplFactory(SocketImplFactory other) throws IOException {
        if (factory != null) throw new SocketException("factory already defined");
        factory = other;
    }

    public Socket(String host, int port) throws IOException { this(InetAddress.getByName(host), port); }
    public Socket(InetAddress address, int port) throws IOException { this(); connect(new InetSocketAddress(address, port)); }
    public Socket(String host, int port, InetAddress local, int localPort) throws IOException { this(host, port); }
    public Socket(InetAddress address, int port, InetAddress local, int localPort) throws IOException { this(address, port); }
    @Deprecated public Socket(String host, int port, boolean stream) throws IOException { this(InetAddress.getByName(host), port, stream); }

    @Deprecated public Socket(InetAddress address, int port, boolean stream) throws IOException {
        this();
        if (!stream) throw new SocketException("socket failed: EACCES (Permission denied): PetrelOS has no UDP for apps");
        connect(new InetSocketAddress(address, port));
    }

    public void connect(SocketAddress address) throws IOException { connect(address, 0); }

    public void connect(SocketAddress address, int timeout) throws IOException {
        if (address == null) throw new IllegalArgumentException("connect: The address can't be null");
        if (timeout < 0) throw new IllegalArgumentException("connect: timeout can't be negative");
        if (closed) throw new SocketException("Socket is closed");
        if (line != 0) throw new SocketException("already connected");
        if (!(address instanceof InetSocketAddress)) throw new IllegalArgumentException("Unsupported address type");
        InetSocketAddress to = (InetSocketAddress) address;
        if (to.isUnresolved()) throw new UnknownHostException(to.getHostName());
        if (real != null) {
            real.create(true);
            real.connect(address, timeout);
            this.to = to;
            localPort = Math.max(real.getLocalPort(), 1);
            return;
        }
        Net.notOnMain();
        // Without a limit a minute is what a system waits.
        int most = timeout == 0 ? 60000 : timeout;
        Net.tidy();
        int line = Net.open(to.getAddress().getHostAddress(), to.getPort(), most);
        synchronized (this) {
            this.line = line;
            Net.hold(this, line);
            this.to = to;
        }
        try {
            localPort = Net.opened(line, Net.until(most + 500));
        } catch (IOException e) {
            close();
            if (e instanceof SocketTimeoutException) throw new SocketTimeoutException("failed to connect to " + to + " after " + most + "ms");
            if (e instanceof ConnectException) throw new ConnectException("Failed to connect to " + to + ": " + e.getMessage());
            throw e;
        }
    }

    public void bind(SocketAddress address) throws IOException {}

    private int line() throws SocketException {
        if (closed) throw new SocketException("Socket closed");
        if (line == 0 && real == null || localPort == 0) throw new SocketException("Socket is not connected");
        return line;
    }

    /** For those that put encryption on it. */
    public int petrelLine() throws IOException { return line(); }

    public InputStream getInputStream() throws IOException {
        line();
        if (inputDone) throw new SocketException("Socket input is shutdown");
        if (real != null) return real.getInputStream();
        if (in == null) in = new InputStream() {
            public int read() throws IOException {
                byte[] one = new byte[1];
                return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
            }
            public int read(byte[] out, int start, int count) throws IOException {
                petrel.Files.check(out.length, start, count);
                if (count == 0) return 0;
                if (inputDone) return -1;
                int line = line();
                if (Net.available(line) == 0) Net.notOnMain();
                return Net.read(line, out, start, count, Net.until(timeout));
            }
            public int available() throws IOException { return inputDone ? 0 : Net.available(line()); }
            public void close() throws IOException { Socket.this.close(); }
        };
        return in;
    }

    public OutputStream getOutputStream() throws IOException {
        line();
        if (outputDone) throw new SocketException("Socket output is shutdown");
        if (real != null) return real.getOutputStream();
        if (out == null) out = new OutputStream() {
            public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
            public void write(byte[] from, int start, int count) throws IOException {
                petrel.Files.check(from.length, start, count);
                Net.notOnMain();
                while (count > 0) {
                    if (outputDone) throw new SocketException("Broken pipe");
                    int n = Net.write(line(), from, start, count);
                    start += n;
                    count -= n;
                }
            }
            public void close() throws IOException { Socket.this.close(); }
        };
        return out;
    }

    public void shutdownInput() throws IOException { line(); if (real != null) real.shutdownInput(); inputDone = true; }
    public void shutdownOutput() throws IOException {
        if (outputDone) return;
        int line = line();
        if (real != null) real.shutdownOutput();
        else Net.done(line);
        outputDone = true;
    }

    public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        if (real != null) real.close();
        if (line != 0) Net.drop(line);
    }

    public boolean isConnected() { return localPort != 0; }
    public boolean isClosed() { return closed; }
    public boolean isBound() { return localPort != 0; }
    public <T> Socket setOption(SocketOption<T> name, T value) throws IOException {
        java.util.Objects.requireNonNull(name);
        open();
        if (real != null) real.setOption(name, value);
        else if (name == StandardSocketOptions.SO_KEEPALIVE) keepAlive = (Boolean) value;
        else if (name == StandardSocketOptions.SO_REUSEADDR) reuse = (Boolean) value;
        else if (name == StandardSocketOptions.TCP_NODELAY) noDelay = (Boolean) value;
        else if (name == StandardSocketOptions.SO_LINGER) linger = Math.max((Integer) value, -1);
        else if (name == StandardSocketOptions.SO_RCVBUF) setReceiveBufferSize((Integer) value);
        else if (name == StandardSocketOptions.SO_SNDBUF) setSendBufferSize((Integer) value);
        else if (name == StandardSocketOptions.IP_TOS) setTrafficClass((Integer) value);
        else throw new UnsupportedOperationException("'" + name + "' not supported");
        return this;
    }

    @SuppressWarnings("unchecked") public <T> T getOption(SocketOption<T> name) throws IOException {
        java.util.Objects.requireNonNull(name);
        open();
        if (real != null) return real.getOption(name);
        Object value = name == StandardSocketOptions.SO_KEEPALIVE ? (Object) keepAlive : name == StandardSocketOptions.SO_REUSEADDR ? (Object) reuse : name == StandardSocketOptions.TCP_NODELAY ? (Object) noDelay
            : name == StandardSocketOptions.SO_LINGER ? (Object) linger : name == StandardSocketOptions.SO_RCVBUF ? (Object) receives : name == StandardSocketOptions.SO_SNDBUF ? (Object) sends : name == StandardSocketOptions.IP_TOS ? (Object) traffic : null;
        if (value == null) throw new UnsupportedOperationException("'" + name + "' not supported");
        return (T) value;
    }

    public java.util.Set<SocketOption<?>> supportedOptions() {
        if (real != null) return real.supportedOptions();
        return java.util.Collections.unmodifiableSet(new java.util.HashSet<>(java.util.Arrays.asList(StandardSocketOptions.SO_KEEPALIVE, StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.TCP_NODELAY, StandardSocketOptions.SO_LINGER, StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_SNDBUF, StandardSocketOptions.IP_TOS)));
    }

    public boolean isInputShutdown() { return inputDone; }
    public boolean isOutputShutdown() { return outputDone; }
    public InetAddress getInetAddress() { return isConnected() ? to.getAddress() : null; }
    public int getPort() { return isConnected() ? to.getPort() : 0; }
    public SocketAddress getRemoteSocketAddress() { return isConnected() ? to : null; }
    public InetAddress getLocalAddress() { return new Inet4Address(null, new byte[4]); }
    public int getLocalPort() { return isConnected() ? localPort : -1; }
    public SocketAddress getLocalSocketAddress() { return isConnected() ? new InetSocketAddress(getLocalAddress(), localPort) : null; }
    private void open() throws SocketException { if (isClosed()) throw new SocketException("Socket is closed"); }
    public void setSoTimeout(int timeout) throws SocketException {
        open();
        if (timeout < 0) throw new IllegalArgumentException("timeout can't be negative");
        this.timeout = timeout;
    }
    public int getSoTimeout() throws SocketException { open(); return timeout; }
    public void setTcpNoDelay(boolean on) throws SocketException { open(); noDelay = on; }
    public boolean getTcpNoDelay() throws SocketException { open(); return noDelay; }
    public void setKeepAlive(boolean on) throws SocketException { open(); keepAlive = on; }
    public boolean getKeepAlive() throws SocketException { open(); return keepAlive; }
    public void setReuseAddress(boolean on) throws SocketException { open(); reuse = on; }
    public boolean getReuseAddress() throws SocketException { open(); return reuse; }
    public void setOOBInline(boolean on) throws SocketException { open(); }
    public boolean getOOBInline() throws SocketException { open(); return false; }
    public void sendUrgentData(int data) throws IOException { throw new SocketException("Urgent data not supported"); }
    public void setSoLinger(boolean on, int seconds) throws SocketException { open(); if (on && seconds < 0) throw new IllegalArgumentException("invalid value for SO_LINGER"); linger = on ? Math.min(seconds, 65535) : -1; }
    public int getSoLinger() throws SocketException { open(); return linger; }
    public void setReceiveBufferSize(int size) throws SocketException { if (size <= 0) throw new IllegalArgumentException("invalid receive size"); open(); receives = size; }
    public int getReceiveBufferSize() throws SocketException { open(); return receives; }
    public void setSendBufferSize(int size) throws SocketException { if (size <= 0) throw new IllegalArgumentException("negative send size"); open(); sends = size; }
    public int getSendBufferSize() throws SocketException { open(); return sends; }
    public void setTrafficClass(int kind) throws SocketException { if (kind < 0 || kind > 255) throw new IllegalArgumentException("tc is not in range 0 -- 255"); open(); traffic = kind; }
    public int getTrafficClass() throws SocketException { open(); return traffic; }
    public void setPerformancePreferences(int time, int latency, int bandwidth) {}
    public java.nio.channels.SocketChannel getChannel() { return null; }

    public String toString() { return isConnected() ? "Socket[address=" + to.getAddress() + ",port=" + to.getPort() + ",localPort=" + localPort + "]" : "Socket[unconnected]"; }
}
