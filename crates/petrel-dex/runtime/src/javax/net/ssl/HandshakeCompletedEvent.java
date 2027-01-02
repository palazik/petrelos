// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

public class HandshakeCompletedEvent extends java.util.EventObject {
    private final SSLSession session;
    public HandshakeCompletedEvent(SSLSocket socket, SSLSession session) {
        super(socket);
        this.session = session;
    }
    public SSLSession getSession() { return session; }
    public String getCipherSuite() { return session.getCipherSuite(); }
    public SSLSocket getSocket() { return (SSLSocket) getSource(); }
    public java.security.cert.Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException { return session.getPeerCertificates(); }
}
