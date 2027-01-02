// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

public interface HostnameVerifier { boolean verify(String host, SSLSession session); }
