// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.FileDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.Set;

/** A kind of connection that an app brings itself. */
public abstract class SocketImpl implements SocketOptions {
    protected FileDescriptor fd;
    protected InetAddress address;
    protected int port, localport;
    public SocketImpl() {}
    protected abstract void create(boolean stream) throws IOException;
    protected abstract void connect(String host, int port) throws IOException;
    protected abstract void connect(InetAddress address, int port) throws IOException;
    protected abstract void connect(SocketAddress address, int timeout) throws IOException;
    protected abstract void bind(InetAddress host, int port) throws IOException;
    protected abstract void listen(int count) throws IOException;
    protected abstract void accept(SocketImpl one) throws IOException;
    protected abstract InputStream getInputStream() throws IOException;
    protected abstract OutputStream getOutputStream() throws IOException;
    protected abstract int available() throws IOException;
    protected abstract void close() throws IOException;
    protected abstract void sendUrgentData(int data) throws IOException;
    protected void shutdownInput() throws IOException { throw new IOException("Method not implemented!"); }
    protected void shutdownOutput() throws IOException { throw new IOException("Method not implemented!"); }
    protected boolean supportsUrgentData() { return false; }
    protected FileDescriptor getFileDescriptor() { return fd; }
    protected InetAddress getInetAddress() { return address; }
    protected int getPort() { return port; }
    protected int getLocalPort() { return localport; }
    protected void setPerformancePreferences(int time, int latency, int bandwidth) {}
    protected Set<SocketOption<?>> supportedOptions() { return Collections.emptySet(); }
    protected <T> void setOption(SocketOption<T> name, T value) throws IOException { java.util.Objects.requireNonNull(name); throw new UnsupportedOperationException("'" + name + "' not supported"); }
    protected <T> T getOption(SocketOption<T> name) throws IOException { java.util.Objects.requireNonNull(name); throw new UnsupportedOperationException("'" + name + "' not supported"); }
    public String toString() { return "Socket[addr=" + getInetAddress() + ",port=" + getPort() + ",localport=" + getLocalPort() + "]"; }
}
