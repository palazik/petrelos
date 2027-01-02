// SPDX-License-Identifier: GPL-3.0-or-later
package java.security.cert;

public class TrustAnchor {
    private final X509Certificate certificate;
    public TrustAnchor(X509Certificate certificate, byte[] limits) {
        if (certificate == null) throw new NullPointerException("the trustedCert parameter must be non-null");
        this.certificate = certificate;
    }
    public final X509Certificate getTrustedCert() { return certificate; }
    public final javax.security.auth.x500.X500Principal getCA() { return null; }
    public final String getCAName() { return null; }
    public final java.security.PublicKey getCAPublicKey() { return null; }
    public final byte[] getNameConstraints() { return null; }
}
