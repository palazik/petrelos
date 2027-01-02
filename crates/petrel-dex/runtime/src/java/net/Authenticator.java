// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public abstract class Authenticator {
    public enum RequestorType { PROXY, SERVER }
    private static Authenticator one;
    public Authenticator() {}
    public static synchronized void setDefault(Authenticator other) { one = other; }
    public static synchronized Authenticator getDefault() { return one; }
    public static PasswordAuthentication requestPasswordAuthentication(String host, InetAddress address, int port, String protocol, String prompt, String scheme, URL url, RequestorType type) {
        return one == null ? null : one.getPasswordAuthentication();
    }
    protected PasswordAuthentication getPasswordAuthentication() { return null; }
}
