// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.io.IOException;
import java.net.Socket;
import java.net.URL;
import java.security.cert.Certificate;

public class HttpsURLConnection extends java.net.HttpURLConnection {
    /** The host has checked the name already. */
    private static HostnameVerifier verifier = (host, session) -> session.isValid() && host.equalsIgnoreCase(session.getPeerHost());
    private static SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();

    protected HostnameVerifier hostnameVerifier = verifier;
    private SSLSocketFactory own = factory;
    private SSLSession session;

    public HttpsURLConnection(URL url) { super(url); }

    public static void setDefaultHostnameVerifier(HostnameVerifier one) { verifier = java.util.Objects.requireNonNull(one); }
    public static HostnameVerifier getDefaultHostnameVerifier() { return verifier; }
    public void setHostnameVerifier(HostnameVerifier one) { hostnameVerifier = java.util.Objects.requireNonNull(one); }
    public HostnameVerifier getHostnameVerifier() { return hostnameVerifier; }
    public static void setDefaultSSLSocketFactory(SSLSocketFactory one) { factory = java.util.Objects.requireNonNull(one); }
    public static SSLSocketFactory getDefaultSSLSocketFactory() { return factory; }
    public void setSSLSocketFactory(SSLSocketFactory one) { own = java.util.Objects.requireNonNull(one); }
    public SSLSocketFactory getSSLSocketFactory() { return own; }

    protected Socket petrelSafe(Socket plain, String host, int port) throws IOException {
        SSLSocket socket = (SSLSocket) own.createSocket(plain, host, port, true);
        socket.startHandshake();
        session = socket.getSession();
        if (!hostnameVerifier.verify(host, session)) {
            socket.close();
            throw new IOException("Hostname '" + host + "' was not verified");
        }
        return socket;
    }

    private SSLSession session() {
        if (session == null) throw new IllegalStateException("Connection has not yet been established");
        return session;
    }

    public String getCipherSuite() { return session().getCipherSuite(); }
    public Certificate[] getServerCertificates() throws SSLPeerUnverifiedException { return session().getPeerCertificates(); }
    public Certificate[] getLocalCertificates() { session(); return null; }
    public java.security.Principal getPeerPrincipal() throws SSLPeerUnverifiedException { return session().getPeerPrincipal(); }
    public java.security.Principal getLocalPrincipal() { return null; }
}
