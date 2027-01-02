// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** Nobody can call an app. */
public class ServerSocket implements java.io.Closeable {
    private boolean closed;
    public ServerSocket() throws IOException {}
    public ServerSocket(int port) throws IOException { throw refused(); }
    public ServerSocket(int port, int backlog) throws IOException { throw refused(); }
    public ServerSocket(int port, int backlog, InetAddress address) throws IOException { throw refused(); }
    private static IOException refused() { return new BindException("bind failed: EACCES (Permission denied): PetrelOS lets nobody call an app"); }
    public void bind(SocketAddress address) throws IOException { throw refused(); }
    public void bind(SocketAddress address, int backlog) throws IOException { throw refused(); }
    public Socket accept() throws IOException { throw new SocketException("Socket is not bound yet"); }
    public InetAddress getInetAddress() { return null; }
    public int getLocalPort() { return -1; }
    public SocketAddress getLocalSocketAddress() { return null; }
    public void setReuseAddress(boolean on) throws SocketException {}
    public void setSoTimeout(int timeout) throws SocketException {}
    public boolean isBound() { return false; }
    public boolean isClosed() { return closed; }
    public void close() throws IOException { closed = true; }
}
