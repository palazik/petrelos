// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

public class SSLContext {
    private static SSLContext one;
    private final String protocol;
    private TrustManager[] own;
    private boolean ready;

    private SSLContext(String protocol) { this.protocol = protocol; }

    public static SSLContext getInstance(String protocol) throws NoSuchAlgorithmException {
        switch (protocol) {
            case "SSL": case "TLS": case "TLSv1": case "TLSv1.1": case "TLSv1.2": case "TLSv1.3": return new SSLContext(protocol);
            case "Default": return getDefault();
            default: throw new NoSuchAlgorithmException(protocol + " SSLContext not available");
        }
    }
    public static SSLContext getInstance(String protocol, String provider) throws NoSuchAlgorithmException { return getInstance(protocol); }
    public static SSLContext getInstance(String protocol, java.security.Provider provider) throws NoSuchAlgorithmException { return getInstance(protocol); }

    public static synchronized SSLContext getDefault() throws NoSuchAlgorithmException {
        if (one == null) {
            one = new SSLContext("Default");
            one.ready = true;
        }
        return one;
    }
    public static synchronized void setDefault(SSLContext other) {
        if (other == null) throw new NullPointerException("context == null");
        one = other;
    }

    /** What an app trusts on its own is asked as well, and never instead of what PetrelOS trusts. */
    public final void init(KeyManager[] keys, TrustManager[] own, SecureRandom random) throws KeyManagementException {
        this.own = own;
        ready = true;
    }

    public final String getProtocol() { return protocol; }
    public final java.security.Provider getProvider() { return java.security.Security.getProviders()[0]; }
    public final SSLSocketFactory getSocketFactory() {
        if (!ready) throw new IllegalStateException("SSLContext is not initialized.");
        return new petrel.Tls.Factory(own);
    }
    public final SSLSessionContext getClientSessionContext() { return null; }
    public final SSLSessionContext getServerSessionContext() { return null; }
    public final SSLParameters getDefaultSSLParameters() { return new SSLParameters(petrel.Tls.CIPHERS, petrel.Tls.PROTOCOLS); }
    public final SSLParameters getSupportedSSLParameters() { return getDefaultSSLParameters(); }
}
