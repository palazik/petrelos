// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

public class TrustManagerFactory {
    private final String name;
    private TrustManagerFactory(String name) { this.name = name; }
    public static final String getDefaultAlgorithm() { return "PKIX"; }
    public static final TrustManagerFactory getInstance(String name) throws NoSuchAlgorithmException {
        if (!name.equals("PKIX") && !name.equals("X509")) throw new NoSuchAlgorithmException(name + " TrustManagerFactory not available");
        return new TrustManagerFactory(name);
    }
    public static final TrustManagerFactory getInstance(String name, String provider) throws NoSuchAlgorithmException { return getInstance(name); }
    public final String getAlgorithm() { return name; }
    /** What is in a store comes on top of what PetrelOS trusts, and cannot widen that. */
    public final void init(KeyStore store) throws KeyStoreException {}
    public final TrustManager[] getTrustManagers() {
        return new TrustManager[] {new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] chain, String kind) throws CertificateException { throw new CertificateException("Apps cannot be servers"); }
            public void checkServerTrusted(X509Certificate[] chain, String kind) throws CertificateException { petrel.X509.check(chain); }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }};
    }
}
