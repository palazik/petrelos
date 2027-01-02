// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.http;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.List;
import javax.net.ssl.X509TrustManager;

public class X509TrustManagerExtensions {
    private final X509TrustManager one;
    public X509TrustManagerExtensions(X509TrustManager one) throws IllegalArgumentException { this.one = java.util.Objects.requireNonNull(one); }
    public List<X509Certificate> checkServerTrusted(X509Certificate[] chain, String kind, String host) throws CertificateException {
        one.checkServerTrusted(chain, kind);
        return Arrays.asList(chain);
    }
    public boolean isUserAddedCertificate(X509Certificate one) { return false; }
    public boolean isSameTrustConfiguration(String host, String other) { return true; }
}
