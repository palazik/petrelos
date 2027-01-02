// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;

public abstract class SocketFactory {
    private static final SocketFactory ONE = new SocketFactory() {
        public Socket createSocket() { return new Socket(); }
        public Socket createSocket(String host, int port) throws IOException { return new Socket(host, port); }
        public Socket createSocket(String host, int port, InetAddress local, int localPort) throws IOException { return new Socket(host, port); }
        public Socket createSocket(InetAddress host, int port) throws IOException { return new Socket(host, port); }
        public Socket createSocket(InetAddress host, int port, InetAddress local, int localPort) throws IOException { return new Socket(host, port); }
    };
    protected SocketFactory() {}
    public static SocketFactory getDefault() { return ONE; }
    public Socket createSocket() throws IOException { throw new java.net.SocketException("Unconnected sockets not implemented"); }
    public abstract Socket createSocket(String host, int port) throws IOException;
    public abstract Socket createSocket(String host, int port, InetAddress local, int localPort) throws IOException;
    public abstract Socket createSocket(InetAddress host, int port) throws IOException;
    public abstract Socket createSocket(InetAddress host, int port, InetAddress local, int localPort) throws IOException;
}
