// SPDX-License-Identifier: GPL-3.0-or-later
package javax.net.ssl;

public interface SSLSessionContext {
    SSLSession getSession(byte[] id);
    java.util.Enumeration<byte[]> getIds();
    void setSessionTimeout(int seconds);
    int getSessionTimeout();
    void setSessionCacheSize(int size);
    int getSessionCacheSize();
}
