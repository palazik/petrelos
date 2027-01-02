// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.io.IOException;
import java.net.Socket;

public abstract class SSLSocketFactory extends javax.net.SocketFactory {
    private static final SSLSocketFactory ONE = new petrel.Tls.Factory(null);
    public SSLSocketFactory() {}
    public static synchronized javax.net.SocketFactory getDefault() { return ONE; }
    public abstract String[] getDefaultCipherSuites();
    public abstract String[] getSupportedCipherSuites();
    public abstract Socket createSocket(Socket under, String host, int port, boolean closes) throws IOException;
}
