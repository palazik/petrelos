// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.security.Principal;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.HashMap;
import javax.net.ssl.HandshakeCompletedEvent;
import javax.net.ssl.HandshakeCompletedListener;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** A connection on which the host puts encryption, after it has checked who the other side is. */
public final class Tls extends SSLSocket {
    public static final String[] PROTOCOLS = {"TLSv1.2", "TLSv1.3"},
        CIPHERS = {"TLS_AES_128_GCM_SHA256", "TLS_AES_256_GCM_SHA384", "TLS_CHACHA20_POLY1305_SHA256", "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256",
            "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384", "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256", "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256",
            "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256"};

    private final Socket under;
    private String host;
    private final TrustManager[] own;
    private final boolean closes;
    private Session session;
    private IOException failed;
    private String[] protocols = PROTOCOLS, ciphers = CIPHERS;
    private final ArrayList<HandshakeCompletedListener> listeners = new ArrayList<>();

    Tls(Socket under, String host, boolean closes, TrustManager[] own) {
        this.under = under;
        this.host = host;
        this.closes = closes;
        this.own = own;
    }

    /** Makes them. What an app itself wants to check comes on top of what the host has checked. */
    public static final class Factory extends SSLSocketFactory {
        private final TrustManager[] own;
        public Factory(TrustManager[] own) { this.own = own; }
        public String[] getDefaultCipherSuites() { return CIPHERS.clone(); }
        public String[] getSupportedCipherSuites() { return CIPHERS.clone(); }
        public Socket createSocket() { return new Tls(new Socket(), null, true, own); }
        public Socket createSocket(Socket under, String host, int port, boolean closes) throws IOException { return new Tls(under, host, closes, own); }
        public Socket createSocket(String host, int port) throws IOException { return new Tls(new Socket(host, port), host, true, own); }
        public Socket createSocket(String host, int port, InetAddress local, int localPort) throws IOException { return createSocket(host, port); }
        public Socket createSocket(InetAddress host, int port) throws IOException { return new Tls(new Socket(host, port), host.getHostName(), true, own); }
        public Socket createSocket(InetAddress host, int port, InetAddress local, int localPort) throws IOException { return createSocket(host, port); }
    }

    private static final class Session implements SSLSession {
        private final String host, protocol, cipher;
        private final int port;
        private final X509[] certificates;
        private final long born = System.currentTimeMillis();
        private final HashMap<String, Object> values = new HashMap<>();

        Session(String host, int port, String protocol, String cipher, X509[] certificates) {
            this.host = host;
            this.port = port;
            this.protocol = protocol;
            this.cipher = cipher;
            this.certificates = certificates;
        }

        public Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException {
            if (certificates.length == 0) throw new SSLPeerUnverifiedException("No peer certificates");
            return certificates.clone();
        }
        public Principal getPeerPrincipal() throws SSLPeerUnverifiedException { return ((X509) getPeerCertificates()[0]).getSubjectX500Principal(); }
        public Certificate[] getLocalCertificates() { return null; }
        public Principal getLocalPrincipal() { return null; }
        public String getPeerHost() { return host; }
        public int getPeerPort() { return port; }
        public String getProtocol() { return protocol; }
        public String getCipherSuite() { return cipher; }
        public byte[] getId() { return new byte[0]; }
        public SSLSessionContext getSessionContext() { return null; }
        public long getCreationTime() { return born; }
        public long getLastAccessedTime() { return born; }
        public boolean isValid() { return certificates.length > 0; }
        public void invalidate() {}
        public void putValue(String name, Object value) { values.put(name, value); }
        public Object getValue(String name) { return values.get(name); }
        public void removeValue(String name) { values.remove(name); }
        public String[] getValueNames() { return values.keySet().toArray(new String[0]); }
        public int getPacketBufferSize() { return 16709; }
        public int getApplicationBufferSize() { return 16384; }
    }

