// SPDX-License-Identifier: GPL-3.0-or-later
package java.security.cert;

import java.security.PublicKey;
import java.util.Arrays;

public abstract class Certificate implements java.io.Serializable {
    private final String type;
    protected Certificate(String type) { this.type = type; }
    public final String getType() { return type; }
    public abstract byte[] getEncoded() throws CertificateEncodingException;
    public abstract void verify(PublicKey key) throws CertificateException, java.security.NoSuchAlgorithmException, java.security.InvalidKeyException, java.security.NoSuchProviderException, java.security.SignatureException;
    public abstract void verify(PublicKey key, String provider) throws CertificateException, java.security.NoSuchAlgorithmException, java.security.InvalidKeyException, java.security.NoSuchProviderException, java.security.SignatureException;
    public abstract PublicKey getPublicKey();
    public abstract String toString();

    public boolean equals(Object other) {
        try {
            return this == other || other instanceof Certificate && Arrays.equals(getEncoded(), ((Certificate) other).getEncoded());
        } catch (CertificateEncodingException e) {
            return false;
        }
    }

    public int hashCode() {
        try {
            return Arrays.hashCode(getEncoded());
        } catch (CertificateEncodingException e) {
            return System.identityHashCode(this);
        }
    }
}
