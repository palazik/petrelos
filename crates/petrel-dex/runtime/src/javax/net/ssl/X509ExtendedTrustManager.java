// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

public abstract class X509ExtendedTrustManager implements X509TrustManager {
    public X509ExtendedTrustManager() {}
    public abstract void checkClientTrusted(X509Certificate[] chain, String kind, Socket socket) throws CertificateException;
    public abstract void checkServerTrusted(X509Certificate[] chain, String kind, Socket socket) throws CertificateException;
}