    public synchronized void startHandshake() throws IOException {
        if (session != null) return;
        if (failed != null) throw failed;
        Net.notOnMain();
        int line = under.petrelLine();
        try {
            String name = host != null ? host : under.getInetAddress().getHostName();
            Net.secure(line, name.startsWith("[") ? name.substring(1, name.length() - 1) : name);
            String[] words = Net.secured(line, Net.until(under.getSoTimeout()));
            X509[] all = X509.of(line);
            if (own != null) for (TrustManager one : own) if (one instanceof X509TrustManager) ask((X509TrustManager) one, all);
            session = new Session(name, under.getPort(), words[0], words[1], all);
        } catch (IOException e) {
            failed = e;
            under.close();
            throw e;
        }
        for (HandshakeCompletedListener one : new ArrayList<>(listeners)) one.handshakeCompleted(new HandshakeCompletedEvent(this, session));
    }

    private static void ask(X509TrustManager one, X509Certificate[] chain) throws IOException {
        try {
            one.checkServerTrusted(chain, "ECDHE_" + chain[0].getPublicKey().getAlgorithm());
        } catch (java.security.cert.CertificateException e) {
            javax.net.ssl.SSLHandshakeException out = new javax.net.ssl.SSLHandshakeException(String.valueOf(e.getMessage()));
            out.initCause(e);
            throw out;
        }
    }

    public SSLSession getSession() {
        try {
            startHandshake();
        } catch (IOException e) {
            return new Session(host, under.getPort(), "NONE", "SSL_NULL_WITH_NULL_NULL", new X509[0]);
        }
        return session;
    }

    public SSLSession getHandshakeSession() { return session; }
    public void setHostname(String name) { host = name; }
    public void connect(SocketAddress address, int timeout) throws IOException {
        if (host == null && address instanceof InetSocketAddress) host = ((InetSocketAddress) address).getHostName();
        under.connect(address, timeout);
    }
    public void connect(SocketAddress address) throws IOException { connect(address, 0); }
    public int petrelLine() throws IOException { throw new SocketException("There is encryption on it already"); }
    public InputStream getInputStream() throws IOException { startHandshake(); return under.getInputStream(); }
    public OutputStream getOutputStream() throws IOException { startHandshake(); return under.getOutputStream(); }

    public String[] getSupportedCipherSuites() { return CIPHERS.clone(); }
    public String[] getEnabledCipherSuites() { return ciphers.clone(); }
    public void setEnabledCipherSuites(String[] names) { ciphers = names.clone(); }
    public String[] getSupportedProtocols() { return PROTOCOLS.clone(); }
    public String[] getEnabledProtocols() { return protocols.clone(); }
    public void setEnabledProtocols(String[] names) { protocols = names.clone(); }
    public void addHandshakeCompletedListener(HandshakeCompletedListener one) { listeners.add(one); }
    public void removeHandshakeCompletedListener(HandshakeCompletedListener one) { listeners.remove(one); }
    public void setUseClientMode(boolean on) { if (!on) throw new IllegalArgumentException("Apps cannot be servers"); }
    public boolean getUseClientMode() { return true; }
    public void setNeedClientAuth(boolean on) {}
    public boolean getNeedClientAuth() { return false; }
    public void setWantClientAuth(boolean on) {}
    public boolean getWantClientAuth() { return false; }
    public void setEnableSessionCreation(boolean on) {}
    public boolean getEnableSessionCreation() { return true; }

    public void close() throws IOException { if (closes || session != null) under.close(); }
    public void shutdownInput() throws IOException { under.shutdownInput(); }
    public void shutdownOutput() throws IOException { under.shutdownOutput(); }
    public boolean isConnected() { return under.isConnected(); }
    public boolean isClosed() { return under.isClosed(); }
    public boolean isBound() { return under.isBound(); }
    public boolean isInputShutdown() { return under.isInputShutdown(); }
    public boolean isOutputShutdown() { return under.isOutputShutdown(); }
    public InetAddress getInetAddress() { return under.getInetAddress(); }
    public int getPort() { return under.getPort(); }
    public SocketAddress getRemoteSocketAddress() { return under.getRemoteSocketAddress(); }
    public InetAddress getLocalAddress() { return under.getLocalAddress(); }
    public int getLocalPort() { return under.getLocalPort(); }
    public SocketAddress getLocalSocketAddress() { return under.getLocalSocketAddress(); }
    public void setSoTimeout(int timeout) throws SocketException { under.setSoTimeout(timeout); }
    public int getSoTimeout() throws SocketException { return under.getSoTimeout(); }
    public String toString() { return "SSLSocket[" + host + ", " + under + "]"; }
}
