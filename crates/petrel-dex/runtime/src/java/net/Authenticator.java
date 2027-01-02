// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

/** Knows names and passwords for those who ask for them. */
public abstract class Authenticator {
    public enum RequestorType { PROXY, SERVER }

    private static volatile Authenticator one;
    private String host, protocol, prompt, scheme;
    private InetAddress site;
    private int port;
    private URL url;
    private RequestorType type;

    public Authenticator() {}
    public static void setDefault(Authenticator other) { one = other; }
    public static Authenticator getDefault() { return one; }

    public static PasswordAuthentication requestPasswordAuthentication(InetAddress site, int port, String protocol, String prompt, String scheme) { return requestPasswordAuthentication(null, site, port, protocol, prompt, scheme); }
    public static PasswordAuthentication requestPasswordAuthentication(String host, InetAddress site, int port, String protocol, String prompt, String scheme) { return requestPasswordAuthentication(host, site, port, protocol, prompt, scheme, null, RequestorType.SERVER); }
    public static PasswordAuthentication requestPasswordAuthentication(String host, InetAddress site, int port, String protocol, String prompt, String scheme, URL url, RequestorType type) { return requestPasswordAuthentication(one, host, site, port, protocol, prompt, scheme, url, type); }

    public static PasswordAuthentication requestPasswordAuthentication(Authenticator by, String host, InetAddress site, int port, String protocol, String prompt, String scheme, URL url, RequestorType type) {
        Authenticator asked = by == null ? one : by;
        if (asked == null) return null;
        synchronized (asked) { return asked.requestPasswordAuthenticationInstance(host, site, port, protocol, prompt, scheme, url, type); }
    }

    public PasswordAuthentication requestPasswordAuthenticationInstance(String host, InetAddress site, int port, String protocol, String prompt, String scheme, URL url, RequestorType type) {
        this.host = host;
        this.site = site;
        this.port = port;
        this.protocol = protocol;
        this.prompt = prompt;
        this.scheme = scheme;
        this.url = url;
        this.type = type;
        return getPasswordAuthentication();
    }

    protected PasswordAuthentication getPasswordAuthentication() { return null; }
    protected final String getRequestingHost() { return host; }
    protected final InetAddress getRequestingSite() { return site; }
    protected final int getRequestingPort() { return port; }
    protected final String getRequestingProtocol() { return protocol; }
    protected final String getRequestingPrompt() { return prompt; }
    protected final String getRequestingScheme() { return scheme; }
    protected URL getRequestingURL() { return url; }
    protected RequestorType getRequestorType() { return type; }
}
