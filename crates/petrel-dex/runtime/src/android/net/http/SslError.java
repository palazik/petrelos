// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.http;

public class SslError {
    public static final int SSL_NOTYETVALID = 0, SSL_EXPIRED = 1, SSL_IDMISMATCH = 2, SSL_UNTRUSTED = 3,
        SSL_DATE_INVALID = 4, SSL_INVALID = 5, SSL_MAX_ERROR = 6;
    private final int first;
    private final String url;
    SslError(int first, String url) { this.first = first; this.url = url; }
    public int getPrimaryError() { return first; }
    public boolean hasError(int error) { return error == first; }
    public String getUrl() { return url; }
}
