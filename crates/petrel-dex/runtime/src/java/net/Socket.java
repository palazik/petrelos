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

    public Socket() {}
    public Socket(Proxy proxy) {
        if (proxy == null || proxy.type() == Proxy.Type.HTTP) throw new IllegalArgumentException("Invalid Proxy");
    }
    protected Socket(SocketImpl impl) throws SocketException {}
    public Socket(String host, int port) throws IOException { this(InetAddress.getByName(host), port); }
    public Socket(InetAddress address, int port) throws IOException { connect(new InetSocketAddress(address, port)); }
    public Socket(String host, int port, InetAddress local, int localPort) throws IOException { this(host, port); }
    public Socket(InetAddress address, int port, InetAddress local, int localPort) throws IOException { this(address, port); }

    public void connect(SocketAddress address) throws IOException { connect(address, 0); }

    public void connect(SocketAddress address, int timeout) throws IOException {
        if (address == null) throw new IllegalArgumentException("connect: The address can't be null");
        if (timeout < 0) throw new IllegalArgumentException("connect: timeout can't be negative");
        if (closed) throw new SocketException("Socket is closed");
        if (line != 0) throw new SocketException("already connected");
        if (!(address instanceof InetSocketAddress)) throw new IllegalArgumentException("Unsupported address type");
        InetSocketAddress to = (InetSocketAddress) address;
        if (to.isUnresolved()) throw new UnknownHostException(to.getHostName());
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
        if (line == 0 || localPort == 0) throw new SocketException("Socket is not connected");
        return line;
    }

    /** For those that put encryption on it. */
    public int petrelLine() throws IOException { return line(); }

    public InputStream getInputStream() throws IOException {
        line();
        if (inputDone) throw new SocketException("Socket input is shutdown");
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

    public void shutdownInput() throws IOException { line(); inputDone = true; }
    public void shutdownOutput() throws IOException {
        if (outputDone) return;
        Net.done(line());
        outputDone = true;
    }

    public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        if (line != 0) Net.drop(line);
    }

    public boolean isConnected() { return localPort != 0; }
    public boolean isClosed() { return closed; }
    public boolean isBound() { return localPort != 0; }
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
    public void setSoLinger(boolean on, int seconds) throws SocketException { open(); linger = on ? seconds : -1; }
    public int getSoLinger() throws SocketException { open(); return linger; }
    public void setReceiveBufferSize(int size) throws SocketException { open(); receives = size; }
    public int getReceiveBufferSize() throws SocketException { open(); return receives; }
    public void setSendBufferSize(int size) throws SocketException { open(); sends = size; }
    public int getSendBufferSize() throws SocketException { open(); return sends; }
    public void setTrafficClass(int kind) throws SocketException { open(); traffic = kind; }
    public int getTrafficClass() throws SocketException { open(); return traffic; }
    public void setPerformancePreferences(int time, int latency, int bandwidth) {}
    public java.nio.channels.SocketChannel getChannel() { return null; }

    public String toString() { return isConnected() ? "Socket[address=" + to.getAddress() + ",port=" + to.getPort() + ",localPort=" + localPort + "]" : "Socket[unconnected]"; }
}
