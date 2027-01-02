// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

public interface X509TrustManager extends TrustManager {
    void checkClientTrusted(X509Certificate[] chain, String kind) throws CertificateException;
    void checkServerTrusted(X509Certificate[] chain, String kind) throws CertificateException;
    X509Certificate[] getAcceptedIssuers();
}
